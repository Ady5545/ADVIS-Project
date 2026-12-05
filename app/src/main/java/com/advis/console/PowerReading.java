package com.advis.console;

record PowerReading(int percent, String state) {
    static PowerReading of(int level, int scale, int androidStatus, boolean present) {
        int percent = present && level >= 0 && scale > 0 && level <= scale
            ? Math.round(100f * level / scale) : -1;
        // Android BatteryManager values are stable; null/unknown is not "not charging".
        String state = switch (androidStatus) {
            case 2 -> "charging";
            case 3 -> "discharging";
            case 4 -> "not-charging";
            case 5 -> "full";
            default -> "";
        };
        return new PowerReading(percent, state);
    }
    String dashboardStatus() {
        if (percent < 0) return "Unavailable";
        return switch (state) {
            case "charging" -> "Charging";
            case "discharging" -> "On battery";
            case "not-charging" -> "Not charging";
            case "full" -> "Full charge";
            default -> "Charge state unknown";
        };
    }
}
