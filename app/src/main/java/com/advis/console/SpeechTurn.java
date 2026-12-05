package com.advis.console;

/** Identifies the one current foreground speech attempt and ignores late engine callbacks. */
final class SpeechTurn {
    private long nextId;
    private String active;

    String begin() { active = "advis-turn-" + (++nextId); return active; }
    String active() { return active; }
    boolean matches(String id) { return active != null && active.equals(id); }
    boolean finish(String id) {
        if (!matches(id)) return false;
        active = null;
        return true;
    }
}
