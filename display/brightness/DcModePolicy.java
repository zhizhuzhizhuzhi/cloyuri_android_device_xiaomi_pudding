package com.xiaomi.pudding.brightness.stock;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.hardware.display.DisplayManager;
import android.hardware.display.IDisplayManager;
import android.os.Binder;
import android.os.Handler;
import android.os.Process;
import android.os.RemoteException;
import android.os.ServiceManager;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;
import android.view.Display;

import com.android.internal.display.DcDimming;

import java.util.ArrayList;
import java.util.Arrays;

/** Stock HyperOS DC/ARR classification through AOSP's system requested-mode vote. */
public final class DcModePolicy {
    private static final String TAG = "PuddingDcModePolicy";
    private static final boolean DEFAULT_DC = true;
    private static DcModePolicy instance;
    private final Context context;
    private final DisplayManager manager;
    private final IDisplayManager service;
    private final Binder token = new Binder();
    private volatile int[] allowed;
    private volatile boolean desiredDc;
    private volatile int submissions;
    private volatile String status = "initializing";

    static synchronized void install(Context context, Handler handler) {
        if (Process.myUid() != Process.SYSTEM_UID
                || !"android".equals(context.getOpPackageName()) || instance != null) return;
        instance = new DcModePolicy(context, handler);
    }

    private DcModePolicy(Context context, Handler handler) {
        this.context = context;
        manager = context.getSystemService(DisplayManager.class);
        service = IDisplayManager.Stub.asInterface(ServiceManager.getService("display"));
        context.getContentResolver().registerContentObserver(
                Settings.System.getUriFor(DcDimming.SETTING), false,
                new ContentObserver(handler) {
                    @Override public void onChange(boolean selfChange) { update(); }
                }, UserHandle.USER_ALL);
        manager.registerDisplayListener(new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int id) {
                if (id == Display.DEFAULT_DISPLAY) update();
            }
            @Override public void onDisplayChanged(int id) {
                if (id == Display.DEFAULT_DISPLAY) update();
            }
            @Override public void onDisplayRemoved(int id) {
                if (id == Display.DEFAULT_DISPLAY) update();
            }
        }, handler);
        context.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) { update(); }
        }, new IntentFilter(Intent.ACTION_USER_SWITCHED), null, handler,
                Context.RECEIVER_NOT_EXPORTED);
        // Run after display-controller construction releases its initialization locks.
        handler.post(this::update);
    }

    static int[] classify(Display.Mode[] modes, boolean dc) {
        ArrayList<Integer> dcIds = new ArrayList<>(), pwmIds = new ArrayList<>();
        for (Display.Mode mode : modes) {
            if (mode.getParentModeId() != -1) continue;
            // HyperOS classifies equal refresh/vsync rates as DC, unequal as ARR/PWM.
            if (Math.abs(mode.getRefreshRate() - mode.getVsyncRate()) < 0.1f) {
                dcIds.add(mode.getModeId());
            } else {
                pwmIds.add(mode.getModeId());
            }
        }
        // Do not restrict displays that do not expose both actual panel families.
        if (dcIds.isEmpty() || pwmIds.isEmpty()) return null;
        ArrayList<Integer> selected = dc ? dcIds : pwmIds;
        int[] ids = new int[selected.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = selected.get(i);
        Arrays.sort(ids);
        return ids;
    }

    private void update() {
        try {
            applyModes();
        } catch (RemoteException | RuntimeException | LinkageError error) {
            status = "request failed: " + error;
            Slog.e(TAG, "Could not apply panel mode vote", error);
            try {
                DcDimming.setPolicyCapability(false, DEFAULT_DC);
            } catch (RuntimeException unavailable) {
                Slog.e(TAG, "Could not publish panel availability", unavailable);
            }
        }
    }

    private void applyModes() throws RemoteException {
        desiredDc = Settings.System.getIntForUser(context.getContentResolver(),
                DcDimming.SETTING, DEFAULT_DC ? 1 : 0, UserHandle.USER_CURRENT) == 1;
        Display display = manager.getDisplay(Display.DEFAULT_DISPLAY);
        int[] next = display == null ? null : classify(display.getSupportedModes(), desiredDc);
        if (Arrays.equals(allowed, next)) {
            DcDimming.setPolicyCapability(next != null, DEFAULT_DC);
            return;
        }
        service.requestDisplayModes(token, Display.DEFAULT_DISPLAY, next);
        allowed = next;
        submissions++;
        status = next == null ? "panel modes unavailable" : "active";
        DcDimming.setPolicyCapability(next != null, DEFAULT_DC);
        if (next != null) {
            Settings.Secure.putIntForUser(context.getContentResolver(),
                    "mimotion_pwm_enable", desiredDc ? 1 : 2, UserHandle.USER_CURRENT);
        }
        Slog.i(TAG, "DC=" + desiredDc + " allowedModes=" + Arrays.toString(next));
    }

    static synchronized String dumpPolicy() {
        if (instance == null) return "Pudding DC/PWM mode policy: not installed";
        return "Pudding DC/PWM mode policy: status=" + instance.status
                + " desiredDc=" + instance.desiredDc
                + " allowedModes=" + Arrays.toString(instance.allowed)
                + " submissions=" + instance.submissions;
    }
}
