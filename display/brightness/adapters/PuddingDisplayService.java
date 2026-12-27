// SPDX-License-Identifier: Apache-2.0
package com.xiaomi.pudding.brightness.stock;

import android.content.Context;
import android.util.Slog;

import com.android.internal.os.BackgroundThread;
import com.android.server.SystemService;

/** Mode selection remains available when the user disables automatic brightness. */
public final class PuddingDisplayService extends SystemService {
    public PuddingDisplayService(Context context) {
        super(context);
    }

    @Override
    public void onStart() {}

    @Override
    public void onBootPhase(int phase) {
        if (phase != PHASE_BOOT_COMPLETED) return;
        BackgroundThread.getHandler().post(() -> {
            try {
                DcModePolicy.install(getContext(), BackgroundThread.getHandler());
            } catch (RuntimeException | LinkageError e) {
                Slog.e("PuddingDisplayService", "Panel mode control unavailable", e);
            }
        });
    }
}
