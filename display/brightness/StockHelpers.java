package com.xiaomi.pudding.brightness.stock;

import android.content.res.TypedArray;
import android.os.SystemClock;
import com.xiaomi.pudding.brightness.stock.PuddingRampRates.AmbientLuxListener;

// ABI adapters between original Xiaomi policy bytecode and the AOSPA host.
// No lux filtering, source selection, hysteresis or scheduling is implemented here.
class AutomaticBrightnessControllerStub {
    static int HANDLE_MAIN_LUX_EVENT=1, HANDLE_ASSIST_LUX_EVENT=2,
            DUAL_SENSOR_LUX_INVALID=0, USE_MAIN_LIGHT_SENSOR=1, USE_ASSIST_LIGHT_SENSOR=2;
    public interface DualSensorPolicyListener {
        float calculateFastAmbientLux(long time);
        float calculateSlowAmbientLux(long time);
        float getAmbientLux();
        float getBrighteningThreshold();
        float getDarkeningThreshold();
        long getSmallBrighteningDebounce();
        float getSmallBrighteningThreshold();
        void removeUpdateAmbientLuxMessage();
        void sendUpdateAmbientLuxMessage(long time);
        void updateAmbientLux(int event,float lux,boolean updateLux,boolean updateBrightness);
        long updateNextBrighteningTransition(long time);
        long updateNextBrighteningTransition(long time,float lux);
        long updateNextDarkeningTransition(long time);
        boolean useDaemonSensorPolicyInProgress();
    }
}
class AutomaticBrightnessControllerImpl extends TorchBrightnessPolicy {
    static final int SENSOR_TYPE_ASSIST_LIGHT_FOV=33172112, SENSOR_TYPE_LIGHT_FOV=33172111;
    NightWakeController nightWake;
    public void onDaemonSensorChanged(int type, float lux) {
        if (nightWake != null) nightWake.onDaemonSensorChanged(type, lux);
    }
    boolean aon, game;
    SliderBrightnessPolicy slider;
    @Override public void updateLogicalNit(float value) { slider.updateLogicalNit(value); }
    DualSensorPolicy policy;
    protected boolean isUseMainLightSensor() { return policy.updateBrightnessUsingMainLightSensor(); }
    protected void shouldResetAssistSensorValue() { policy.shouldResetAssistSensorValue(); }
    public void notifyDrivingModeChange(boolean active) {} // Xiaomi telemetry only
    public void updateExpId(int id) {} // Xiaomi telemetry only
    protected boolean isAonFlareEnabled() { return aon; }
    public boolean isRearScreenDevice() { return false; } // Pudding has one display.
    public boolean isGameSceneEnabled() { return game; }
    // Original controller forwards these two callbacks to brightness statistics.
    public void notifyAonFlareEvents(int kind,float lux) {}
    public void notifyUpdateBrightness() {}
}
class HysteresisLevelsStub {
    public float getBrighteningThreshold(float lux) { throw new IllegalStateException("stock spline missing"); }
    public float getBrighteningSmallThreshold(float lux) { throw new IllegalStateException("stock spline missing"); }
    public float getDarkeningThreshold(float lux) { throw new IllegalStateException("stock spline missing"); }
}
class HighBrightnessModeController {
    final com.xiaomi.pudding.brightness.stock.config.HighBrightnessModeData data =
            new com.xiaomi.pudding.brightness.stock.config.HighBrightnessModeData();
    private final AmbientLuxListener host;
    HighBrightnessModeController(AmbientLuxListener host) { this.host = host; }
    public boolean deviceSupportsHbm() { return host.deviceSupportsHbm(); }
    public com.xiaomi.pudding.brightness.stock.config.HighBrightnessModeData getHbmData() {
        data.minimumLux = host.getHbmMinimumLux();
        return data;
    }
}
abstract class BrightnessMappingStrategy {
    public abstract float convertToNits(float brightness);
    public abstract float convertToBrightness(float nits);
    public float getBrightnessFromNits(float nits) { return convertToBrightness(nits); }
    public static float[] getFloatArray(TypedArray a) {
        int count = a.length();
        float[] values = new float[count];
        for (int i = 0; i < count; i++) {
            values[i] = a.getFloat(i, -1.0f);
        }
        a.recycle();
        return values;
    }
}
class DisplayDebugConfig { static boolean DEBUG_ABC=false, DEBUG_LDA=false, DEBUG_DPC=false; }

class StockResources {
    static volatile android.content.res.Resources resources;
    public static android.content.res.Resources getSystem() {
        return java.util.Objects.requireNonNull(resources);
    }
}

class DisplayDeviceConfig {
    com.xiaomi.pudding.brightness.stock.PuddingRampRates.Host host;
    public float getBacklightFromBrightness(float brightness) { return host.backlight(brightness); }
    float[] nits, brightness;
    com.xiaomi.pudding.brightness.stock.config.HighBrightnessModeData hbm;
    public float[] getNits() { return nits; }
    public float[] getBrightness() { return brightness; }
    public com.xiaomi.pudding.brightness.stock.config.HighBrightnessModeData getHighBrightnessModeData() { return hbm; }
    final java.util.function.DoubleUnaryOperator toNits, fromNits;
    DisplayDeviceConfig(java.util.function.DoubleUnaryOperator toNits,
            java.util.function.DoubleUnaryOperator fromNits) {
        this.toNits = toNits;
        this.fromNits = fromNits;
    }
    public float getNitsFromBacklight(float backlight) { return (float) toNits.applyAsDouble(backlight); }
    public float getBrightnessFromNit(float nits) { return (float) fromNits.applyAsDouble(nits); }
}
