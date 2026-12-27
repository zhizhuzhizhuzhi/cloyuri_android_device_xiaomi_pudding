package com.xiaomi.pudding.brightness.stock;

class AmbientLightRingBuffer {
 AmbientLightRingBuffer(long r,int h){} void setBrighteningDebounce(long v){} void setDarkeningDebounce(long v){} public void setSmallBrighteningDebounce(long v){} public void clear(){} public int size(){return 0;} public void prune(long t){} public void push(long t,float v){} public float calculateAmbientLux(long t,long h){return 0;} long nextAmbientLightBrighteningTransition(long t,float v){return 0;} long nextAmbientLightBrighteningTransition(long t,float v,float b,float s){return 0;} long nextAmbientLightDarkeningTransition(long t,float v){return 0;}
}
class HysteresisLevelsImpl extends HysteresisLevelsStub { public HysteresisLevelsImpl(){} public void initialize(HighBrightnessModeController hbm, com.xiaomi.pudding.brightness.stock.config.HysteresisLevels thresholds, long debounce){} public long getSmallBrighteningLightDebounce(){return 0;} }
class DualSensorPolicy { protected float getAmbientLux(float previous, float next, boolean update) { return 0f; } public boolean updateBrightnessUsingMainLightSensor(){return false;} public void shouldResetAssistSensorValue(){}
 public DualSensorPolicy(android.os.Looper l,android.hardware.SensorManager s,int warm,int rate,long b,long d,int h,int sh,HysteresisLevelsStub hy,AutomaticBrightnessControllerStub.DualSensorPolicyListener listener,AutomaticBrightnessControllerImpl controller,boolean f,boolean af,float ff,float aff){}
 void setSceneDetector(SceneDetector s){} protected android.hardware.Sensor getAssistLightSensor(){return null;} protected void setSensorEnabled(boolean e){} void setAmbientLuxWhenInvalid(int e,float v){} protected boolean updateDualSensorPolicy(long t,int e){return false;} protected boolean updateMainLightSensorAmbientThreshold(int e){return false;} protected float getMainAmbientLux(){return 0;} protected void dump(java.io.PrintWriter p){}
}
class SceneDetector { protected void stop() {}public void setBrightnessMapper(BrightnessMappingStrategy mapper){} public boolean isNeedSkipBrightnessChange(){return false;} public float updateBrightnessByDrivingMode(float lux,float brightness,boolean manual,boolean refactor){return brightness;} public boolean getDrivingStatus(){return false;} public SceneDetector(AutomaticBrightnessControllerStub.DualSensorPolicyListener l,AutomaticBrightnessControllerImpl b,android.os.Handler h,android.content.Context c,android.hardware.SensorManager s,boolean aon,boolean prox){} public void configure(boolean e){} protected void dump(java.io.PrintWriter p){} }

class RefactorNitController {
    public float[] mHighLuxPoints;
    public double getDefaultLogicalBrt(float lux) {return 0;}
    public float getHighLuxScalingFactor(float lux) {return 0;}
    public float getCurrentLogicalNit() {return 0;}
    public void setCurrentLogicalNit(float nit) {}
    protected void dump(java.io.PrintWriter writer) {}
    public RefactorNitController(android.content.Context context, DisplayDeviceConfig config,
            int displayId, ManualMaxBrightnessController manual, float initialBrightness) {}
    public float getCurrentNit(float lux, float logicalNit, boolean temporary) {return 0;}
    public void updateLogicalCurve(float lux, float nit) {}
    public void setAutoBrightnessState(boolean enabled) {}
    public void handleOnSwitchUser(int serial) {}
}
class ManualMaxBrightnessController {
    public ManualMaxBrightnessController(android.content.Context context, int displayId,
            android.os.Looper looper) {}
    public void stop() {}
}
class RefactorBrightnessUtil {
    public static double actualNitToLogicalNit(float nits, double first, double second) {return 0;}
    public static double getFirstFactor(float lux) {return 0;}
    public static double getSecondFactor(float lux) {return 0;}
}

class DaemonSensorPolicy {
    public DaemonSensorPolicy(android.content.Context context, android.hardware.SensorManager sensors,
            android.os.Looper looper, AutomaticBrightnessControllerImpl controller,
            android.hardware.Sensor main, float frontFactor, float assistFactor) {}
    public void notifyRegisterDaemonLightSensor(int state, int displayPolicy) {}
    protected void setDaemonLightSensorsEnabled(boolean enabled) {}
    protected float getMainLightSensorLux() {return Float.NaN;}
    protected float getAssistLightSensorLux() {return Float.NaN;}
    protected void stop() {}
    public void dump(java.io.PrintWriter out) {}
}
class NightWakeController {
    public boolean isNightWakeModeEnable() { return false; }
    public interface Callback { void updateNightWakeModeToSetBrt(boolean state, boolean setBrightness); }
    public NightWakeController(android.content.Context c,int id,boolean rear,android.os.Looper l, Callback cb) {}
    public void setAutoBrightnessState(boolean enabled) {}
    public void onDaemonSensorChanged(int type,float lux) {}
    public void onAmbientLuxChange(float lux) {}
    public void updateBrightnessSlider(float brightness) {}
    public void updateDisplayPowerState(int displayState) {}
    public void stop() {}
}

class PocketBrightnessPolicy extends AutomaticBrightnessControllerStub {
    float mAllowFastRateValue;
    int mResetFastRateTime;
    boolean mPendingUseFastRateDueToFirstAutoBrightness;
    boolean[] mApplyingFastRates;
    float[] mNeedUseFastRateBrightness;
    BrightnessMappingStrategy mBrightnessMapper;
    protected boolean shouldUseFastRate(float current,float target,int channel) { return false; }
    public void updateFastRateStatus(float brightness) {}
    android.hardware.SensorManager mSensorManager;
    android.hardware.Sensor mNonUiSensor;
    android.hardware.SensorEventListener mSensorListener;
    android.os.Handler mHandler;
    DualSensorPolicy mDualSensorPolicy;
    SceneDetector mSceneDetector;
    boolean mUseNonUiEnabled, mUseAssistSensorEnabled, mUseAonFlareEnabled;
    long mNotInPocketTime;
    int mAllowFastRateTime;
    float mAllowFastRateRatio, mSkipTransitionLuxValue;
    public void onNonUiSensorChanged(android.hardware.SensorEvent event) {}
    public void setNonUiSensorEnabled(boolean enabled) {}
    public boolean shouldSkipBrighteningTransition(long start, float lux, float ambient, float threshold) {return false;}
}

class RefactorAutoBrightnessAnimator {
    public RefactorAutoBrightnessAnimator(String channel) {}
    public void actualCurrentBrtToLogicalBrt(float nit) {}
    public double getCurrentNit(float timeDelta) { return 0; }
    public void updateLux(float lux, float currentNit, float targetNit) {}
    public void reset(boolean updateFactor) {}
}

class RampRateController {
    protected void updateDozeBrightnessTime() {}
    public RampRateController(android.content.Context context, DisplayPowerControllerImpl controller,
            DisplayDeviceConfig config, android.os.Looper looper, int id) {}
    public boolean isAutomaticBrightness() {return false;}
    protected float updateBrightnessRate(String property, float current, float target, float rate) {return rate;}
    protected void updateBrightnessState(boolean animating, boolean ready, boolean slow, float current,
            float sdr, float target, float targetSdr, int policy, int previous, int previousState,
            com.xiaomi.pudding.brightness.stock.brightness.BrightnessReason next,
            com.xiaomi.pudding.brightness.stock.brightness.BrightnessReason last, int state,
            boolean night, boolean sceneBoost) {}
    protected void clearAllRateModifier() {}
    protected void clearBcbcModifier() {}
    protected void clearThermalModifier() {}
    protected void onBrightnessChanged(boolean changed, boolean animating) {}
    protected void onAnimateValueChanged(boolean changed, boolean animating) {}
    protected void addHdrRateModifier(boolean entering) {}
    protected void addOverrideRateModifier(boolean entering) {}
    protected void dump(java.io.PrintWriter pw) {}
}

class LogicalDisplay {}
class TouchCoverProtectionHelper {
    TouchCoverProtectionHelper(android.content.Context context, android.os.Looper looper) {}
    void setUpLogicalDisplay(LogicalDisplay display) {}
    void configure(boolean enabled) {}
    boolean isTouchCoverProtectionActive() { return false; }
    void stop() {}
}

class TorchModeHelper {
    interface Callback {}
    public static TorchModeHelper getInstance(android.content.Context c) { return null; }
    public void registerTorchCallback(Callback cb, android.os.Handler h) {}
    public void unregisterTorchCallback(Callback cb) {}
}
abstract class TorchBrightnessPolicy implements TorchModeHelper.Callback {
    HysteresisLevelsImpl mHysteresisLevelsImpl;
    boolean mIsOverrideDragPolicy;
    public abstract void updateLogicalNit(float brightness);
    public boolean getOverrideDragMode() { return false; }
    public void updateOverrideDragMode(boolean active, float value, float lux) {}
    public float getOverrideLimitBrightness(float value, boolean manual, float lux) { return value; }
    boolean mUseAssistSensorEnabled;
    String[] mExitFacingCameraIds;
    protected boolean getIsTorchOpen() { return false; }
    protected boolean checkAssistSensorValid() { return false; }
}

abstract class SliderBrightnessPolicy {
    java.util.Set<String> mNotQRcodeComponentSet;
    java.util.Set<Float> mBrightnessTrackingSet;
    java.util.List<String> mQRcodeBlackList;
    String mNormalComponentName;
    float mNormalBrightnessSetting;
    volatile boolean mIsCameraOpen;
    NightWakeController mNightWakeController;
    BrightnessMappingStrategy mBrightnessMapper;
    public abstract boolean isPuddingHdrScene();
    public abstract float getGoodCurveMax(float lux, boolean temporary);
    public float getRefactorGoodBrightness(float lux, boolean temporary) { return 0; }
    public float limitQRCodeBrightnessMax(float max, float value,
            com.xiaomi.pudding.brightness.stock.brightness.BrightnessReason reason) { return value; }
    public boolean consumePendingBrightnessSync() { return false; }
    public void setForgroundAPPNotOverride() {}
    public void updateBrightnessToForegroundApp(float value) {}
    android.os.Handler mHandler;
    boolean mAutoBrightnessEnable;
    AutomaticBrightnessControllerImpl mAutomaticBrightnessControllerImpl;
    DisplayDeviceConfig mDisplayDeviceConfig;
    ManualMaxBrightnessController mManualMaxBrightnessController;
    RefactorNitController mRefactorNitController;
    public abstract float getCurrentAmbientLux();
    public abstract boolean getDrivingStatus();
    public void updateLogicalNit(float brightness) {}
    public float getRefactorBrightness(float lux, float logicalNit, boolean update, boolean temporary) {return 0;}
    public float getRefactorDefaultBrightness(float lux, float logicalNit, boolean update, boolean temporary) {return 0;}
}
