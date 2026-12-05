package com.advis.console;

/** Only the confirmed, visible draft becomes a command. Assist launch data is never interpreted. */
final class CommandEntry {
    private CommandEntry() {}
    static final int LIMIT=400;
    record Dictation(String draft,String alternative) {}
    static Dictation merge(String draft,String transcript) {
        String prior=clip(draft);
        String next=clip(transcript).trim();
        if(next.isEmpty()) return new Dictation(prior,"");
        if(prior.trim().isEmpty()) return new Dictation(next,"");
        return new Dictation(prior,next);
    }
    static String command(String value) { return clip(value).trim(); }
    private static String clip(String value) {
        if(value==null) return "";
        if(value.length()<=LIMIT) return value;
        int end=LIMIT;
        if(Character.isHighSurrogate(value.charAt(end-1))) end--;
        return value.substring(0,end);
    }
}
