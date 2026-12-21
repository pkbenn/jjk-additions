package com.jacob.jjk.sorcery;

public enum Technique {
    //            display name        cost  cooldown(ticks) min grade  needs Six Eyes
    DIVERGENT_FIST("Divergent Fist",   15,   40,            0,         false),
    BLUE          ("Blue",             30,   160,           1,         false),
    RED           ("Red",              45,   120,           2,         false),
    HOLLOW_PURPLE ("Hollow Purple",    150,  600,           Grades.SPECIAL, true);

    public final String displayName;
    public final int cost;
    public final int cooldown;
    public final int minGrade;
    public final boolean needsSixEyes;

    Technique(String displayName, int cost, int cooldown, int minGrade, boolean needsSixEyes) {
        this.displayName = displayName;
        this.cost = cost;
        this.cooldown = cooldown;
        this.minGrade = minGrade;
        this.needsSixEyes = needsSixEyes;
    }

    /** Six Eyes halves the cursed energy cost of every technique. */
    public float costFor(boolean sixEyes) {
        return sixEyes ? cost * 0.5f : cost;
    }

    public static Technique byId(int id) {
        Technique[] all = values();
        return id >= 0 && id < all.length ? all[id] : null;
    }
}
