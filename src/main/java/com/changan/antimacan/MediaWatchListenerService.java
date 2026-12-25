package com.changan.antimacan;

import android.content.ComponentName;
import android.content.Context;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import android.view.KeyEvent;
import com.changan.antimacan.core.AntiMacanConfig;
import com.changan.antimacan.core.ArtistBlockMatcher;
import com.changan.antimacan.core.MediaSourceFormatter;
import com.changan.antimacan.core.TrackSkipGuard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Системный слушатель всех аудиосессий ГУ (Bluetooth AVRCP с телефона, Яндекс.Музыка, Spotify, CarPlay, USB).
 * Стартует автоматически вместе с Android и мгновенно переключает запрещённых исполнителей на следующий трек.
 */
public final class MediaWatchListenerService extends NotificationListenerService {
    private static final String TAG = "AntiMacanWatcher";

    public interface LiveUiListener {
        void onStateUpdated(String nowPlayingText, String lastSkipText, int skippedCount, boolean accessGranted);

        default void onRichStateUpdated(
                String sourceBadge,
                String trackTitle,
                boolean isPlaying,
                String lastSkipText,
                int skippedCount,
                boolean accessGranted,
                boolean serviceConnected) {
            onStateUpdated(trackTitle, lastSkipText, skippedCount, accessGranted);
        }
    }

    private static volatile MediaWatchListenerService activeInstance = null;
    private static volatile boolean connectedLive = false;
    private static volatile LiveUiListener uiListener = null;
    private static volatile String lastNowPlaying = "Эфир тихий — включите музыку";
    private static volatile String lastSourceBadge = "ЭФИР";
    private static volatile String lastTrackLine = "Эфир тихий — включите музыку в плеере или по Bluetooth";
    private static volatile boolean lastIsPlaying = false;

    public static boolean isConnectedLive() {
        return activeInstance != null && connectedLive;
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Map<MediaController, MediaController.Callback> attachedControllers = new HashMap<>();
    private final TrackSkipGuard skipGuard = new TrackSkipGuard();

    private MediaSessionManager sessionManager;
    private ComponentName listenerComponent;

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChangedListener =
            controllers -> mainHandler.post(() -> syncControllers(controllers));

    private final Runnable periodicCheck = new Runnable() {
        @Override
        public void run() {
            refreshAndInspectAll();
            mainHandler.postDelayed(this, 1300L);
        }
    };

    public static void setUiListener(LiveUiListener l, Context ctx) {
        uiListener = l;
        notifyUi(ctx);
        MediaWatchListenerService inst = activeInstance;
        if (inst != null) {
            inst.mainHandler.post(inst::refreshAndInspectAll);
        }
    }

    public static void triggerImmediateCheck() {
        MediaWatchListenerService inst = activeInstance;
        if (inst != null) {
            inst.skipGuard.reset();
            inst.mainHandler.post(inst::refreshAndInspectAll);
        }
    }

    public static boolean isNotificationAccessGranted(Context ctx) {
        if (ctx == null) return false;
        String flat = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        if (flat == null || flat.isEmpty()) return false;
        String myPkg = ctx.getPackageName();
        return flat.contains(myPkg + "/");
    }

    private static void notifyUi(Context ctx) {
        LiveUiListener l = uiListener;
        if (l != null && ctx != null) {
            AntiMacanConfig cfg = PrefsRepo.load(ctx);
            boolean granted = isNotificationAccessGranted(ctx);
            l.onRichStateUpdated(
                    lastSourceBadge,
                    lastTrackLine,
                    lastIsPlaying,
                    cfg.getLastSkippedInfo(),
                    cfg.getSkippedCount(),
                    granted,
                    isConnectedLive());
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        activeInstance = this;
        listenerComponent = new ComponentName(this, MediaWatchListenerService.class);
        sessionManager = (MediaSessionManager) getSystemService(Context.MEDIA_SESSION_SERVICE);
        AntiMacanBootService.syncAutostartState(this);
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        activeInstance = this;
        connectedLive = true;
        AntiMacanConfig restored = PrefsRepo.load(this);
        Log.i(TAG, "MediaWatchListenerService подключён к MediaSessionManager | restored enabled="
                + restored.isEnabled() + ", artists=" + restored.getBlockedArtists()
                + ", skipped=" + restored.getSkippedCount());
        try {
            if (sessionManager != null) {
                sessionManager.addOnActiveSessionsChangedListener(sessionsChangedListener, listenerComponent, mainHandler);
            }
        } catch (Throwable t) {
            Log.e(TAG, "Ошибка подписки на активные сессии", t);
        }
        mainHandler.removeCallbacks(periodicCheck);
        mainHandler.post(periodicCheck);
    }

    @Override
    public void onListenerDisconnected() {
        connectedLive = false;
        mainHandler.removeCallbacks(periodicCheck);
        try {
            if (sessionManager != null) {
                sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener);
            }
        } catch (Throwable ignored) {
        }
        clearAttachedControllers();
        try {
            if (PrefsRepo.load(this).isAutostartEnabled() && isNotificationAccessGranted(this)) {
                requestRebind(new ComponentName(this, MediaWatchListenerService.class));
            }
        } catch (Throwable ignored) {
        }
        super.onListenerDisconnected();
    }

    @Override
    public void onDestroy() {
        connectedLive = false;
        mainHandler.removeCallbacks(periodicCheck);
        clearAttachedControllers();
        if (activeInstance == this) {
            activeInstance = null;
        }
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        mainHandler.post(this::refreshAndInspectAll);
    }

    private void refreshAndInspectAll() {
        if (sessionManager == null || !isNotificationAccessGranted(this)) {
            notifyUi(this);
            return;
        }
        try {
            List<MediaController> active = sessionManager.getActiveSessions(listenerComponent);
            syncControllers(active);
        } catch (Throwable t) {
            Log.w(TAG, "getActiveSessions failed: " + t.getMessage());
        }
    }

    private void syncControllers(List<MediaController> controllers) {
        clearAttachedControllers();
        if (controllers == null || controllers.isEmpty()) {
            lastSourceBadge = "ЭФИР";
            lastTrackLine = "Эфир тихий — включите музыку в плеере или по Bluetooth";
            lastIsPlaying = false;
            lastNowPlaying = lastTrackLine;
            notifyUi(this);
            return;
        }

        boolean foundPlayingSummary = false;
        for (final MediaController mc : controllers) {
            if (mc == null) continue;
            MediaController.Callback cb = new MediaController.Callback() {
                @Override
                public void onPlaybackStateChanged(PlaybackState state) {
                    inspectController(mc);
                }

                @Override
                public void onMetadataChanged(MediaMetadata metadata) {
                    inspectController(mc);
                }
            };
            try {
                mc.registerCallback(cb, mainHandler);
                attachedControllers.put(mc, cb);
            } catch (Throwable ignored) {
            }
            if (inspectController(mc)) {
                foundPlayingSummary = true;
            }
        }

        if (!foundPlayingSummary) {
            // Если все плееры на паузе, показываем верхнюю сессию
            updateNowPlayingLabel(controllers.get(0), false);
            notifyUi(this);
        }
    }

    private void clearAttachedControllers() {
        for (Map.Entry<MediaController, MediaController.Callback> e : attachedControllers.entrySet()) {
            try {
                e.getKey().unregisterCallback(e.getValue());
            } catch (Throwable ignored) {
            }
        }
        attachedControllers.clear();
    }

    private boolean inspectController(MediaController mc) {
        if (mc == null) return false;
        PlaybackState ps = mc.getPlaybackState();
        MediaMetadata meta = mc.getMetadata();

        int state = ps != null ? ps.getState() : PlaybackState.STATE_NONE;
        boolean playing = (state == PlaybackState.STATE_PLAYING
                || state == PlaybackState.STATE_BUFFERING
                || state == PlaybackState.STATE_FAST_FORWARDING);

        if (playing) {
            updateNowPlayingLabel(mc, true);
        }

        if (meta == null) {
            notifyUi(this);
            return playing;
        }

        String artist = strMeta(meta, MediaMetadata.METADATA_KEY_ARTIST);
        String albumArtist = strMeta(meta, MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
        if (albumArtist.isEmpty()) {
            albumArtist = strMeta(meta, MediaMetadata.METADATA_KEY_AUTHOR);
        }
        String subtitle = strMeta(meta, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        String title = strMeta(meta, MediaMetadata.METADATA_KEY_TITLE);
        if (title.isEmpty()) {
            title = strMeta(meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        }

        AntiMacanConfig cfg = PrefsRepo.load(this);
        String matched = ArtistBlockMatcher.findMatchedArtist(
                cfg.getBlockedArtists(), artist, albumArtist, subtitle, title);

        String sig = mc.getPackageName() + "|"
                + ArtistBlockMatcher.normalizeLower(artist) + "|"
                + ArtistBlockMatcher.normalizeLower(title);

        TrackSkipGuard.Decision decision = skipGuard.evaluate(
                cfg.isEnabled(), playing, sig, matched, SystemClock.elapsedRealtime());

        if (decision == TrackSkipGuard.Decision.SKIP_NEXT) {
            String shownTrack = (artist.isEmpty() ? matched : artist)
                    + (title.isEmpty() ? "" : (" — " + title));
            Log.i(TAG, "БЛОК (" + matched + ") в " + mc.getPackageName() + " -> SKIP NEXT: " + shownTrack);
            performSkipToNext(mc, ps);
            String info = "Пропущен: " + shownTrack + " (" + friendlySource(mc.getPackageName()) + ")";
            AntiMacanConfig updated = cfg.recordSkippedTrack(info);
            PrefsRepo.save(this, updated);
        } else if (decision == TrackSkipGuard.Decision.PAUSE_STUCK_REPEAT) {
            Log.i(TAG, "Трек зациклен на Repeat-1 -> PAUSE");
            try {
                mc.getTransportControls().pause();
            } catch (Throwable ignored) {
            }
            String info = "Остановлен зацикленный трек: " + matched;
            PrefsRepo.save(this, cfg.withLastSkippedInfo(info));
        }

        notifyUi(this);
        return playing;
    }

    private void performSkipToNext(MediaController mc, PlaybackState ps) {
        boolean sentViaTransport = false;
        try {
            mc.getTransportControls().skipToNext();
            sentViaTransport = true;
        } catch (Throwable ignored) {
        }
        long actions = ps != null ? ps.getActions() : 0L;
        if (!sentViaTransport || (actions & PlaybackState.ACTION_SKIP_TO_NEXT) == 0L) {
            dispatchHardwareNextKey(mc);
        }
    }

    private void dispatchHardwareNextKey(MediaController mc) {
        long now = SystemClock.uptimeMillis();
        KeyEvent down = new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_NEXT, 0);
        KeyEvent up = new KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_NEXT, 0);
        try {
            mc.dispatchMediaButtonEvent(down);
            mc.dispatchMediaButtonEvent(up);
            return;
        } catch (Throwable ignored) {
        }
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.dispatchMediaKeyEvent(down);
                am.dispatchMediaKeyEvent(up);
            }
        } catch (Throwable ignored) {
        }
    }

    private void updateNowPlayingLabel(MediaController mc, boolean playing) {
        MediaMetadata meta = mc.getMetadata();
        String src = friendlySource(mc.getPackageName());
        lastSourceBadge = MediaSourceFormatter.badgeLabel(mc.getPackageName());
        lastIsPlaying = playing;
        if (meta == null) {
            lastTrackLine = (playing ? "Воспроизведение в " : "На паузе · ") + src;
            lastNowPlaying = lastTrackLine;
            return;
        }
        String artist = strMeta(meta, MediaMetadata.METADATA_KEY_ARTIST);
        String title = strMeta(meta, MediaMetadata.METADATA_KEY_TITLE);
        if (title.isEmpty()) title = strMeta(meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        if (artist.isEmpty() && title.isEmpty()) {
            lastTrackLine = (playing ? "Воспроизведение в " : "На паузе · ") + src;
            lastNowPlaying = lastTrackLine;
        } else {
            lastTrackLine = (artist.isEmpty() ? "Неизв. исполнитель" : artist)
                    + (title.isEmpty() ? "" : (" — " + title));
            lastNowPlaying = (playing ? "▶ " : "⏸ ") + lastTrackLine + "  [" + src + "]";
        }
    }

    private static String friendlySource(String pkg) {
        return MediaSourceFormatter.friendlySource(pkg);
    }

    private static String strMeta(MediaMetadata meta, String key) {
        CharSequence cs = meta.getText(key);
        if (cs != null) return cs.toString().trim();
        String s = meta.getString(key);
        return s != null ? s.trim() : "";
    }
}
