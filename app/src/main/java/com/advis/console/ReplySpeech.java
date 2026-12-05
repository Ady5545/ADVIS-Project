package com.advis.console;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import java.util.Comparator;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

final class ReplySpeech {
    enum State { PREPARING, SPEAKING, STOPPED, COMPLETE, UNAVAILABLE }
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

    ReplySpeech(Context context, Consumer<State> output) {
        this.context = context.getApplicationContext();
        this.output = output;
    }

    boolean active() { return turn.active() != null; }

    void read(String text) {
        if (closed || text == null || text.trim().isEmpty() || active()) return;
        String id = turn.begin();
        pending = text;
        output.accept(State.PREPARING);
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
                    main.post(() -> { if (turn.matches(id)) output.accept(State.SPEAKING); });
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
        watchdog(id, 15_000);
        try {
            if (engine.speak(message, TextToSpeech.QUEUE_FLUSH, new Bundle(), id) != TextToSpeech.SUCCESS) {
                finish(id, State.UNAVAILABLE, false);
            }
        } catch (RuntimeException unavailable) {
            finish(id, State.UNAVAILABLE, true);
        }
    }

    private void watchdog(String id, long millis) {
        if (timeout != null) main.removeCallbacks(timeout);
        timeout = () -> {
            finish(id, State.UNAVAILABLE, true);
            if (!ready) disposeEngine();
        };
        main.postDelayed(timeout, millis);
    }

    void stop() { finish(turn.active(), State.STOPPED, true); }

    private void finish(String id, State result, boolean interrupt) {
        if (!turn.finish(id)) return;
        pending = null;
        if (timeout != null) main.removeCallbacks(timeout);
        timeout = null;
        if (interrupt && engine != null && ready) {
            try { engine.stop(); } catch (RuntimeException ignored) { }
        }
        output.accept(result);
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
