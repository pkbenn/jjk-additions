package com.jacob.jjk.domain;

import com.jacob.jjk.sorcery.Innate;

/** The techniques that have a Domain Expansion of their own. Everyone else gets a Simple Domain instead. */
public enum DomainType {
    INFINITE_VOID("Infinite Void", Innate.LIMITLESS, 0x0E1630, 0xBFD8FF),
    CHIMERA_SHADOW_GARDEN("Chimera Shadow Garden", Innate.TEN_SHADOWS, 0x0E0818, 0x7A4BC8),
    COFFIN_OF_THE_IRON_MOUNTAIN("Coffin of the Iron Mountain", Innate.DISASTER_FLAMES, 0x2C0E06, 0xFF6A1A),
    SELF_EMBODIMENT_OF_PERFECTION("Self-Embodiment of Perfection", Innate.IDLE_TRANSFIGURATION, 0x24080E, 0x9FE0D8),
    TIME_CELL_MOON_PALACE("Time Cell Moon Palace", Innate.PROJECTION_SORCERY, 0x0A1028, 0xE8EEFF),
    /** The gamble: castable at any health, a third of the cost, back in 30s, no burnout on a jackpot. */
    IDLE_DEATH_GAMBLE("Idle Death Gamble", Innate.IDLE_DEATH_GAMBLE, 0x140A22, 0x5CFFB0, false, 0.35f, 1200, 200,
            Domains.LANDING + com.jacob.jjk.innate.IdleDeathGamble.SPINS * com.jacob.jjk.innate.IdleDeathGamble.SPIN + 4),
    // ---- the curses' own (no innate: no player learns these). The Cinder and Flesh Disasters use the two above that fit.
    /** The Tide Disaster's: an endless shore, and the sea's shikigami swarming whoever stands on it. */
    HORIZON_OF_THE_CAPTIVATING_SKANDHA("Horizon of the Captivating Skandha", null, 0x0C2A36, 0x6FE8FF),
    /** The Grove Disaster's: a forest floor that binds you with roots and drinks from you. */
    CANOPY_OF_TEN_THOUSAND_ROOTS("Canopy of Ten Thousand Roots", null, 0x16240E, 0xC8F070),
    /** The Finger Bearer's: a pit of bone where the ground itself opens mouths. */
    MAW_OF_THE_CHARNEL_PIT("Maw of the Charnel Pit", null, 0x200A0E, 0xD8C8A8),
    /** Rika's: a white chapel where she holds whoever's inside, and draws them to her. */
    CHAPEL_OF_THE_UNBROKEN_PROMISE("Chapel of the Unbroken Promise", null, 0x2A1E2C, 0xFF8FC8);

    public final String displayName;
    public final Innate innate;
    /** The barrier's colour, and the glow it's lit with. */
    public final int wall, accent;
    /** The rules: only as a last resort (below half health)? Share of max energy it costs, cooldown and burnout (ticks), how long it stands. */
    public final boolean lastResort;
    public final float cost;
    public final int cooldown, burnout, duration;

    DomainType(String displayName, Innate innate, int wall, int accent) {
        this(displayName, innate, wall, accent, true, Domains.COST, Domains.COOLDOWN, Domains.BURNOUT, Domains.DURATION);
    }

    DomainType(String displayName, Innate innate, int wall, int accent, boolean lastResort, float cost, int cooldown, int burnout, int duration) {
        this.displayName = displayName;
        this.innate = innate;
        this.wall = wall;
        this.accent = accent;
        this.lastResort = lastResort;
        this.cost = cost;
        this.cooldown = cooldown;
        this.burnout = burnout;
        this.duration = duration;
    }

    public static DomainType of(Innate innate) {
        if (innate == null) return null;
        for (DomainType t : values()) if (t.innate == innate) return t;
        return null;
    }

    /** JJK Additions: the domain this sorcerer casts: the one picked with Kenjaku's Choice, else their technique's own. */
    public static DomainType of(com.jacob.jjk.sorcery.SorcererData d) {
        DomainType picked = byName(d.domainChoice);
        return picked != null ? picked : of(d.innate);
    }

    public static DomainType byName(String name) {
        for (DomainType t : values()) if (t.name().equals(name)) return t;
        return null;
    }

    public static DomainType byId(int id) {
        DomainType[] all = values();
        return id >= 0 && id < all.length ? all[id] : null;
    }
}
