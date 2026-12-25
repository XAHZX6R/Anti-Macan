package com.changan.antimacan;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/**
 * Синтезирует короткий (32 мс) тихий механический щелчок реле на лету через AudioTrack.
 * 0 аудиофайлов в ресурсах APK.
 */
public final class RelayClickSynthesizer {
    private static final int SAMPLE_RATE = 22050;
    private static final int DURATION_MS = 32;
    private static final Handler CLEANUP_HANDLER = new Handler(Looper.getMainLooper());
    private static volatile short[] cachedPcm = null;

    private RelayClickSynthesizer() {
    }

    public static void playClick() {
        try {
            short[] pcm = buildPcm();
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();
            int bytesLen = pcm.length * 2;
            final AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(Math.max(bytesLen, AudioTrack.getMinBufferSize(
                            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                track.release();
                return;
            }
            track.write(pcm, 0, pcm.length);
            track.play();
            CLEANUP_HANDLER.postDelayed(() -> {
                try {
                    track.stop();
                } catch (Throwable ignored) {
                }
                try {
                    track.release();
                } catch (Throwable ignored) {
                }
            }, 90L);
        } catch (Throwable ignored) {
        }
    }

    private static short[] buildPcm() {
        short[] existing = cachedPcm;
        if (existing != null) {
            return existing;
        }
        int totalSamples = (SAMPLE_RATE * DURATION_MS) / 1000;
        short[] pcm = new short[totalSamples];
        for (int i = 0; i < totalSamples; i++) {
            double t = i / (double) SAMPLE_RATE;
            double env = Math.exp(-t * 210.0);
            double wave = Math.sin(2.0 * Math.PI * 1150.0 * t) * 0.65
                    + Math.sin(2.0 * Math.PI * 2400.0 * t) * 0.35;
            double val = wave * env * 11500.0;
            pcm[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(val)));
        }
        cachedPcm = pcm;
        return pcm;
    }
}
