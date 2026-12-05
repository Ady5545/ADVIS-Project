package com.advis.console;

/** Minimal reveal motion for a reply behind an overlapping dock. */
final class ReplyViewport {
    private ReplyViewport() {}

    static int scrollDelta(int replyTop, int replyBottom, int exposedTop, int exposedBottom) {
        if (replyBottom <= replyTop || exposedBottom <= exposedTop) return 0;
        if (replyBottom - replyTop > exposedBottom - exposedTop || replyTop < exposedTop) {
            return replyTop - exposedTop;
        }
        return Math.max(0, replyBottom - exposedBottom);
    }
}
