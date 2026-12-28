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
import com.changan.antimacan.core.TrackVersionFilter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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

        default void onLiveTrackUpdated(
                String sourceBadge,
                String trackTitle,
                String rawArtist,
                String rawTitle,
                boolean isPlaying,
                String lastSkipText,
                int skippedCount,
                boolean accessGranted,
                boolean serviceConnected) {
            onRichStateUpdated(sourceBadge, trackTitle, isPlaying, lastSkipText,
                    skippedCount, accessGranted, serviceConnected);
        }
    }

    private static volatile MediaWatchListenerService activeInstance = null;
    private static volatile boolean connectedLive = false;
    private static volatile LiveUiListener uiListener = null;
    private static volatile String lastNowPlaying = "Эфир тихий — включите музыку";
    private static volatile String lastSourceBadge = "ЭФИР";
    private static volatile String lastTrackLine = "Эфир тихий — включите музыку в плеере или по Bluetooth";
    private static volatile String lastRawArtist = "";
    private static volatile String lastRawTitle = "";
    private static volatile boolean lastIsPlaying = false;

    public static boolean isConnectedLive() {
        return activeInstance != null && connectedLive;
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private String localDeviceCode = "";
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
            l.onLiveTrackUpdated(
                    lastSourceBadge,
                    lastTrackLine,
                    lastRawArtist,
                    lastRawTitle,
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
        localDeviceCode = DeviceIdHelper.getDeviceCode(this);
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
            lastRawArtist = "";
            lastRawTitle = "";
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
        long nowWall = System.currentTimeMillis();

        // Автосброс истёкшей временной паузы
        if (cfg.getTempPauseUntilMs() > 0L && !cfg.isTempTimedPauseActive(nowWall)) {
            cfg = cfg.withClearedTempPause();
            PrefsRepo.save(this, cfg);
        }

        boolean gt = cfg.isGtUnlockedForDevice(localDeviceCode);
        List<String> effectiveArtists = cfg.effectiveBlockedArtists(gt);
        String matchedArtist = ArtistBlockMatcher.findMatchedArtist(
                effectiveArtists, artist, albumArtist, subtitle, title);
        String matchedVersion = matchedArtist == null
                ? TrackVersionFilter.findMatchedVersionLabel(
                        cfg.effectiveBlockSpedUp(gt), cfg.effectiveBlockSlowed(gt),
                        cfg.effectiveBlockRemix(gt), cfg.effectiveBlockLive(gt),
                        title, subtitle)
                : null;
        String matched = matchedArtist != null ? matchedArtist : matchedVersion;

        String sig = mc.getPackageName() + "|"
                + ArtistBlockMatcher.normalizeLower(artist) + "|"
                + ArtistBlockMatcher.normalizeLower(title);

        boolean tempTimedPaused = cfg.isTempTimedPauseActive(nowWall);
        boolean allowThisTrack = false;
        String allowOne = cfg.getAllowOneTrackSig();
        if (!allowOne.isEmpty() && cfg.isEnabled()) {
            if (AntiMacanConfig.ALLOW_ONE_WILDCARD.equals(allowOne)) {
                if (matched != null && playing) {
                    cfg = cfg.withAllowOneTrack(sig);
                    PrefsRepo.save(this, cfg);
                }
                allowThisTrack = true;
            } else if (allowOne.equals(sig)) {
                allowThisTrack = true;
            } else if (!sig.isEmpty() && playing) {
                // Трек сменился — автоматически возвращаем защиту в строй.
                cfg = cfg.withClearedTempPause();
                PrefsRepo.save(this, cfg);
            }
        }

        boolean effectiveEnabled = cfg.isEnabled() && !tempTimedPaused && !allowThisTrack;

        TrackSkipGuard.Decision decision = skipGuard.evaluate(
                effectiveEnabled, playing, sig, matched, SystemClock.elapsedRealtime());

        if (decision == TrackSkipGuard.Decision.SKIP_NEXT) {
            String shownTrack = (artist.isEmpty() ? matched : artist)
                    + (title.isEmpty() ? "" : (" — " + title));
            String srcName = friendlySource(mc.getPackageName());
            Log.i(TAG, "БЛОК (" + matched + ") в " + mc.getPackageName() + " -> SKIP NEXT: " + shownTrack);
            performSkipToNext(mc, ps);
            if (cfg.isRelayClickEnabled()) {
                RelayClickSynthesizer.playClick();
            }
            String timeHm = new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(nowWall));
            String info = "Пропущен: " + shownTrack + " (" + srcName + ")";
            String historyLine = timeHm + " · " + shownTrack + " [" + srcName + "]";
            AntiMacanConfig updated = cfg.recordSkippedEvent(info, matched, historyLine);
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
            lastRawArtist = "";
            lastRawTitle = "";
            lastTrackLine = (playing ? "Воспроизведение в " : "На паузе · ") + src;
            lastNowPlaying = lastTrackLine;
            return;
        }
        String artist = strMeta(meta, MediaMetadata.METADATA_KEY_ARTIST);
        String title = strMeta(meta, MediaMetadata.METADATA_KEY_TITLE);
        if (title.isEmpty()) title = strMeta(meta, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        lastRawArtist = artist;
        lastRawTitle = title;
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
