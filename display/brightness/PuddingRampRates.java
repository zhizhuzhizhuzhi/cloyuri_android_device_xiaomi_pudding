// SPDX-License-Identifier: Apache-2.0
package com.xiaomi.pudding.brightness.stock;

/** Device-local contracts for the light, touch and backlight policies. */
public interface PuddingRampRates {
    interface TouchDisplay {
        Object lock();
        android.view.DisplayInfo infoLocked();
        android.graphics.Point physicalSizeLocked();
    }

    interface AmbientLuxListener {
        boolean deviceSupportsHbm();
        float getHbmMinimumLux();
        float getFallbackBrighteningThreshold(float lux);
        float getFallbackDarkeningThreshold(float lux);
        boolean hasValidMainLux();
        void onCachedLuxSelected();
        int MAIN_SAMPLE_HISTORY_MS = 5000;
        boolean registerMainSensor(android.hardware.SensorEventListener listener,
                android.hardware.Sensor sensor);
        void prepareMainLightSample(android.hardware.SensorEventListener listener,
                android.hardware.Sensor sensor);
        void onMainLightSample(long time, float lux);
        void pruneMainLightHistory(long cutoff);
        void clearMainLightHistory();
        boolean hasMainLightSamples();
        float calculateMainLux(long time, int horizon);
        long nextMainBrightening(long time);
        long nextMainBrightening(long time, float lux, float smallThreshold, long smallDebounce);
        long nextMainDarkening(long time);
        void setMainThresholds(float bright, float dark);
        void onAmbientLux(float lux);
        void finishAmbientLuxChange(boolean updateBrightness, boolean assist);
        void onMainSensorReady();
        void updateMainBrightness();
    }

    interface Host {
        float[] nits();
        float[] brightness();
        float hbmTransition();
        float backlight(float value);
        android.util.FloatProperty<?> hdrProperty();
        android.util.FloatProperty<?> sdrProperty();
    }
}
