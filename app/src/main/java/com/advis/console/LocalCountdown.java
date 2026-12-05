package com.advis.console;

/** Single-session duration measured in monotonic milliseconds, never wall-clock time. */
record LocalCountdown(long beganMs, long durationMs) {
    static final int MAX_SECONDS = 86_400;

    static LocalCountdown start(int seconds, long nowMs) {
        if(seconds < 1 || seconds > MAX_SECONDS || nowMs < 0) return null;
        return new LocalCountdown(nowMs, seconds * 1000L);
    }

    static LocalCountdown restore(long beganMs, long durationMs, long nowMs) {
        if(beganMs < 0 || nowMs < beganMs || durationMs < 1000L || durationMs > MAX_SECONDS * 1000L)
            return null;
        return new LocalCountdown(beganMs, durationMs);
    }

    long remainingMillis(long nowMs) {
        if(nowMs < beganMs) return 0;
        return Math.max(0,durationMs - (nowMs - beganMs));
    }

    int remainingSeconds(long nowMs) {
        return (int)((remainingMillis(nowMs) + 999) / 1000);
    }

    float fraction(long nowMs) { return (float)remainingMillis(nowMs) / durationMs; }

    long nextTickMillis(long nowMs) {
        long remaining=remainingMillis(nowMs);
        if(remaining == 0) return 0;
        return (remaining - 1) % 1000 + 1;
    }
}
