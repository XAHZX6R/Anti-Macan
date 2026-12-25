package com.changan.antimacan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.util.Log;
import com.changan.antimacan.core.AntiMacanConfig;

/**
 * Фоновый сторожевой сервис автозагрузки «Анти-Макан»:
 * 1) Защищает процесс от фонового киллера Changan CommonService (KILL_BACKGROUND_PROCESSES).
 * 2) При старте системы и каждые 15 с проверяет привязку MediaWatchListenerService и вызывает requestRebind,
 *    восстанавливая последнее сохранённое состояние фильтра (ВКЛ/ВЫКЛ, список артистов, счётчик).
 */
public final class AntiMacanBootService extends Service {
    private static final String TAG = "AntiMacanWatcher";
    private static final String CHANNEL_ID = "antimacan_guard_channel";
    private static final int NOTIF_ID = 4902;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            ensureListenerBound();
            handler.postDelayed(this, 15000L);
        }
    };

    public static void syncAutostartState(Context ctx) {
        if (ctx == null) return;
        AntiMacanConfig cfg = PrefsRepo.load(ctx);
        Intent svc = new Intent(ctx, AntiMacanBootService.class);
        try {
            if (cfg.isAutostartEnabled()) {
                ctx.startForegroundService(svc);
            } else {
                ctx.stopService(svc);
            }
        } catch (Throwable t) {
            Log.w(TAG, "syncAutostartState warn: " + t.getMessage());
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundMinimal();
        handler.post(watchdog);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        AntiMacanConfig cfg = PrefsRepo.load(this);
        Log.i(TAG, "AntiMacanBootService активен: enabled=" + cfg.isEnabled()
                + ", autostart=" + cfg.isAutostartEnabled()
                + ", artists=" + cfg.getBlockedArtists()
                + ", skipped=" + cfg.getSkippedCount());
        if (!cfg.isAutostartEnabled()) {
            stopForeground(Service.STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        ensureListenerBound();
        MediaWatchListenerService.triggerImmediateCheck();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(watchdog);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void ensureListenerBound() {
        if (!MediaWatchListenerService.isNotificationAccessGranted(this)) {
            return;
        }
        if (!MediaWatchListenerService.isConnectedLive()) {
            try {
                ComponentName cn = new ComponentName(this, MediaWatchListenerService.class);
                NotificationListenerService.requestRebind(cn);
                Log.i(TAG, "Выполнен requestRebind для MediaWatchListenerService");
            } catch (Throwable t) {
                Log.w(TAG, "requestRebind ошибка: " + t.getMessage());
            }
        }
    }

    private void startForegroundMinimal() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Анти-Макан (автозапуск)",
                    NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Notification notif = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_next)
                .setContentTitle("Анти-Макан")
                .setContentText("Фоновый фильтр исполнителей активен")
                .setOngoing(true)
                .build();
        startForeground(NOTIF_ID, notif);
    }
}
