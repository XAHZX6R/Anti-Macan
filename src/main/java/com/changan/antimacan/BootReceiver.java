package com.changan.antimacan;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.service.notification.NotificationListenerService;
import android.util.Log;
import com.changan.antimacan.core.AntiMacanConfig;

/**
 * Автозагрузка «Анти-Макан» при старте ГУ (включая ранний LOCKED_BOOT_COMPLETED и обновление пакета).
 * Восстанавливает последнее сохранённое состояние (ВКЛ/ВЫКЛ, список исполнителей, счётчик).
 */
public final class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "AntiMacanWatcher";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        AntiMacanConfig cfg = PrefsRepo.load(context);
        Log.i(TAG, "BootReceiver (" + action + "): restored enabled=" + cfg.isEnabled()
                + ", autostart=" + cfg.isAutostartEnabled()
                + ", artists=" + cfg.getBlockedArtists()
                + ", skipped=" + cfg.getSkippedCount());

        if (!cfg.isAutostartEnabled()) {
            return;
        }

        try {
            if (MediaWatchListenerService.isNotificationAccessGranted(context)) {
                NotificationListenerService.requestRebind(
                        new ComponentName(context, MediaWatchListenerService.class));
            }
        } catch (Throwable t) {
            Log.w(TAG, "BootReceiver requestRebind warn: " + t.getMessage());
        }

        AntiMacanBootService.syncAutostartState(context);
    }
}
