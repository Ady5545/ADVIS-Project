package com.advis.console;

enum DeckProfile {
    STARK("Stark Blue", 0xff040c14, 0xff101d2a, 0xff2b5972, 0xff8becff),
    STEALTH("Stealth", 0xff07090d, 0xff131719, 0xff43525a, 0xffc1d4df),
    WORKSHOP("Workshop Amber", 0xff120d08, 0xff24190d, 0xff725136, 0xffffcf87);
    final String label;
    final int base, glass, edge, ink;
    DeckProfile(String label, int base, int glass, int edge, int ink) {
        this.label = label;
        this.base = base;
        this.glass = glass;
        this.edge = edge;
        this.ink = ink;
    }
    static DeckProfile read(String name) {
        try { return valueOf(name); }
        catch (IllegalArgumentException | NullPointerException unknown) { return STARK; }
    }
}
