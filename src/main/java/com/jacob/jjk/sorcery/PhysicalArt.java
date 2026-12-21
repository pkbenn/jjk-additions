package com.jacob.jjk.sorcery;

/** What a body-restricted sorcerer's four technique keys do instead. Same slots, cooldowns share the technique array. */
public enum PhysicalArt {
    FLASH_STEP("Flash Step", 0, 50),
    CRUSHING_BLOW("Crushing Blow", 0, 120),
    LEAP_STRIKE("Leap Strike", 2, 160),
    UNSHACKLED("Unshackled", 4, 1200);

    public final String displayName;
    public final int minGrade;
    public final int cooldown;

    PhysicalArt(String displayName, int minGrade, int cooldown) {
        this.displayName = displayName;
        this.minGrade = minGrade;
        this.cooldown = cooldown;
    }

    public static PhysicalArt byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : null;
    }
}
