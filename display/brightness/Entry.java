package com.xiaomi.pudding.brightness.stock;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.AssetManager;
import android.content.res.Resources;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Slog;
import java.io.PrintWriter;
import java.io.StringWriter;
import com.xiaomi.pudding.brightness.stock.PuddingRampRates.AmbientLuxListener;

/** Host wiring for unmodified, relocated HyperOS DualSensorPolicy bytecode. */
public final class Entry extends SliderBrightnessPolicy implements AutomaticBrightnessControllerStub.DualSensorPolicyListener {
    private final Context stockContext;
    private TouchCoverProtectionHelper touchCover;

    public void initializeTouch(com.xiaomi.pudding.brightness.stock.PuddingRampRates.TouchDisplay host) {
        touchCover = new TouchCoverProtectionHelper(new TouchDisplayContext(stockContext, host),
                handler.getLooper());
        touchCover.setUpLogicalDisplay(new LogicalDisplay(host));
    }
    private final java.util.Set<String> unavailableCameras = new java.util.HashSet<>();
    private android.hardware.camera2.CameraManager cameraManager;
    private final android.hardware.camera2.CameraManager.AvailabilityCallback cameraAvailability =
            new android.hardware.camera2.CameraManager.AvailabilityCallback() {
                @Override public void onCameraAvailable(String id) {
                    unavailableCameras.remove(id);
                    mIsCameraOpen = !unavailableCameras.isEmpty();
                }
                @Override public void onCameraUnavailable(String id) {
                    unavailableCameras.add(id);
                    mIsCameraOpen = true;
                }
            };

    @Override public boolean isPuddingHdrScene() {
        return false; // Only normal, unsplit SDR auto-brightness sessions use this adapter.
    }
    @Override public float getGoodCurveMax(float lux, boolean temporary) {
        return getRefactorGoodBrightness(lux, temporary);
    }

    private final DaemonSensorPolicy daemon;
    private java.util.function.BooleanSupplier usingCachedLux;
    private int displayState;
    private boolean nightWakeMode, setNightBrightness, seeding;
    private DisplayPowerControllerImpl rateController;
    private float minimumBrightness;
    private java.util.function.DoubleSupplier defaultAtZero;

    public void initializeWake(int id, float minimum, java.util.function.BooleanSupplier cached,
            Runnable recalculate, java.util.function.DoubleSupplier defaultAtZero) {
        this.defaultAtZero = defaultAtZero;
        minimumBrightness = minimum;
        usingCachedLux = cached;
        if (id != android.view.Display.DEFAULT_DISPLAY) return;
        controller.nightWake = new NightWakeController(stockContext, id, false, handler.getLooper(),
                (state, setBrightness) -> {
                    if (state == nightWakeMode && setBrightness == setNightBrightness) return;
                    nightWakeMode = state;
                    setNightBrightness = setBrightness;
                    if (displayState == android.view.Display.STATE_ON && (setBrightness || !state)) {
                        recalculate.run();
                    }
                });
        mNightWakeController = controller.nightWake;
    }

    public void displayPowerState(int state) {
        displayState = state;
        if (controller.nightWake != null) controller.nightWake.updateDisplayPowerState(state);
    }

    public void configureDaemon(int state, int displayPolicy, int configuredDisplayState, boolean seed) {
        if (configuredDisplayState != android.view.Display.STATE_ON || !mAutoBrightnessEnable) {
            controller.mIsOverrideDragPolicy = false;
        }
        if (seed) {
            float main = daemon.getMainLightSensorLux();
            float assist = daemon.getAssistLightSensorLux();
            boolean useAssist = controller.checkAssistSensorValid() && assist > main;
            float lux = useAssist ? assist : main;
            if (!Float.isNaN(lux)) {
                callback.onCachedLuxSelected();
                seeding = true;
                try {
                    policy.setAmbientLuxWhenInvalid(useAssist
                            ? AutomaticBrightnessControllerStub.HANDLE_ASSIST_LUX_EVENT
                            : AutomaticBrightnessControllerStub.HANDLE_MAIN_LUX_EVENT, lux);
                } finally {
                    seeding = false;
                }
            }
        }
        boolean interactiveSensors = state == 1
                && displayPolicy != android.hardware.display.DisplayManagerInternal.DisplayPowerRequest.POLICY_DOZE;
        try {
            policy.setSensorEnabled(interactiveSensors);
            if (pocket.mUseNonUiEnabled) pocket.setNonUiSensorEnabled(interactiveSensors);
            daemon.notifyRegisterDaemonLightSensor(state, displayPolicy);
            scene.configure(interactiveSensors);
        } catch (RuntimeException error) {
            try { stopAuxiliarySensors(); }
            catch (RuntimeException cleanup) { if (error != cleanup) error.addSuppressed(cleanup); }
            throw error;
        }
        TouchCoverProtectionHelper touch = touchCover;
        if (touch != null) {
            handler.post(() -> {
                if (touchCover == touch) touch.configure(interactiveSensors);
            });
        }
        configureFastRate(state, displayPolicy);
    }

    private final RefactorAutoBrightnessAnimator sdrAnimator = new RefactorAutoBrightnessAnimator("_sdr");
    private final RefactorAutoBrightnessAnimator hdrAnimator = new RefactorAutoBrightnessAnimator("_hdr");

    private RefactorAutoBrightnessAnimator animator(boolean sdr) {
        return sdr ? sdrAnimator : hdrAnimator;
    }
    public java.util.function.DoubleUnaryOperator frameNit(boolean sdr) {
        RefactorAutoBrightnessAnimator channel = animator(sdr);
        return seconds -> channel.getCurrentNit((float) seconds);
    }
    public void updateRampLux(boolean sdr, float currentNit, float targetNit) {
        animator(sdr).updateLux(ambient, currentNit, targetNit);
    }
    public void resetRamp(boolean sdr, boolean updateFactor) {
        animator(sdr).reset(updateFactor);
    }

    public void initializeNits(int displayId, float initialBrightness,
            java.util.function.DoubleUnaryOperator toNits, java.util.function.DoubleUnaryOperator fromNits,
            java.util.function.DoubleUnaryOperator mapperToNits, java.util.function.DoubleUnaryOperator mapperFromNits) {
        mDisplayDeviceConfig = new DisplayDeviceConfig(toNits, fromNits);
        BrightnessMappingStrategy mapper = new BrightnessMappingStrategy() {
            @Override public float convertToNits(float value) {
                return (float) mapperToNits.applyAsDouble(value);
            }
            @Override public float convertToBrightness(float nits) {
                return (float) mapperFromNits.applyAsDouble(nits);
            }
        };
        mBrightnessMapper = mapper;
        if (displayId == android.view.Display.DEFAULT_DISPLAY && cameraManager == null) {
            android.hardware.camera2.CameraManager cameras =
                    stockContext.getSystemService(android.hardware.camera2.CameraManager.class);
            if (cameras != null) {
                try {
                    cameras.registerAvailabilityCallback(cameraAvailability, handler);
                    cameraManager = cameras;
                } catch (RuntimeException error) {
                    Slog.e("DisplayPowerControllerImpl", "Camera availability callback", error);
                }
            }
        }
        scene.setBrightnessMapper(mapper);
        pocket.mBrightnessMapper = mapper;
        mManualMaxBrightnessController = new ManualMaxBrightnessController(stockContext, displayId, handler.getLooper());
        mRefactorNitController = new RefactorNitController(stockContext, mDisplayDeviceConfig, displayId, mManualMaxBrightnessController,
                initialBrightness);
    }

    DisplayPowerControllerImpl createRates(
            com.xiaomi.pudding.brightness.stock.PuddingRampRates.Host host, int id) {
        mDisplayDeviceConfig.host = host;
        mDisplayDeviceConfig.nits = host.nits();
        mDisplayDeviceConfig.brightness = host.brightness();
        if (!Float.isNaN(host.hbmTransition())) {
            mDisplayDeviceConfig.hbm = new com.xiaomi.pudding.brightness.stock.config.HighBrightnessModeData();
            mDisplayDeviceConfig.hbm.transitionPoint = host.hbmTransition();
        }
        if (rateController != null) rateController.stop();
        rateController = new DisplayPowerControllerImpl(stockContext, handler.getLooper(), id, mDisplayDeviceConfig,
                pocket, sdrAnimator, hdrAnimator, host, minimumBrightness, () -> controller.nightWake != null && controller.nightWake.isNightWakeModeEnable());
        return rateController;
    }

    public void setAutoMode(boolean enabled) {
        mAutoBrightnessEnable = enabled;
        mRefactorNitController.setAutoBrightnessState(enabled);
        if (controller.nightWake != null) controller.nightWake.setAutoBrightnessState(enabled);
    }
    public void switchBrightnessUser(int serial) { mRefactorNitController.handleOnSwitchUser(serial); }
    public void stopNits() {
        // Best-effort release of every owner even if a vendor callback fails.
        RuntimeException failure = release(null, this::stopAuxiliarySensors);
        if (cameraManager != null) {
            failure = release(failure, () -> cameraManager.unregisterAvailabilityCallback(
                    cameraAvailability));
            cameraManager = null;
        }
        if (rateController != null) {
            failure = release(failure, rateController::stop);
            rateController = null;
        }
        if (touchCover != null) {
            failure = release(failure, touchCover::stop);
            touchCover = null;
        }
        failure = release(failure, daemon::stop);
        failure = release(failure, scene::stop);
        failure = release(failure, () -> torchHelper.unregisterTorchCallback(controller));
        if (controller.nightWake != null) failure = release(failure, controller.nightWake::stop);
        if (mManualMaxBrightnessController != null) {
            failure = release(failure, mManualMaxBrightnessController::stop);
        }
        handler.removeCallbacksAndMessages(null);
        if (failure != null) throw failure;
    }

    public boolean isNeedSkipBrightnessChange() {
        return scene.isNeedSkipBrightnessChange();
    }

    public float targetBrightness(float lux, float standardBrightness, boolean manuallySet) {
        float result = scene.updateBrightnessByDrivingMode(lux, standardBrightness, manuallySet, false);
        if (!scene.isNeedSkipBrightnessChange()) {
            getRefactorDefaultBrightness(lux, Float.NaN, false, true);
            float target = getRefactorBrightness(lux, Float.NaN, false, false);
            result = scene.updateBrightnessByDrivingMode(lux, target, manuallySet, true);
            if (result != target) updateLogicalNit(target);
        }

        if (nightWakeMode) {
            if (!setNightBrightness) {
                mRefactorNitController.setCurrentLogicalNit(1f);
                result = minimumBrightness;
            } else if (scene.isNeedSkipBrightnessChange()) {
                result = (float) defaultAtZero.getAsDouble();
            } else {
                result = getRefactorDefaultBrightness(0f, Float.NaN, false, false);
            }
        }
        return controller.getOverrideLimitBrightness(result, manuallySet, lux);
    }

    @Override public float getCurrentAmbientLux() { return ambient; }
    @Override public boolean getDrivingStatus() { return scene.getDrivingStatus(); }

    public void setUserTarget(float brightness) {
        if (controller.nightWake != null) controller.nightWake.updateBrightnessSlider(brightness);
        updateLogicalNit(brightness);
    }

    private final SensorManager manager;
    private final Sensor front;
    private final float fovAmplifyFactor;
    private final Handler handler;
    private final int rate,warmUp,shortHorizon,longHorizon;
    private final long nightDrivingDebounce;
    private final HysteresisLevelsImpl hysteresis;
    private final AutomaticBrightnessControllerImpl controller=new AutomaticBrightnessControllerImpl();
    private final DualSensorPolicy policy;
    private final SceneDetector scene;
    private final AmbientLuxListener callback;
    private final TorchModeHelper torchHelper;
    private boolean enabled;
    private boolean frontRegistered;
    private boolean fastEnabled, allowVirtualFastRate;
    private int previousAutoState;
    public void updateFastBrightness(float brightness) { pocket.updateFastRateStatus(brightness); }
    private void configureFastRate(int state, int policy) {
        boolean active = state == 1 && policy != 1;
        if (fastEnabled && !active) {
            java.util.Arrays.fill(pocket.mApplyingFastRates, false);
            pocket.mPendingUseFastRateDueToFirstAutoBrightness = false;
            handler.removeMessages(2);
        } else if (!fastEnabled && active && (previousAutoState == 2 || allowVirtualFastRate)) {
            pocket.mPendingUseFastRateDueToFirstAutoBrightness = true;
        }
        fastEnabled = active;
        previousAutoState = state;
    }
    private final PocketBrightnessPolicy pocket = new PocketBrightnessPolicy();
    private long enableTime;
    private long stepDarkenDebounce;
    private int stockStepDarkenDebounce;
    private float ambient=-1,bright=-1,small=-1,dark=-1;
    private float lastFrontLux=Float.NaN;
    private final Runnable updateMain=this::updateMain;

    public Entry(Context context,SensorManager manager,Sensor fallbackFront,Handler handler,
            int[] config,long[] debounce,AmbientLuxListener callback) throws Exception {
        if(config.length!=5 || debounce.length!=2)
            throw new IllegalArgumentException("Invalid stock brightness bridge configuration");
        this.manager=manager;this.handler=new Handler(handler.getLooper(),message->{
            if (message.what == 2) {
                for (int i = 0; i < pocket.mApplyingFastRates.length; i++) {
                    if (pocket.mApplyingFastRates[i]) {
                        pocket.mApplyingFastRates[i] = false;
                        pocket.mNeedUseFastRateBrightness[i] = 0f;
                    }
                }
                return true;
            }
            if (message.what == 1) {
                pocket.mNotInPocketTime = SystemClock.uptimeMillis();
                return true;
            }
            if(message.what==3 && message.obj instanceof Boolean) {
                stepDarkenDebounce=(Boolean)message.obj?stockStepDarkenDebounce:0;
                return true;
            }
            return false;
        });this.callback=callback;
        mHandler = this.handler;
        mAutomaticBrightnessControllerImpl = controller;
        rate=config[0];warmUp=config[1];shortHorizon=config[2];longHorizon=config[3];
        // Same fallback as HyperOS switchLightSensor: use FOV only when HAL exposes it.
        Sensor fov=manager.getDefaultSensor(33172111);
        boolean supportFov=android.os.SystemProperties.getInt("ro.miui.support.light.fov",0)==1;
        boolean supportAssistFov=android.os.SystemProperties.getInt("ro.miui.support.back.fov",0)==1;
        float frontFactor=1f, assistFactor=1f;
        try {
            frontFactor=Float.parseFloat(android.os.SystemProperties.get("ro.miui.sensor.fov.factor","1.0"));
            assistFactor=Float.parseFloat(android.os.SystemProperties.get("ro.miui.sensor.fov_back.factor","1.0"));
        } catch (NumberFormatException e) {
            Slog.e("AutomaticBrightnessControllerImpl","NumberFormatException: "+e);
        }
        fovAmplifyFactor=frontFactor;
        front=supportFov && fov!=null?fov:fallbackFront;
        if(front==null || manager.getDefaultSensor(33171055)==null)
            throw new IllegalStateException("required physical ALS channel missing");
        daemon = new DaemonSensorPolicy(context, manager, handler.getLooper(), controller,
                fallbackFront, fovAmplifyFactor, assistFactor);
        Resources stock=stockResources(context,"/system_ext/etc/pudding-brightness/framework-ext-res.apk");
        nightDrivingDebounce = stock.getInteger(0x110b0047);
        stockStepDarkenDebounce=stock.getInteger(285933643);
        hysteresis=new HysteresisLevelsImpl();
        StockResources.resources=stock;
        hysteresis.initialize(new HighBrightnessModeController(callback),
                new com.xiaomi.pudding.brightness.stock.config.HysteresisLevels(callback),
                debounce[0]);
        policy=new DualSensorPolicy(handler.getLooper(),manager,warmUp,rate,debounce[0],debounce[1],
                longHorizon,shortHorizon,hysteresis,this,controller,supportFov,supportAssistFov,fovAmplifyFactor,assistFactor);
        stockContext=new ContextWrapper(context){@Override public Resources getResources(){return stock;}};
        controller.slider = this;
        controller.mHysteresisLevelsImpl = hysteresis;
        mNotQRcodeComponentSet = new java.util.HashSet<>();
        mBrightnessTrackingSet = new java.util.HashSet<>();
        mNormalComponentName = "NotOverride";
        mNormalBrightnessSetting = Float.NaN;
        mQRcodeBlackList = java.util.Arrays.asList(stock.getStringArray(0x11030153));
        android.content.ComponentName component =
                android.content.ComponentName.unflattenFromString(stock.getString(286195871));
        controller.aon = stock.getBoolean(0x11050010) && component != null
                && context.getPackageManager().resolveService(
                        new android.content.Intent().setComponent(component), 0) != null;
        scene=new SceneDetector(this,controller,handler,stockContext,manager,controller.aon,true);
        policy.setSceneDetector(scene);
        controller.policy=policy;
        pocket.mDualSensorPolicy = policy;
        pocket.mSceneDetector = scene;
        pocket.mSensorManager = manager;
        pocket.mHandler = this.handler;
        pocket.mNotInPocketTime = -1;
        pocket.mApplyingFastRates = new boolean[2];
        pocket.mNeedUseFastRateBrightness = new float[2];
        pocket.mAllowFastRateValue = stock.getFloat(0x1107001f);
        pocket.mResetFastRateTime = stock.getInteger(0x110b0020);
        allowVirtualFastRate = stock.getBoolean(0x11050089);
        pocket.mUseNonUiEnabled = stock.getBoolean(0x11050012);
        pocket.mUseAonFlareEnabled = controller.aon;
        pocket.mUseAssistSensorEnabled = stock.getBoolean(0x11050011);
        pocket.mAllowFastRateTime = stock.getInteger(0x110b0008);
        pocket.mAllowFastRateRatio = stock.getFloat(0x1107001e);
        pocket.mSkipTransitionLuxValue = stock.getFloat(0x11070034);
        if (pocket.mUseNonUiEnabled) {
            pocket.mNonUiSensor = manager.getDefaultSensor(0x1fa2653);
            if (pocket.mNonUiSensor == null) {
                pocket.mNonUiSensor = manager.getDefaultSensor(0x1fa2653, true);
            }
            pocket.mSensorListener = new SensorEventListener() {
                @Override public void onSensorChanged(SensorEvent event) {
                    pocket.onNonUiSensorChanged(event);
                }
                @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
            };
        }
        controller.mUseAssistSensorEnabled = pocket.mUseAssistSensorEnabled;
        controller.mExitFacingCameraIds = stock.getStringArray(0x1103003e);
        torchHelper = TorchModeHelper.getInstance(context);
        Slog.i("PuddingStockBrightness","original DualSensorPolicy ready: front="+front.getName()
                +" rear="+policy.getAssistLightSensor().getName()+" aonService="+controller.aon);
        torchHelper.registerTorchCallback(controller, this.handler);
    }
    private static Resources stockResources(Context c,String path) throws Exception {
        AssetManager assets=AssetManager.class.getConstructor().newInstance();
        int cookie=(Integer)AssetManager.class.getMethod("addAssetPath",String.class).invoke(assets,path);
        if(cookie==0) throw new IllegalStateException("cannot load original resource APK");
        return new ResourceOverrides(assets,c.getResources().getDisplayMetrics(),c.getResources().getConfiguration());
    }
    static RuntimeException release(RuntimeException failure, Runnable operation) {
        try {
            operation.run();
        } catch (RuntimeException error) {
            if (failure == null) return error;
            if (failure != error) failure.addSuppressed(error);
        }
        return failure;
    }

    public void setEnabled(boolean value, long mainEnableTime) {
        if (value && enabled) return;
        if (value) {
            if (frontRegistered) {
                throw new IllegalStateException("Previous brightness resources were not released");
            }
            callback.clearMainLightHistory();
            enableTime=mainEnableTime;
            enabled=true;
            try {
                frontRegistered = callback.registerMainSensor(frontListener, front);
                if (!frontRegistered) throw new IllegalStateException("front ALS registration failed");
            } catch (RuntimeException operationError) {
                try { setEnabled(false, mainEnableTime); }
                catch (RuntimeException cleanupError) {
                    if (operationError != cleanupError) operationError.addSuppressed(cleanupError);
                }
                throw operationError;
            }
            return;
        }
        // Stop accepting events immediately. Resource ownership is tracked separately
        // so a failed stop never makes a later explicit cleanup a no-op.
        enabled=false;
        RuntimeException failure=null;
        if (frontRegistered) failure=release(failure, () -> {
            manager.unregisterListener(frontListener); frontRegistered=false;
        });
        failure=release(failure, () -> handler.removeCallbacks(updateMain));
        failure=release(failure, callback::clearMainLightHistory);
        if (failure!=null) throw failure;
    }
    private void stopAuxiliarySensors() {
        RuntimeException failure = null;
        failure=release(failure, () -> policy.setSensorEnabled(false));
        if (pocket.mUseNonUiEnabled) {
            failure=release(failure, () -> pocket.setNonUiSensorEnabled(false));
        }
        failure=release(failure, () -> scene.configure(false));
        if (failure != null) throw failure;
    }

    private final SensorEventListener frontListener=new SensorEventListener(){
        @Override public void onAccuracyChanged(Sensor s,int a){}
        @Override public void onSensorChanged(SensorEvent event){
            if (!enabled) return;
            long now=SystemClock.uptimeMillis();
            float[] values=event.values;
            float lux=scene.getDrivingStatus() && values.length>2 && values[1]==1f
                    ? values[2]*fovAmplifyFactor : values[0];
            if (!Float.isFinite(lux) || lux < 0f) {
                Slog.e("AutomaticBrightnessController","Light sensor reported invalid lux value, ignoring.");
                return;
            }
            callback.prepareMainLightSample(this, front);
            if (touchCover != null && callback.hasValidMainLux()
                    && touchCover.isTouchCoverProtectionActive()) return;
            // Cover events must not cancel a transition that is already pending.
            handler.removeCallbacks(updateMain);
            lastFrontLux=lux;
            callback.onMainLightSample(now, lux);
            updateMain(now);
        }
    };
    private void updateMain(){
        if (!enabled || !callback.hasMainLightSamples()) return;
        long now = SystemClock.uptimeMillis();
        long cutoff = now - AmbientLuxListener.MAIN_SAMPLE_HISTORY_MS;
        callback.pruneMainLightHistory(cutoff);
        updateMain(now);
    }
    private void updateMain(long now) {
        if(!callback.hasValidMainLux()){
            if(now<enableTime+warmUp){handler.postAtTime(updateMain,enableTime+warmUp);return;}
            policy.setAmbientLuxWhenInvalid(AutomaticBrightnessControllerStub.HANDLE_MAIN_LUX_EVENT,
                    callback.calculateMainLux(now,shortHorizon));
            callback.onMainSensorReady();
            daemon.setDaemonLightSensorsEnabled(false);
            if (policy.updateBrightnessUsingMainLightSensor()) callback.updateMainBrightness();
        }
        if (pocket.shouldSkipBrighteningTransition(enableTime, lastFrontLux, ambient, bright)) {
            updateAmbientLux(AutomaticBrightnessControllerStub.HANDLE_MAIN_LUX_EVENT,
                    lastFrontLux, true, true);
            return;
        }
        policy.updateDualSensorPolicy(now,1);
    }
    @Override public float calculateFastAmbientLux(long t){return callback.calculateMainLux(t,shortHorizon);}
    @Override public float calculateSlowAmbientLux(long t){return callback.calculateMainLux(t,longHorizon);}
    @Override public float getAmbientLux(){return ambient;}
    @Override public float getBrighteningThreshold(){return bright;}
    @Override public float getSmallBrighteningThreshold(){return small;}
    @Override public float getDarkeningThreshold(){return dark;}
    @Override public long getSmallBrighteningDebounce(){return hysteresis.getSmallBrighteningLightDebounce();}
    @Override public void removeUpdateAmbientLuxMessage(){handler.removeCallbacks(updateMain);}
    @Override public void sendUpdateAmbientLuxMessage(long time){if(enabled)handler.postAtTime(updateMain,time);}
    private long drivingDebounce() {
        return scene.getDrivingStatus() ? nightDrivingDebounce : 0L;
    }

    @Override public long updateNextBrighteningTransition(long time) {
        return callback.nextMainBrightening(time) + drivingDebounce();
    }

    @Override public long updateNextBrighteningTransition(long time, float lux) {
        return callback.nextMainBrightening(time, lux, small, getSmallBrighteningDebounce())
                + drivingDebounce();
    }

    @Override public long updateNextDarkeningTransition(long time) {
        return callback.nextMainDarkening(time) + stepDarkenDebounce + drivingDebounce();
    }

    @Override public boolean useDaemonSensorPolicyInProgress(){
        return seeding || (usingCachedLux != null && usingCachedLux.getAsBoolean());
    }
    @Override public void updateAmbientLux(int event,float lux,boolean updateLux,boolean updateBrightness){
        if(!enabled)return;
        ambient = policy.getAmbientLux(ambient, lux < 0f ? 0f : lux, updateLux);
        if(policy.updateMainLightSensorAmbientThreshold(event)) {
            float mainLux=policy.getMainAmbientLux();
            bright=hysteresis.getBrighteningThreshold(mainLux);
            dark=hysteresis.getDarkeningThreshold(mainLux);
            small=hysteresis.getBrighteningSmallThreshold(mainLux);
            callback.setMainThresholds(bright, dark);
        }
        if (updateLux) {
            callback.onAmbientLux(ambient);
            if (controller.nightWake != null) controller.nightWake.onAmbientLuxChange(ambient);
            callback.finishAmbientLuxChange(updateBrightness,
                    event == AutomaticBrightnessControllerStub.HANDLE_ASSIST_LUX_EVENT);
        }
    }
    public String dump(){
        StringWriter text=new StringWriter();PrintWriter p=new PrintWriter(text);
        p.println("Pudding original HyperOS4 OS4.0.4.0.XPCCNXM policy: enabled="+enabled+" mainValid="+callback.hasValidMainLux()
                +" aonFlareEnabled="+controller.aon+" ambient="+ambient);
        p.println("  Stock FOV ALS: type=" + front.getType() + " lastFrontLux=" + lastFrontLux
                + " name=" + front.getName());
        p.println("  Main ALS thresholds: brighten=" + bright + " darken=" + dark
                + " smallBrighten=" + small);
        if (mRefactorNitController != null) mRefactorNitController.dump(p);
        if (rateController != null) rateController.dump(p);
        daemon.dump(p);
        policy.dump(p);scene.dump(p);p.flush();return text.toString();
    }
}
