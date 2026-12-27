// SPDX-License-Identifier: Apache-2.0
package com.xiaomi.pudding.brightness.stock;

import java.util.Arrays;

/**
 * The main sensor is on the display handler's uptime clock. Retain the last
 * reading at the left edge, including when the HAL stops sending identical lux.
 */
final class MainLightHistory {
    private static final int PREDICTION_MS = 100;
    private final int weightIntercept;
    private int count;
    private long[] time = new long[32];
    private float[] light = new float[32];

    MainLightHistory(int horizon) {
        weightIntercept = horizon;
    }

    void add(long now, float lux) {
        prune(now - PuddingRampRates.AmbientLuxListener.MAIN_SAMPLE_HISTORY_MS);
        if (count == time.length) {
            time = Arrays.copyOf(time, count * 2);
            light = Arrays.copyOf(light, count * 2);
        }
        time[count] = now;
        light[count++] = lux;
    }

    void prune(long cutoff) {
        if (count == 0) return;
        int first = 0;
        while (first + 1 < count && time[first + 1] <= cutoff) ++first;
        if (first > 0) {
            count -= first;
            System.arraycopy(time, first, time, 0, count);
            System.arraycopy(light, first, light, 0, count);
        }
        time[0] = Math.max(cutoff, time[0]);
    }

    void clear() { count = 0; }
    boolean isEmpty() { return count == 0; }

    private float integral(long x) {
        return x * (x * 0.5f + weightIntercept);
    }

    float lux(long now, int horizon) {
        if (isEmpty()) return -1;
        long start = now - horizon;
        int first = 0;
        while (first + 1 < count && time[first + 1] <= start) ++first;
        float sum = 0;
        float total = 0;
        long endDelta = PREDICTION_MS;
        for (int i = count - 1; i >= first; --i) {
            long startDelta = Math.max(time[i], start) - now;
            float weight = integral(endDelta) - integral(startDelta);
            sum += light[i] * weight;
            total += weight;
            endDelta = startDelta;
        }
        return sum / total;
    }

    long transition(long now, float threshold, long delay, boolean brighten) {
        long since = now;
        for (int i = count - 1; i >= 0; --i) {
            if (brighten ? light[i] <= threshold : light[i] >= threshold) break;
            since = time[i];
        }
        return since + delay;
    }
}
