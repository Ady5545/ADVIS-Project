package com.advis.console;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Command {
    enum Kind { TIME, BATTERY, TIMER, NEXT_UP, HELP, UNKNOWN }
    record Match(Kind kind, int seconds) {}
    private static final Pattern TIMER = Pattern.compile(
        "(?:set |start )?(?:a )?timer(?: for)? ([0-9]{1,5}|one|two|three|four|five|six|seven|eight|nine|ten) (seconds?|minutes?)");
    private static final String WORDS = "zero one two three four five six seven eight nine ten";

    static Match parse(String raw) {
        if (raw == null || raw.length() > 400) return new Match(Kind.UNKNOWN, 0);
        String text = raw.toLowerCase(Locale.ROOT).trim().replaceAll("[?!.,]+$", "")
            .replaceAll("\\s+", " ").replaceFirst("^advis[, ]+ *", "");
        Kind kind = switch (text) {
            case "time", "local time", "what time is it", "what's the time", "current time" -> Kind.TIME;
            case "battery", "battery level", "check battery", "check my battery", "what is my battery level" -> Kind.BATTERY;
            case "next up", "open next up" -> Kind.NEXT_UP;
            case "help", "what can you do", "show commands" -> Kind.HELP;
            default -> Kind.UNKNOWN;
        };
        if (kind != Kind.UNKNOWN) return new Match(kind, 0);
        Matcher m = TIMER.matcher(text);
        if (m.matches()) {
            String value = m.group(1);
            int n = Character.isDigit(value.charAt(0)) ? Integer.parseInt(value)
                : java.util.Arrays.asList(WORDS.split(" ")).indexOf(value);
            int seconds = n * (m.group(2).startsWith("minute") ? 60 : 1);
            if (seconds > 0 && seconds <= 86400) return new Match(Kind.TIMER, seconds);
        }
        return new Match(Kind.UNKNOWN, 0);
    }

    static String battery(int level, int scale, String status) {
        if (level < 0 || scale <= 0 || level > scale) return "This device didn’t report a battery reading.";
        int percent = Math.round(100f * level / scale);
        String detail = switch (status) {
            case "charging" -> " It’s charging.";
            case "full" -> " It reports a full charge.";
            case "discharging" -> " It’s running on battery.";
            case "not-charging" -> " It isn’t charging.";
            default -> " Charging status is unavailable.";
        };
        return "Battery at " + percent + "%." + detail;
    }
}
