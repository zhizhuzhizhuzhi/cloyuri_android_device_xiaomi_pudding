package com.xiaomi.pudding.brightness.stock;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.ComponentName;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraCharacteristics;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Slog;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Host wiring for unmodified, relocated HyperOS DualSensorPolicy bytecode. */
public final class Entry implements AutomaticBrightnessControllerStub.DualSensorPolicyListener {
    private final SensorManager manager;
    private final Sensor front;
    private final Sensor rear;
    private final Sensor frontStream;
    private final Sensor rearStream;
    private final Handler handler;
    private final int rate,warmUp,shortHorizon,longHorizon;
    private final AmbientLightRingBuffer mainRing;
    private final HysteresisLevelsImpl hysteresis;
    private static final long LIGHT_DEBOUNCE_MILLIS = 3_000;
    private static final long ZERO_LUX_CONFIRMATION_MILLIS = 8_000;
    private static final long ZERO_SAMPLE_MAX_GAP_MILLIS = 2_000;

    private static final class LightSampleState {
        float lux = Float.NaN;
        long zeroSince = -1;
        long lastSampleTime = -1;

        void record(float value, long now) {
            if (value > 0f || (lastSampleTime >= 0
                    && now - lastSampleTime > ZERO_SAMPLE_MAX_GAP_MILLIS)) zeroSince = -1;
            lux = value;
            lastSampleTime = now;
            if (value == 0f && zeroSince < 0) zeroSince = now;
        }

        boolean hasFreshZero(long now) {
            return lux == 0f && zeroSince >= 0 && lastSampleTime >= 0
                    && now - lastSampleTime <= ZERO_SAMPLE_MAX_GAP_MILLIS;
        }

        void reset() {
            lux = Float.NaN;
            zeroSince = -1;
            lastSampleTime = -1;
        }
    }

    private final LightSampleState frontSample = new LightSampleState();
    private final LightSampleState rearSample = new LightSampleState();
    private LightSampleState pendingZeroSample;
    private int pendingZeroEvent;
    private final Runnable confirmZeroLux = this::confirmZeroLux;


    private static final class LowLightHysteresisLevels extends HysteresisLevelsImpl {
        private static final float LOW_LIGHT_LIMIT_LUX = 2f;
        private static final float MINIMUM_CHANGE_LUX = 0.05f;
        private static final float CHANGE_RATIO = 0.20f;

        @Override public float getBrighteningThreshold(float lux) {
            if (lux > LOW_LIGHT_LIMIT_LUX) return super.getBrighteningThreshold(lux);
            return lux + Math.max(MINIMUM_CHANGE_LUX, lux * CHANGE_RATIO);
        }

        @Override public float getBrighteningSmallThreshold(float lux) {
            if (lux > LOW_LIGHT_LIMIT_LUX) return super.getBrighteningSmallThreshold(lux);
            return getBrighteningThreshold(lux);
        }

        @Override public float getDarkeningThreshold(float lux) {
            if (lux > LOW_LIGHT_LIMIT_LUX) return super.getDarkeningThreshold(lux);
            return Math.max(0f, lux - Math.max(MINIMUM_CHANGE_LUX, lux * CHANGE_RATIO));
        }
    }

    private final AutomaticBrightnessControllerImpl controller=new AutomaticBrightnessControllerImpl();
    private final DualSensorPolicy policy;
    private final SceneDetector scene;
    private final Consumer<float[]> callback;
    private final CameraManager camera;
    private final Set<String> backIds=new HashSet<>(), busyBackIds=new HashSet<>();
    private final Map<String,Boolean> torches=new HashMap<>();
    private boolean enabled,mainValid;
    private boolean frontRegistered, policyStarted, sceneStarted;
    private boolean torchRegistered, availabilityRegistered;
    private long enableTime;
    private float ambient=-1,bright=-1,small=-1,dark=-1;
    private float lastFrontLux=Float.NaN, lastRearLux=Float.NaN;
    private final Runnable updateMain=this::updateMain;

    public Entry(Context context,SensorManager manager,Sensor fallbackFront,Handler handler,
            int[] config,long[] debounce,Consumer<float[]> callback) throws Exception {
        if((config.length!=5 && config.length!=6) || debounce.length!=2)
            throw new IllegalArgumentException("Invalid stock brightness bridge configuration");
        this.manager=manager;this.handler=new Handler(handler.getLooper());this.callback=callback;
        rate=config[0];warmUp=config[1];shortHorizon=config[2];longHorizon=config[3];
        // Same fallback as HyperOS switchLightSensor: use FOV only when HAL exposes it.
        Sensor fov=manager.getDefaultSensor(33172111);
        front=fov!=null?fov:fallbackFront;
        rear=manager.getDefaultSensor(33171055);
        frontStream=manager.getDefaultSensor(33171007);
        rearStream=manager.getDefaultSensor(33171085);
        if(front==null || rear==null || frontStream==null || rearStream==null)
            throw new IllegalStateException("required physical ALS channel missing");
        mainRing=new AmbientLightRingBuffer(rate,longHorizon);
        mainRing.setBrighteningDebounce(LIGHT_DEBOUNCE_MILLIS);
        mainRing.setDarkeningDebounce(LIGHT_DEBOUNCE_MILLIS);
        Resources stock=stockResources(context,config.length==6 ? context.getFilesDir()+"/os4-framework-ext-res.apk" : "/system_ext/etc/pudding-brightness/framework-ext-res.apk");
        mainRing.setSmallBrighteningDebounce(LIGHT_DEBOUNCE_MILLIS);
        hysteresis=new LowLightHysteresisLevels();
        set(hysteresis,"mSmallBrighteningLightDebounceConfig",LIGHT_DEBOUNCE_MILLIS);
        set(hysteresis,"mRatioForBrightenSmallThreshold",stock.getFloat(285671700));
        set(hysteresis,"mHbmController",new HighBrightnessModeController(config[4]));
        hysteresis.createHysteresisThresholdSpline(array(stock,285409310),array(stock,285409315),
                array(stock,285409320),array(stock,285409325));
        policy=new DualSensorPolicy(handler.getLooper(),manager,warmUp,rate,LIGHT_DEBOUNCE_MILLIS,LIGHT_DEBOUNCE_MILLIS,
                longHorizon,shortHorizon,hysteresis,this,controller,true,false,1.2f,1.0f);
        Context stockContext=new ContextWrapper(context){@Override public Resources getResources(){return stock;}};
        String component=stock.getString(286195871);
        ComponentName service=ComponentName.unflattenFromString(component);
        controller.aon=service!=null && context.getPackageManager().resolveService(
                new Intent().setComponent(service),0)!=null;
        scene=new SceneDetector(this,controller,handler,stockContext,manager,controller.aon,true);
        policy.setSceneDetector(scene);
        controller.policy=policy;
        camera=context.getSystemService(CameraManager.class);
        if(camera!=null) for(String id:camera.getCameraIdList()) {
            Integer lens=camera.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
            if(lens!=null && lens==CameraCharacteristics.LENS_FACING_BACK) backIds.add(id);
        }
        if (config.length == 5) DcModePolicy.install(context, handler);
        Slog.i("PuddingStockBrightness","original DualSensorPolicy ready: front="+front.getName()
                +" rear="+policy.getAssistLightSensor().getName()+" aonService="+controller.aon);
    }
    private static Resources stockResources(Context c,String path) throws Exception {
        AssetManager assets=AssetManager.class.getConstructor().newInstance();
        int cookie=(Integer)AssetManager.class.getMethod("addAssetPath",String.class).invoke(assets,path);
        if(cookie==0) throw new IllegalStateException("cannot load original resource APK");
        return new ResourceOverrides(assets,c.getResources().getDisplayMetrics(),c.getResources().getConfiguration());
    }
    private static float[] array(Resources r,int id) {
        return BrightnessMappingStrategy.getFloatArray(r.obtainTypedArray(id));
    }
    private static void set(HysteresisLevelsImpl target,String name,Object value) throws Exception {
        Field f=HysteresisLevelsImpl.class.getDeclaredField(name);f.setAccessible(true);
        if(f.getType()==long.class)f.setLong(target,((Number)value).longValue());else f.set(target,value);
    }
    private boolean hasRegisteredResources() {
        return frontRegistered || policyStarted || sceneStarted
                || torchRegistered || availabilityRegistered;
    }

    private static RuntimeException release(RuntimeException failure, Runnable operation) {
        try {
            operation.run();
        } catch (RuntimeException error) {
            if (failure == null) return error;
            if (failure != error) failure.addSuppressed(error);
        }
        return failure;
    }

    public void setEnabled(boolean value) {
        if (value && enabled) return;
        if (value) {
            if (hasRegisteredResources()) {
                throw new IllegalStateException("Previous brightness resources were not released");
            }
            mainRing.clear(); mainValid=false; ambient=-1;
            frontSample.reset(); rearSample.reset(); lastFrontLux=Float.NaN; lastRearLux=Float.NaN;
            cancelZeroConfirmation();
            enableTime=SystemClock.uptimeMillis();
            enabled=true;
            try {
                frontRegistered=manager.registerListener(frontListener,front,rate*1000,handler);
                if (!frontRegistered) throw new IllegalStateException("front ALS registration failed");
                if (!manager.registerListener(frontListener,rear,rate*1000,handler)) {
                    throw new IllegalStateException("rear ALS observation registration failed");
                }
                if (!manager.registerListener(frontListener,frontStream,rate*1000,handler)
                        || !manager.registerListener(frontListener,rearStream,rate*1000,handler)) {
                    throw new IllegalStateException("continuous ALS confirmation registration failed");
                }
                // A start call can acquire resources before throwing. Keep ownership
                // until the matching stop has completed, including partial starts.
                policyStarted=true;
                policy.setSensorEnabled(true);
                sceneStarted=true;
                scene.configure(true);
                if (camera!=null) {
                    torchRegistered=true;
                    camera.registerTorchCallback(torchCallback,handler);
                    availabilityRegistered=true;
                    camera.registerAvailabilityCallback(availabilityCallback,handler);
                }
            } catch (RuntimeException operationError) {
                try { setEnabled(false); }
                catch (RuntimeException cleanupError) {
                    if (operationError != cleanupError) operationError.addSuppressed(cleanupError);
                }
                throw operationError;
            }
            return;
        }
        // Stop accepting events immediately. Resource ownership is tracked separately
        // so a failed stop never makes a later explicit cleanup a no-op.
        enabled=false; mainValid=false;
        cancelZeroConfirmation();
        RuntimeException failure=null;
        if (frontRegistered) failure=release(failure, () -> {
            manager.unregisterListener(frontListener); frontRegistered=false;
        });
        if (policyStarted) failure=release(failure, () -> {
            policy.setSensorEnabled(false); policyStarted=false;
        });
        if (sceneStarted) failure=release(failure, () -> {
            scene.configure(false); sceneStarted=false;
        });
        if (torchRegistered) failure=release(failure, () -> {
            camera.unregisterTorchCallback(torchCallback); torchRegistered=false;
        });
        if (availabilityRegistered) failure=release(failure, () -> {
            camera.unregisterAvailabilityCallback(availabilityCallback); availabilityRegistered=false;
        });
        failure=release(failure, () -> handler.removeCallbacks(updateMain));
        failure=release(failure, () -> mainRing.clear());
        if (failure!=null) throw failure;
    }
    private final SensorEventListener frontListener=new SensorEventListener(){
        @Override public void onAccuracyChanged(Sensor s,int a){}
        @Override public void onSensorChanged(SensorEvent event){
            if(!enabled || !Float.isFinite(event.values[0]) || event.values[0]<0)return;
            long now=SystemClock.uptimeMillis();
            int type=event.sensor.getType();
            if(type==frontStream.getType() || type==rearStream.getType()) {
                LightSampleState sample=type==frontStream.getType()?frontSample:rearSample;
                sample.record(event.values[0],now);
                if(sample==pendingZeroSample && sample.lux>0f) cancelZeroConfirmation();
                // Reconsider cached zero reports with fresh native compensated measurements.
                if(sample==frontSample && lastFrontLux==0f) updateMain();
                else if(sample==rearSample && lastRearLux==0f && policyStarted)
                    policy.updateDualSensorPolicy(now,
                            AutomaticBrightnessControllerStub.HANDLE_ASSIST_LUX_EVENT);
                return;
            }
            if(type==rear.getType()) {
                lastRearLux=event.values[0];
                if(pendingZeroSample==rearSample && lastRearLux>0f) cancelZeroConfirmation();
                return;
            }
            if(pendingZeroSample==frontSample && event.values[0]>0f) cancelZeroConfirmation();
            lastFrontLux=event.values[0];
            handler.removeCallbacks(updateMain);
            mainRing.prune(now-longHorizon);mainRing.push(now,event.values[0]);updateMain();
        }
    };
    private void updateMain(){
        if(!enabled || mainRing.size()==0)return;
        long now=SystemClock.uptimeMillis();mainRing.prune(now-longHorizon);
        if(!mainValid){
            if(now<enableTime+warmUp){handler.postAtTime(updateMain,enableTime+warmUp);return;}
            mainValid=true;
            policy.setAmbientLuxWhenInvalid(1,mainRing.calculateAmbientLux(now,shortHorizon));
            callback.accept(new float[]{ambient,1});
        }
        policy.updateDualSensorPolicy(now,1);
    }
    @Override public float calculateFastAmbientLux(long t){return mainRing.calculateAmbientLux(t,shortHorizon);}
    @Override public float calculateSlowAmbientLux(long t){return mainRing.calculateAmbientLux(t,longHorizon);}
    @Override public float getAmbientLux(){return ambient;}
    @Override public float getBrighteningThreshold(){return bright;}
    @Override public float getSmallBrighteningThreshold(){return small;}
    @Override public float getDarkeningThreshold(){return dark;}
    @Override public long getSmallBrighteningDebounce(){return hysteresis.getSmallBrighteningLightDebounce();}
    @Override public void removeUpdateAmbientLuxMessage(){handler.removeCallbacks(updateMain);}
    @Override public void sendUpdateAmbientLuxMessage(long time){if(enabled)handler.postAtTime(updateMain,time);}
    @Override public long updateNextBrighteningTransition(long t){return mainRing.nextAmbientLightBrighteningTransition(t,bright);}
    @Override public long updateNextBrighteningTransition(long t,float lux){return mainRing.nextAmbientLightBrighteningTransition(t,lux,bright,small);}
    @Override public long updateNextDarkeningTransition(long t){return mainRing.nextAmbientLightDarkeningTransition(t,dark);}
    @Override public boolean useDaemonSensorPolicyInProgress(){return false;}
    @Override public void updateAmbientLux(int event,float lux,boolean updateLux,boolean updateBrightness){
        if(!enabled || !updateLux)return;
        float candidateLux=Math.max(0f,lux);
        LightSampleState sample=event==AutomaticBrightnessControllerStub.HANDLE_ASSIST_LUX_EVENT
                ?rearSample:frontSample;
        long now=SystemClock.uptimeMillis();
        if(ambient>0f && candidateLux==0f) {
            if(!sample.hasFreshZero(now)) {
                cancelZeroConfirmation();
                return;
            }
            if(now<sample.zeroSince+ZERO_LUX_CONFIRMATION_MILLIS) {
                pendingZeroSample=sample;
                pendingZeroEvent=event;
                handler.removeCallbacks(confirmZeroLux);
                handler.postAtTime(confirmZeroLux,sample.zeroSince+ZERO_LUX_CONFIRMATION_MILLIS);
                return;
            }
        }
        cancelZeroConfirmation();
        acceptAmbientLux(event,candidateLux,updateBrightness);
    }

    private void acceptAmbientLux(int event,float lux,boolean updateBrightness) {
        ambient=lux;
        if(policy.updateMainLightSensorAmbientThreshold(event)) {
            bright=hysteresis.getBrighteningThreshold(ambient);
            dark=hysteresis.getDarkeningThreshold(ambient);
            small=hysteresis.getBrighteningSmallThreshold(ambient);
        }
        callback.accept(new float[]{ambient,updateBrightness?1:0});
    }

    private void confirmZeroLux() {
        LightSampleState sample=pendingZeroSample;
        if(!enabled || sample==null)return;
        long now=SystemClock.uptimeMillis();
        float reportedLux=sample==frontSample?lastFrontLux:lastRearLux;
        if(!sample.hasFreshZero(now) || reportedLux!=0f) {
            cancelZeroConfirmation();
            return;
        }
        long deadline=sample.zeroSince+ZERO_LUX_CONFIRMATION_MILLIS;
        if(SystemClock.uptimeMillis()<deadline) {
            handler.postAtTime(confirmZeroLux,deadline);
            return;
        }
        int event=pendingZeroEvent;
        cancelZeroConfirmation();
        acceptAmbientLux(event,0f,true);
    }

    private void cancelZeroConfirmation() {
        handler.removeCallbacks(confirmZeroLux);
        pendingZeroSample=null;
    }
    private final CameraManager.TorchCallback torchCallback=new CameraManager.TorchCallback(){
        @Override public void onTorchModeChanged(String id,boolean on){
            torches.put(id,on);boolean any=torches.containsValue(true);
            if(controller.torch && !any)controller.torchCloseTime=System.currentTimeMillis();
            controller.torch=any;
        }
    };
    private final CameraManager.AvailabilityCallback availabilityCallback=new CameraManager.AvailabilityCallback(){
        @Override public void onCameraAvailable(String id){busyBackIds.remove(id);controller.backCamera=!busyBackIds.isEmpty();}
        @Override public void onCameraUnavailable(String id){if(backIds.contains(id))busyBackIds.add(id);controller.backCamera=!busyBackIds.isEmpty();}
    };
    public String dump(){
        StringWriter text=new StringWriter();PrintWriter p=new PrintWriter(text);
        p.println("Pudding original HyperOS4 OS4.0.4.0.XPCCNXM policy: enabled="+enabled+" mainValid="+mainValid
                +" aonServiceAvailable="+controller.aon+" ambient="+ambient);
        p.println("  Stock FOV ALS: type=" + front.getType() + " lastFrontLux=" + lastFrontLux
                + " name=" + front.getName());
        p.println("  Main ALS thresholds: brighten=" + bright + " darken=" + dark
                + " smallBrighten=" + small);
        p.println("  Low-light hysteresis: range=0..2 lux minimumChange=0.05 lux ratio=20%"
                + " brightenDebounce=3000ms darkenDebounce=3000ms smallBrightenDebounce=3000ms");
        p.println("  Zero-lux confirmation: duration=8000ms pending="+(pendingZeroSample!=null)
                +" source=continuous-compensated-ALS maxSampleGap=2000ms"
                +" frontZeroSince="+frontSample.zeroSince+" rearZeroSince="+rearSample.zeroSince);
        p.println("  Continuous ALS: front="+frontSample.lux+" rear="+rearSample.lux
                +" frontSampleTime="+frontSample.lastSampleTime
                +" rearSampleTime="+rearSample.lastSampleTime);
        p.println("  Threshold anchor: last accepted ambient="+ambient);
        p.println(DcModePolicy.dumpPolicy());
        policy.dump(p);scene.dump(p);p.flush();return text.toString();
    }
}
