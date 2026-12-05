package com.advis.console;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Stores short, quantized PCM peaks only. The original synthesis chunks are never retained. */
final class SpeechEnvelope {
    static final int MAX_BARS = 8;
    private static final int WINDOW_MS = 32;
    private static final int MAX_WINDOWS = 500;

    enum Encoding {
        U8(1), S16(2), FLOAT(4);
        final int bytes;
        Encoding(int bytes) { this.bytes = bytes; }
    }

    record Frame(float[] levels, int sampleRateHz) {}

    private final byte[] peaks = new byte[MAX_WINDOWS];
    private int sampleRate, channels, windowFrames, receivedFrames;
    private Encoding encoding;

    synchronized void configure(int sampleRateHz, Encoding format, int channelCount) {
        // Android supplies the format before PCM. Do not reinterpret an existing buffer.
        if (encoding != null || format == null || sampleRateHz < 8_000 || sampleRateHz > 192_000
            || channelCount < 1 || channelCount > 8) return;
        sampleRate = sampleRateHz;
        channels = channelCount;
        encoding = format;
        windowFrames = sampleRateHz * WINDOW_MS / 1000;
    }

    synchronized void append(byte[] pcm) {
        if (encoding == null || pcm == null) return;
        int stride = channels * encoding.bytes;
        int frames = Math.min(pcm.length / stride, peaks.length * windowFrames - receivedFrames);
        if (frames <= 0) return;
        ByteBuffer samples = ByteBuffer.wrap(pcm).order(ByteOrder.nativeOrder());
        for (int i = 0; i < frames; i++) {
            float peak = 0f;
            for (int channel = 0; channel < channels; channel++) {
                float sample = switch (encoding) {
                    case U8 -> ((samples.get() & 0xff) - 128) / 128f;
                    case S16 -> samples.getShort() / 32768f;
                    case FLOAT -> samples.getFloat();
                };
                if (Float.isFinite(sample)) peak = Math.max(peak, Math.min(1f, Math.abs(sample)));
            }
            int window = receivedFrames++ / windowFrames;
            int strength = Math.round(255 * peak);
            if (strength > (peaks[window] & 0xff)) peaks[window] = (byte) strength;
        }
    }

    synchronized Frame aroundPlayback(long anchorFrame, long elapsedMs) {
        if (receivedFrames == 0 || windowFrames == 0) return null;
        long frame = anchorFrame + Math.max(0, elapsedMs) * sampleRate / 1000;
        if (frame < 0 || frame >= receivedFrames) return null;
        int latest = (int) (frame / windowFrames);
        float[] levels = new float[MAX_BARS];
        for (int i = 0; i < MAX_BARS; i++) {
            int bucket = latest - MAX_BARS + 1 + i;
            if (bucket >= 0) levels[i] = (peaks[bucket] & 0xff) / 255f;
        }
        return new Frame(levels, sampleRate);
    }
}
