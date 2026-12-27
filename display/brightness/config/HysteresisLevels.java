package com.xiaomi.pudding.brightness.stock.config;

import com.xiaomi.pudding.brightness.stock.PuddingRampRates.AmbientLuxListener;

public class HysteresisLevels {
    private final AmbientLuxListener host;

    public HysteresisLevels(AmbientLuxListener host) {
        this.host = host;
    }

    public float getBrighteningThreshold(float lux) {
        return host.getFallbackBrighteningThreshold(lux);
    }

    public float getDarkeningThreshold(float lux) {
        return host.getFallbackDarkeningThreshold(lux);
    }
}
