package com.changan.antimacan.core;

/**
 * Детерминированный автомат пропуска треков:
 * - мгновенно (0 мс) переключает каждый НОВЫЙ заблокированный трек подряд (весь альбом/плейлист),
 *   пока не начнётся разрешённый исполнитель;
 * - защищает от двойного проскока на одном и том же треке, пока Bluetooth AVRCP обновляет теги (~1.2 с);
 * - если плеер зациклен на одном треке (Repeat-1) и не меняет трек после 12 попыток Next подряд — ставит паузу.
 */
public final class TrackSkipGuard {
    public enum Decision {
        NONE,
        SKIP_NEXT,
        PAUSE_STUCK_REPEAT
    }

    public static final long SAME_TRACK_RETRY_MS = 1200L;
    public static final int MAX_SAME_TRACK_RETRIES = 12;

    private String lastSkippedSignature = "";
    private long lastSkipTimestampMs = 0L;
    private int sameTrackRetryCount = 0;

    public Decision evaluate(
            boolean filterEnabled,
            boolean isActivelyPlaying,
            String trackSignature,
            String matchedBlockedArtist,
            long nowMs
    ) {
        if (!filterEnabled || !isActivelyPlaying) {
            return Decision.NONE;
        }
        if (matchedBlockedArtist == null || matchedBlockedArtist.isEmpty()) {
            // Заиграл нормальный исполнитель — сбрасываем память последнего скипа
            reset();
            return Decision.NONE;
        }

        String sig = trackSignature != null ? trackSignature : "";
        if (!sig.equals(lastSkippedSignature)) {
            // Новый трек заблокированного исполнителя -> переключаем МГНОВЕННО
            lastSkippedSignature = sig;
            lastSkipTimestampMs = nowMs;
            sameTrackRetryCount = 1;
            return Decision.SKIP_NEXT;
        }

        // Тот же самый трек всё ещё играет: ждём окно обновления тегов Bluetooth/стриминга
        if (nowMs - lastSkipTimestampMs < SAME_TRACK_RETRY_MS) {
            return Decision.NONE;
        }

        lastSkipTimestampMs = nowMs;
        sameTrackRetryCount++;
        if (sameTrackRetryCount > MAX_SAME_TRACK_RETRIES) {
            return Decision.PAUSE_STUCK_REPEAT;
        }
        return Decision.SKIP_NEXT;
    }

    public void reset() {
        lastSkippedSignature = "";
        lastSkipTimestampMs = 0L;
        sameTrackRetryCount = 0;
    }
}
