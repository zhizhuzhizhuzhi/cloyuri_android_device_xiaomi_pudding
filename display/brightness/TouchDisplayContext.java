package com.xiaomi.pudding.brightness.stock;

import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Point;
import android.view.DisplayInfo;
import com.xiaomi.pudding.brightness.stock.PuddingRampRates.TouchDisplay;

final class TouchDisplayContext extends ContextWrapper {
    private final TouchDisplay host;
    TouchDisplayContext(Context context, TouchDisplay host) {
        super(context);
        this.host = host;
    }
    static TouchDisplayContext getInstance(Context context) {
        return (TouchDisplayContext) context;
    }
    Object getSyncRoot() { return host.lock(); }
}

// The factory helper reads both geometry records while holding the display service lock.
final class LogicalDisplay {
    private final TouchDisplay host;
    LogicalDisplay(TouchDisplay host) { this.host = host; }
    DisplayInfo getDisplayInfoLocked() { return host.infoLocked(); }
    DisplayDevice getPrimaryDisplayDeviceLocked() {
        Point size = host.physicalSizeLocked();
        return size == null ? null : new DisplayDevice(size);
    }
}

final class DisplayDevice {
    private final DisplayDeviceInfo info;
    DisplayDevice(Point size) { info = new DisplayDeviceInfo(size); }
    DisplayDeviceInfo getDisplayDeviceInfoLocked() { return info; }
}

final class DisplayDeviceInfo {
    final int width, height;
    DisplayDeviceInfo(Point size) {
        width = size.x;
        height = size.y;
    }
}
