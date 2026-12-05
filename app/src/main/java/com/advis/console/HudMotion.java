package com.advis.console;

/** Finite HUD motion; no continually animated idle loop. */
final class HudMotion {
    enum Cue {
        WAKE(760), VOICE(310), RESULT(480), CONFIRM(410), IGNITE(490);
        final int durationMs;
        Cue(int durationMs) { this.durationMs = durationMs; }
    }
    record Frame(float phase, boolean animate) {}

    static Frame frame(Cue cue, long elapsedMs, boolean enabled, boolean visible) {
        if (!enabled || !visible || elapsedMs >= cue.durationMs) return new Frame(1f, false);
        float t = (float) Math.max(0, elapsedMs) / cue.durationMs;
        float tail = 1f - t;
        return new Frame(1f - tail * tail * tail, true);
    }
}
