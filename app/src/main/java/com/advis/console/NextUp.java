package com.advis.console;

/** A single deliberately pinned task; no history, notification, or external source. */
final class NextUp {
    static final int LIMIT = 100;
    private NextUp() {}

    static String title(String input) {
        if (input == null) return "";
        StringBuilder title = new StringBuilder(LIMIT);
        boolean space = false;
        for (int i = 0; i < input.length();) {
            int cp = input.codePointAt(i);
            int width = Character.charCount(cp);
            i += width;
            if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
                space = title.length() > 0;
                continue;
            }
            if (title.length() + width + (space ? 1 : 0) > LIMIT) break;
            if (space) title.append(' ');
            title.appendCodePoint(cp);
            space = false;
        }
        return title.toString();
    }
}
