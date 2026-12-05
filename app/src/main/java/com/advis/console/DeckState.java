package com.advis.console;

import java.util.Locale;

/** Semantic state survives voice transitions and motion settings. */
final class DeckState {
    enum Reactor { IDLE, VOICE, SPEAKING, CONFIRM }
    enum TimerRequest { PREPARE, KEEP_PREVIEW, KEEP_RUNNING }
    static TimerRequest timerRequest(boolean running, int pendingSeconds) {
        if (running) return TimerRequest.KEEP_RUNNING;
        return pendingSeconds > 0 ? TimerRequest.KEEP_PREVIEW : TimerRequest.PREPARE;
    }
    static Reactor reactor(boolean voice, boolean speaking, int pendingSeconds) {
        if (pendingSeconds > 0) return Reactor.CONFIRM;
        if (speaking) return Reactor.SPEAKING;
        return voice ? Reactor.VOICE : Reactor.IDLE;
    }
    static String duration(int seconds) {
        if (seconds <= 0) return "00:00";
        if (seconds >= 3600) return String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60);
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }
}
