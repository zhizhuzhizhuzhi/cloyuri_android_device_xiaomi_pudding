// SPDX-License-Identifier: Apache-2.0
package com.xiaomi.pudding.brightness.stock;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Point;
import android.hardware.Sensor;
import android.hardware.SensorEventListener;
import android.hardware.display.DisplayManagerGlobal;
import android.os.Handler;
import android.os.SystemClock;
import android.os.UserManager;
import android.util.FloatProperty;
import android.util.Slog;
import android.view.Display;
import android.view.DisplayInfo;

import com.android.server.cloyuri.DeviceHardware.LightDisplay;
import com.android.server.cloyuri.DeviceHardware.LightFusion;
import com.android.server.cloyuri.DeviceHardware.LightSensorConfig;
import com.android.server.display.DisplayDeviceConfig;
import com.android.server.display.config.HighBrightnessModeData;

import java.util.function.BiConsumer;
import java.util.function.DoubleUnaryOperator;

/**
 * Owns the factory auto-brightness session. Manual, doze, HDR and throttled
 * transitions do not enter the device animator. No panel state is shared
 * with another display. All mutable state belongs to the display handler.
 */
public final class PuddingPanel implements LightFusion, PuddingRampRates.Host,
        PuddingRampRates.AmbientLuxListener, PuddingRampRates.TouchDisplay {
    private static final String TAG = "PuddingStockBrightness";
    private static final float REFACTOR_MAX_NIT = 1060f;
    private static final float MAX_DBV_DIFF = Float.intBitsToFloat(0x3ce9874c);

    private final Handler handler;
    private final LightSensorConfig config;
    private final LightDisplay display;
    private final DisplayDeviceConfig panel;
    private final HighBrightnessModeData hbm;
    private final BiConsumer<Float, Float> receiver;
    private final MainLightHistory samples;
    private final Entry entry;
    private final UserManager users;
    private final Object geometryLock = new Object();
    private final DisplayInfo geometry = new DisplayInfo();
    private DisplayPowerControllerImpl rates;
    private boolean closed, valid, cached;
    private int sampleRate, user = -1, state = -1, policy = -1, ramp;
    private float ambient = -1f, bright, dark;
    private float lastAutomatic = Float.NaN;
    private int mapped, frames;
    private final Runnable refresh = () -> dispatch(Float.NaN, false);

    public PuddingPanel(Context context, Handler handler, LightSensorConfig config,
            BiConsumer<Float, Float> receiver) throws Exception {
        this.config = config;
        this.handler = handler;
        this.receiver = receiver;
        display = config.display();
        panel = display.panel();
        hbm = panel.getHighBrightnessModeData();
        if (panel.getNits() == null || panel.getBrightness() == null || display.mapper() == null) {
            throw new IllegalStateException("Panel calibration unavailable");
        }
        users = context.getSystemService(UserManager.class);
        samples = new MainLightHistory(config.longHorizon());
        int[] settings = {config.rate(), config.warmUp(), config.shortHorizon(),
                config.longHorizon(), 0};
        long[] debounce = {config.brightening(), config.darkening()};
        entry = new Entry(context, config.manager(), config.sensor(), handler, settings,
                debounce, this);
        try {
            float initial = display.initialBrightness();
            if (!(initial > 0f && initial <= 1f)) initial = panel.getBrightnessDefault();
            entry.initializeNits(Display.DEFAULT_DISPLAY, initial, t -> toNits((float) t),
                    n -> fromNits((float) n), t -> display.mapper().convertToNits((float) t),
                    n -> display.mapper().getBrightnessFromNits((float) n));
            entry.initializeWake(Display.DEFAULT_DISPLAY, panel.getBrightnessMinimum(),
                    () -> cached, () -> handler.post(refresh),
                    () -> display.mapper().getBrightness(0f));
            rates = entry.createRates(this, Display.DEFAULT_DISPLAY);
            entry.initializeTouch(this);
            selectUser(ActivityManager.getCurrentUser());
            entry.setAutoMode(true);
            entry.setEnabled(true, SystemClock.uptimeMillis());
            displayState(display.state(), display.policy());
            Slog.i(TAG, "Panel mapping active, auto rates " + panel.getBrightnessRampFastIncrease()
                    + "/" + panel.getBrightnessRampSlowIncrease());
        } catch (RuntimeException | LinkageError error) {
            try {
                close();
            } catch (RuntimeException | LinkageError closing) {
                error.addSuppressed(closing);
            }
            throw error;
        }
    }

    private void selectUser(int next) {
        if (user == next) return;
        int serial = users.getUserSerialNumber(next);
        if (serial >= 0) {
            entry.switchBrightnessUser(serial);
            user = next;
        }
    }

    @Override public void displayState(int value, int request) {
        if (closed || (value == state && policy == request)) return;
        boolean waking = value == Display.STATE_ON && state != Display.STATE_ON;
        state = value;
        policy = request;
        entry.displayPowerState(value);
        entry.configureDaemon(1, request, value, waking && !valid);
    }

    @Override public void close() {
        if (closed) return;
        closed = true;
        ++ramp;
        handler.removeCallbacks(refresh);
        RuntimeException failure = Entry.release(null,
                () -> entry.setEnabled(false, SystemClock.uptimeMillis()));
        failure = Entry.release(failure, () -> entry.setAutoMode(false));
        failure = Entry.release(failure, entry::stopNits);
        if (failure != null) throw failure;
    }

    @Override public float brightness(float lux, float adjustment, int currentUser) {
        selectUser(currentUser);
        if (!(adjustment > 0f && adjustment <= 1f)) return Float.NaN;
        entry.setUserTarget(adjustment);
        return adjustment;
    }

    @Override public float mapBrightness(float lux, float standard, boolean manual) {
        if (closed || !Float.isFinite(standard)) return Float.NaN;
        float value = entry.targetBrightness(lux, standard, manual);
        if (!(value > 0f && value <= 1f)) return Float.NaN;
        lastAutomatic = value;
        mapped++;
        return value;
    }

    @Override public boolean pendingBrightness() {
        return entry.isNeedSkipBrightnessChange();
    }

    private void dispatch(float lux, boolean update) {
        if (closed) return;
        handler.post(() -> {
            if (!closed) receiver.accept(lux, update ? Float.valueOf(lux) : null);
        });
    }

    @Override public boolean registerMainSensor(SensorEventListener listener, Sensor sensor) {
        sampleRate = display.initialRate() > 0 ? display.initialRate() : config.rate();
        return config.manager().registerListener(listener, sensor, sampleRate * 1000, handler);
    }

    @Override public void prepareMainLightSample(SensorEventListener listener, Sensor sensor) {
        if (!samples.isEmpty() || sampleRate == config.rate()) return;
        config.manager().unregisterListener(listener, sensor);
        if (config.manager().registerListener(listener, sensor, config.rate() * 1000, handler)) {
            sampleRate = config.rate();
        } else {
            config.manager().registerListener(listener, sensor, sampleRate * 1000, handler);
            Slog.w(TAG, "Could not switch ALS to normal sampling rate");
        }
    }

    @Override public void onMainLightSample(long time, float lux) { samples.add(time, lux); }
    @Override public void pruneMainLightHistory(long cutoff) { samples.prune(cutoff); }
    @Override public void clearMainLightHistory() { samples.clear(); }
    @Override public boolean hasMainLightSamples() { return !samples.isEmpty(); }
    @Override public boolean hasValidMainLux() { return valid; }
    @Override public void onCachedLuxSelected() { cached = true; }
    @Override public void onMainSensorReady() { valid = true; cached = false; }
    @Override public void updateMainBrightness() { dispatch(ambient, true); }
    @Override public void onAmbientLux(float lux) { ambient = lux; }
    @Override public void finishAmbientLuxChange(boolean update, boolean assist) {
        // A rear reading may be ready before the first front sample.
        if (ambient >= 0f && Float.isFinite(ambient)) {
            dispatch(ambient, update && (valid || assist || cached));
        }
    }

    @Override public float calculateMainLux(long time, int horizon) {
        return samples.lux(time, horizon);
    }
    @Override public void setMainThresholds(float up, float down) { bright = up; dark = down; }
    @Override public long nextMainBrightening(long now) {
        return samples.transition(now, bright, config.brightening(), true);
    }
    @Override public long nextMainBrightening(long now, float lux, float small, long debounce) {
        return lux < bright ? samples.transition(now, small, debounce, true)
                : nextMainBrightening(now);
    }
    @Override public long nextMainDarkening(long now) {
        return samples.transition(now, dark, config.darkening(), false);
    }

    @Override public boolean deviceSupportsHbm() { return hbm != null; }
    @Override public float getHbmMinimumLux() { return hbm == null ? 0 : hbm.minimumLux; }
    @Override public float getFallbackBrighteningThreshold(float lux) {
        return (float) display.brighteningThreshold().applyAsDouble(lux);
    }
    @Override public float getFallbackDarkeningThreshold(float lux) {
        return (float) display.darkeningThreshold().applyAsDouble(lux);
    }
    @Override public float hbmTransition() { return hbm == null ? Float.NaN : hbm.transitionPoint; }
    @Override public float[] nits() { return panel.getNits().clone(); }
    @Override public float[] brightness() { return panel.getBrightness().clone(); }
    @Override public float backlight(float value) { return panel.getBacklightFromBrightness(value); }
    @Override public FloatProperty<?> hdrProperty() { return display.hdrProperty(); }
    @Override public FloatProperty<?> sdrProperty() { return display.sdrProperty(); }
    @Override public Object lock() { return geometryLock; }
    @Override public DisplayInfo infoLocked() {
        DisplayInfo info = DisplayManagerGlobal.getInstance().getDisplayInfo(Display.DEFAULT_DISPLAY);
        if (info == null) throw new IllegalStateException("Missing default display");
        geometry.copyFrom(info);
        return geometry;
    }
    @Override public Point physicalSizeLocked() {
        Display.Mode mode = infoLocked().getMode();
        return new Point(mode.getPhysicalWidth(), mode.getPhysicalHeight());
    }

    private float toNits(float value) {
        return panel.getNitsFromBacklight(value);
    }

    private float fromNits(float value) {
        float backlight = panel.getBacklightFromNits(value);
        return panel.getBrightnessFromBacklight(Math.max(0f, Math.min(1f, backlight)));
    }

    @Override public DoubleUnaryOperator animation(float from, float to, float requested,
            int requestPolicy, boolean night) {
        if (closed || from == to || !(requested > 0)) return null;
        float begin = toNits(from);
        float end = toNits(to);
        if (!(begin >= 0f && end >= 0f)) return null;
        entry.updateFastBrightness(to);
        boolean slow = requested == (from < to ? panel.getBrightnessRampSlowIncrease()
                : panel.getBrightnessRampSlowDecrease());
        float rate = rates.start(from, to, requested, slow, requestPolicy);
        entry.resetRamp(true, true);
        entry.updateRampLux(true, Math.min(begin, REFACTOR_MAX_NIT), Math.min(end, REFACTOR_MAX_NIT));
        DoubleUnaryOperator frame = entry.frameNit(true);
        int generation = ++ramp;
        return new DoubleUnaryOperator() {
            private float value = from;
            private double lastNit = begin;
            private boolean useRate = !rates.isAutomatic();

            @Override public double applyAsDouble(double seconds) {
                if (closed || generation != ramp || !Double.isFinite(seconds)) return Double.NaN;
                float delta = (float) Math.abs(seconds);
                if (delta == 0) return value;
                boolean up = to > from;
                float next = Float.NaN;
                if (!useRate && Math.round(toNits(value) * 100f) / 100f < REFACTOR_MAX_NIT) {
                    double nit = frame.applyAsDouble(delta);
                    if (Double.isFinite(nit)) {
                        next = Math.abs(nit - lastNit) < 1.0e-16 ? to : fromNits((float) nit);
                        lastNit = nit;
                    }
                    if (!Float.isFinite(next) || Math.abs(next - value) >= MAX_DBV_DIFF
                            || (up ? next <= value : next >= value)) useRate = true;
                } else {
                    useRate = true;
                }
                if (useRate) next = value + (up ? 1f : -1f) * rate * delta;
                value = up ? Math.min(to, next) : Math.max(to, next);
                frames++;
                if (value == to) rates.stop();
                return value;
            }
        };
    }

    @Override public String toString() {
        return "Pudding panel: mapped=" + mapped + " frames=" + frames
                + " brightness=" + lastAutomatic + " sampleMs=" + sampleRate
                + " fastRate=" + panel.getBrightnessRampFastIncrease()
                + " slowRate=" + panel.getBrightnessRampSlowIncrease() + "\n" + entry.dump();
    }
}
