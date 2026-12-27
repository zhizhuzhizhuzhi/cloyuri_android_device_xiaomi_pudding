package com.xiaomi.pudding.brightness.stock;

import android.content.Context;
import android.os.Looper;
import android.util.FloatProperty;
import android.util.MathUtils;
import com.xiaomi.pudding.brightness.stock.PuddingRampRates;
import com.xiaomi.pudding.brightness.stock.brightness.BrightnessReason;
import java.util.function.BooleanSupplier;

class DisplayPowerState {
    static FloatProperty<?> SCREEN_BRIGHTNESS_FLOAT, SCREEN_SDR_BRIGHTNESS_FLOAT;
}

class BrightnessScale {
    public static int brightnessFloatToInt(float v) {
        if (com.android.internal.display.BrightnessSynchronizer.floatEquals(v, -1f)) return 0;
        if (Float.isNaN(v)) return -1;
        return Math.round(MathUtils.constrainedMap(1f, 16383f, 0f, 1f, v));
    }
    public static float brightnessIntToFloat(int v) {
        if (v == 0) return -1f;
        if (v == -1) return Float.NaN;
        return MathUtils.constrainedMap(0f, 1f, 1f, 16383f, v);
    }
}

/**
 * The factory ramp controller runs only for ordinary SDR automatic transitions.
 * Limits, HDR, temporary overrides and doze stay with DisplayPowerController.
 */
final class DisplayPowerControllerImpl {
    private final DisplayDeviceConfig config;
    private final PocketBrightnessPolicy pocket;
    private final RefactorAutoBrightnessAnimator sdrAnimator, hdrAnimator;
    private final BooleanSupplier nightWake;
    private final RampRateController controller;
    private final float clampedHdr, peak;
    private final BrightnessReason current = new BrightnessReason();
    private final BrightnessReason previous = new BrightnessReason();
    private float previousTarget = Float.NaN;
    private int previousPolicy;
    private boolean active;

    DisplayPowerControllerImpl(Context context, Looper looper, int id, DisplayDeviceConfig config,
            PocketBrightnessPolicy pocket, RefactorAutoBrightnessAnimator sdr,
            RefactorAutoBrightnessAnimator hdr, PuddingRampRates.Host host, float minimum,
            BooleanSupplier nightWake) {
        this.config = config;
        this.pocket = pocket;
        sdrAnimator = sdr;
        hdrAnimator = hdr;
        this.nightWake = nightWake;
        DisplayPowerState.SCREEN_BRIGHTNESS_FLOAT = host.hdrProperty();
        DisplayPowerState.SCREEN_SDR_BRIGHTNESS_FLOAT = host.sdrProperty();
        clampedHdr = context.getResources().getFloat(0x11070109);
        peak = context.getResources().getFloat(0x1107002e);
        controller = new RampRateController(context, this, config, looper, id);
    }

    public boolean isVirtualDisplay() { return false; }
    public boolean isRearScreenDevice() { return false; }
    public boolean isFullAodState() { return false; }
    public boolean isFullAodStateForBrightness() { return false; }
    public boolean isAnimating(String property) { return active; }
    public boolean clampHdrBrightnessIfNeeded() { return clampedHdr != 1f; }
    public float getClampedHdrBrightnessForOprOptimize() { return clampedHdr; }
    public float getMaxHbmBrightnessForPeak() { return peak; }
    public boolean appliedFastRate(float current, float target, int channel) {
        return pocket.shouldUseFastRate(current, target, channel);
    }
    public void updateCurrentLogicalNit(boolean sdr, float current) {
        (sdr ? sdrAnimator : hdrAnimator).actualCurrentBrtToLogicalBrt(config.getNitsFromBacklight(current));
    }

    float start(float from, float target, float requested, boolean slow, int policy) {
        // Both channels are equal. Preserve the same callbacks and order as the
        // original two-channel host, then use the SDR rate for the shared frame.
        previous.set(current);
        current.set(BrightnessReason.REASON_AUTOMATIC, 0, null);
        controller.updateBrightnessState(active, true, slow, from, from, target, target,
                policy, previousPolicy, android.view.Display.STATE_ON, current, previous,
                android.view.Display.STATE_ON, nightWake.getAsBoolean(), false);
        previousPolicy = policy;
        boolean changed = !com.android.internal.display.BrightnessSynchronizer.floatEquals(
                previousTarget, target);
        previousTarget = target;
        if (changed) {
            controller.clearBcbcModifier();
            controller.clearThermalModifier();
        }
        controller.onBrightnessChanged(changed, active);
        controller.onAnimateValueChanged(changed, active);
        controller.updateBrightnessRate(DisplayPowerState.SCREEN_BRIGHTNESS_FLOAT.getName(),
                from, target, requested);
        float rate = controller.updateBrightnessRate(
                DisplayPowerState.SCREEN_SDR_BRIGHTNESS_FLOAT.getName(), from, target, requested);
        active = true;
        return Float.isFinite(rate) && rate > 0 ? rate : requested;
    }

    boolean isAutomatic() { return controller.isAutomaticBrightness(); }
    void dump(java.io.PrintWriter pw) { controller.dump(pw); }

    void stop() {
        active = false;
        controller.clearAllRateModifier();
    }
}
