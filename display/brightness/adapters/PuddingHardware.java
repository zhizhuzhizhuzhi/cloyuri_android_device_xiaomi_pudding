// SPDX-License-Identifier: Apache-2.0
package com.xiaomi.pudding.brightness.stock;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Handler;

import com.android.server.cloyuri.DeviceHardware;

import dalvik.system.PathClassLoader;

import java.lang.reflect.Constructor;
import java.util.function.BiConsumer;

/** Keep the factory DEX off the shared system server class path. */
public final class PuddingHardware extends DeviceHardware {
    @Override
    public float panelRampRate(int units, float frameworkRate) {
        return units > 0 ? android.util.MathUtils.constrainedMap(0f, 1f, 1f, 16383f, units)
                : frameworkRate;
    }

    @Override
    public boolean supportsLightFusion(Sensor sensor) {
        return sensor != null && sensor.getType() == Sensor.TYPE_LIGHT;
    }

    @Override
    public LightFusion createLightFusion(Context context, Handler handler, LightSensorConfig config,
            BiConsumer<Float, Float> receiver) throws ReflectiveOperationException {
        if (config.display() == null) return null;
        return Api.CREATE.newInstance(context, handler, config, receiver);
    }

    private static final class Api {
        static final Constructor<? extends LightFusion> CREATE;
        static {
            try {
                ClassLoader loader = new PathClassLoader(
                        "/system_ext/framework/PuddingStockBrightness.jar",
                        PuddingHardware.class.getClassLoader());
                CREATE = loader.loadClass("com.xiaomi.pudding.brightness.stock.PuddingPanel")
                        .asSubclass(LightFusion.class)
                        .getConstructor(Context.class, Handler.class, LightSensorConfig.class,
                                BiConsumer.class);
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }
}
