package com.advis.console;

import android.content.Context;
import android.media.AudioFormat;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

final class ReplySpeech {
    enum State { PREPARING, SPEAKING, STOPPED, COMPLETE, UNAVAILABLE }

    /** Optional real provider-based visuals. Every callback runs on the main thread. */
    interface Visualization {
        /** Eight recent 0..1 output peaks, or an empty array when no PCM is available. */
        default void onEnvelope(float[] levels, int sampleRateHz) {}
        /** A provider-reported UTF-16 range of the exact string sent to speak. */
        default void onRange(int start, int end) {}
        /** The attempt ended; remove both its envelope and any text highlight. */
        default void onClear() {}
    }

    private static final float[] NO_BARS = new float[0];
    private static final int UPDATE_MS = 60;

    private static final class Playback {
        final String id;
        final String text;
        final SpeechEnvelope envelope = new SpeechEnvelope();
        long anchorMs;
        int anchorFrame, lastRangeStart = -1, lastRangeEnd = -1;
        boolean started, displayedEnvelope;

        Playback(String id, String text) {
            this.id = id;
            this.text = text;
        }
    }
    private final Context context;
    private final Consumer<State> output;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SpeechTurn turn = new SpeechTurn();
    private TextToSpeech engine;
    private Voice voice;
    private boolean ready, closed;
    private long engineEpoch;
    private String pending;
    private Runnable timeout;
    // PCM arrives off-main; this immutable identity is published before engine.speak.
    private volatile Playback playback;
    private Visualization visualization;
    private final Runnable envelopeTick = this::publishEnvelope;

    ReplySpeech(Context context, Consumer<State> output) {
        this.context = context.getApplicationContext();
        this.output = output;
    }

    boolean active() { return turn.active() != null; }

    void setVisualization(Visualization observer) {
        if (visualization == observer) return;
        if (visualization != null) visualization.onClear();
        visualization = observer;
        main.removeCallbacks(envelopeTick);
        Playback current = playback;
        if (current != null) current.displayedEnvelope = false;
        if (observer != null && current != null && current.started) publishEnvelope();
    }

    void read(String text) {
        if (closed || text == null || text.trim().isEmpty() || active()) return;
        String id = turn.begin();
        pending = text;
        output.accept(State.PREPARING);
        if (!turn.matches(id)) return;
        watchdog(id, 8_000);
        if (ready) speak(id);
        else if (engine == null) {
            try {
                long epoch = ++engineEpoch;
                engine = new TextToSpeech(context, result -> main.post(() -> {
                    if (epoch == engineEpoch) initialized(result);
                }));
            } catch (RuntimeException missingEngine) {
                finish(id, State.UNAVAILABLE, false);
            }
        }
    }

    private void initialized(int result) {
        if (closed || engine == null) return;
        if (result != TextToSpeech.SUCCESS) {
            finish(turn.active(), State.UNAVAILABLE, false);
            disposeEngine();
            return;
        }
        try {
            Set<Voice> voices = engine.getVoices();
            voice = voices == null ? null : voices.stream()
                .filter(v -> v != null && v.getLocale() != null && !v.isNetworkConnectionRequired())
                .filter(v -> v.getFeatures() == null || !v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))
                .filter(v -> v.getLocale().getLanguage().equals(Locale.ENGLISH.getLanguage()))
                .sorted(Comparator.comparingInt(Voice::getQuality).reversed().thenComparing(Voice::getName))
                .findFirst().orElse(null);
            ready = voice != null && engine.setVoice(voice) == TextToSpeech.SUCCESS;
            if (!ready) {
                finish(turn.active(), State.UNAVAILABLE, false);
                disposeEngine();
                return;
            }
            engine.setSpeechRate(.94f);
            engine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {
                    long observedAt = SystemClock.uptimeMillis();
                    main.post(() -> startSpeaking(id, observedAt));
                }
                @Override public void onBeginSynthesis(String id, int sampleRate, int audioFormat, int channels) {
                    Playback current = playback;
                    if (current == null || !current.id.equals(id)) return;
                    SpeechEnvelope.Encoding encoding = switch (audioFormat) {
                        case AudioFormat.ENCODING_PCM_8BIT -> SpeechEnvelope.Encoding.U8;
                        case AudioFormat.ENCODING_PCM_16BIT -> SpeechEnvelope.Encoding.S16;
                        case AudioFormat.ENCODING_PCM_FLOAT -> SpeechEnvelope.Encoding.FLOAT;
                        default -> null;
                    };
                    current.envelope.configure(sampleRate, encoding, channels);
                }
                @Override public void onAudioAvailable(String id, byte[] audio) {
                    Playback current = playback;
                    if (current != null && current.id.equals(id)) current.envelope.append(audio);
                }
                @Override public void onRangeStart(String id, int start, int end, int frame) {
                    long observedAt = SystemClock.uptimeMillis();
                    main.post(() -> showRange(id, start, end, frame, observedAt));
                }
                @Override public void onDone(String id) { main.post(() -> finish(id, State.COMPLETE, false)); }
                @Override public void onError(String id) { main.post(() -> finish(id, State.UNAVAILABLE, false)); }
                @Override public void onStop(String id, boolean interrupted) { main.post(() -> finish(id, State.STOPPED, false)); }
            });
            if (active()) speak(turn.active());
        } catch (RuntimeException failedEngine) {
            finish(turn.active(), State.UNAVAILABLE, false);
            disposeEngine();
        }
    }

    private void speak(String id) {
        if (!turn.matches(id) || pending == null) return;
        String message = pending;
        pending = null;
        playback = new Playback(id, message);
        watchdog(id, 15_000);
        try {
            if (engine.speak(message, TextToSpeech.QUEUE_FLUSH, new Bundle(), id) != TextToSpeech.SUCCESS) {
                finish(id, State.UNAVAILABLE, false);
            }
        } catch (RuntimeException unavailable) {
            finish(id, State.UNAVAILABLE, true);
        }
    }

    private void startSpeaking(String id, long observedAt) {
        Playback current = playback;
        if (current == null || !turn.matches(id) || !current.id.equals(id) || current.started) return;
        current.started = true;
        current.anchorMs = observedAt;
        output.accept(State.SPEAKING);
        if (playback == current && visualization != null) publishEnvelope();
    }

    private void showRange(String id, int start, int end, int frame, long observedAt) {
        Playback current = playback;
        if (current == null || !turn.matches(id) || !current.id.equals(id)
            || start < 0 || end <= start || end > current.text.length()
            || start < current.lastRangeStart || splitsSurrogate(current.text, start)
            || splitsSurrogate(current.text, end)) return;
        // Some engines can enqueue the range callback before our onStart Runnable.
        // A valid playback-range callback is already evidence playback is starting.
        if (!current.started) startSpeaking(id, observedAt);
        if (playback != current || !current.started) return;
        if ((frame > current.anchorFrame || (frame == 0 && current.lastRangeStart < 0))
            && observedAt >= current.anchorMs) {
            current.anchorMs = observedAt;
            current.anchorFrame = frame;
        }
        if (start == current.lastRangeStart && end == current.lastRangeEnd) return;
        current.lastRangeStart = start;
        current.lastRangeEnd = end;
        if (visualization != null) visualization.onRange(start, end);
    }

    private static boolean splitsSurrogate(String text, int index) {
        return index > 0 && index < text.length()
            && Character.isHighSurrogate(text.charAt(index - 1)) && Character.isLowSurrogate(text.charAt(index));
    }

    private void publishEnvelope() {
        Playback current = playback;
        Visualization observer = visualization;
        if (current == null || !current.started || !turn.matches(current.id) || observer == null) return;
        // Provider PCM can arrive well before playback. Estimate the current PCM
        // position from onStart, then re-anchor if the engine reports a spoken range.
        SpeechEnvelope.Frame frame = current.envelope.aroundPlayback(current.anchorFrame,
            SystemClock.uptimeMillis() - current.anchorMs);
        if (frame != null) {
            current.displayedEnvelope = true;
            observer.onEnvelope(frame.levels(), frame.sampleRateHz());
        } else if (current.displayedEnvelope) {
            current.displayedEnvelope = false;
            observer.onEnvelope(NO_BARS, 0);
        }
        if (playback == current && visualization == observer) main.postDelayed(envelopeTick, UPDATE_MS);
    }

    private void watchdog(String id, long millis) {
        if (timeout != null) main.removeCallbacks(timeout);
        timeout = () -> {
            if (!turn.matches(id)) return;
            finish(id, State.UNAVAILABLE, true);
            if (!ready && !active()) disposeEngine();
        };
        main.postDelayed(timeout, millis);
    }

    void stop() { finish(turn.active(), State.STOPPED, true); }

    private void finish(String id, State result, boolean interrupt) {
        if (!turn.finish(id)) return;
        pending = null;
        playback = null;
        main.removeCallbacks(envelopeTick);
        if (timeout != null) main.removeCallbacks(timeout);
        timeout = null;
        if (interrupt && engine != null && ready) {
            try { engine.stop(); } catch (RuntimeException ignored) { }
        }
        if (visualization != null) visualization.onClear();
        if (!active()) output.accept(result);
    }

    private void disposeEngine() {
        engineEpoch++;
        ready = false;
        voice = null;
        if (engine != null) {
            TextToSpeech previous = engine;
            engine = null;
            try { previous.shutdown(); } catch (RuntimeException ignored) { }
        }
    }

    void close() {
        closed = true;
        stop();
        disposeEngine();
        main.removeCallbacksAndMessages(null);
    }
}
