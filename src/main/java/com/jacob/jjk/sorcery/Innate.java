package com.jacob.jjk.sorcery;

import net.minecraft.util.RandomSource;

/** A sorcerer's innate technique, rolled once at first join. What the G / V / B keys do depends on it. */
public enum Innate {
    LIMITLESS("Limitless", 8),
    TEN_SHADOWS("Ten Shadows", 22),
    CURSED_SPEECH("Cursed Speech", 20),
    BOOGIE_WOOGIE("Boogie Woogie", 25),
    BLOOD_MANIPULATION("Blood Manipulation", 25),
    CURSED_SPIRIT_MANIPULATION("Cursed Spirit Manipulation", 10),
    IDLE_TRANSFIGURATION("Idle Transfiguration", 12),
    PROJECTION_SORCERY("Projection Sorcery", 12),
    DISASTER_FLAMES("Disaster Flames", 14),
    ICE_FORMATION("Ice Formation", 14),
    IDLE_DEATH_GAMBLE("Idle Death Gamble", 10),
    /** Always comes with the Cursed Energy Heavenly Restriction (see HeavenlyBody.bindToInnate). Appended last: saves store the ordinal. */
    PUPPET_MANIPULATION("Puppet Manipulation", 10),
    // JJK Additions
    AUSPICIOUS_BEASTS("Auspicious Beasts Summon", 14),
    ENERGY_DISCHARGE("Cursed Energy Discharge", 12);

    public final String displayName;
    /** Relative chance in the first-join roll. Limitless is the rarer one. */
    public final int weight;

    Innate(String displayName, int weight) {
        this.displayName = displayName;
        this.weight = weight;
    }

    /** What the G / V / B keys do with this technique (the R key is always the Divergent Fist). */
    public String keys() {
        return switch (this) {
            case TEN_SHADOWS -> "G pick a shikigami, V summon / dismiss it, B dismiss all";
            case CURSED_SPEECH -> "G pick a command, V speak it, B \"Stop.\" (mind your throat)";
            case BOOGIE_WOOGIE -> "V clap: swap with what you look at, G mark something, B clap: swap the mark";
            case BLOOD_MANIPULATION -> "G Piercing Blood, V Supernova, B Flowing Red Scale (they cost blood)";
            case CURSED_SPIRIT_MANIPULATION -> "G absorb a beaten curse, V tap: release wheel / hold 10s: release them all, B recall all";
            case IDLE_TRANSFIGURATION -> "G Soul Touch, V reshape yourself (heal), B Body Repel";
            case PROJECTION_SORCERY -> "V a planned dash (press again on the beat to chain), G frame-touch, B 24 FPS Rampage";
            case DISASTER_FLAMES -> "G Ember Insects, V Eruption, B Flame Wave (Maximum: Meteor at Special Grade)";
            case ICE_FORMATION -> "G Frost Calm, V Ice Spikes, B Encase";
            case IDLE_DEATH_GAMBLE -> "G Rough Energy, V Shutter Slam, B Ball Rush; X gambles on the jackpot (at any health)";
            case PUPPET_MANIPULATION -> "G deploy a puppet (sneak + G recalls), V Cursed Cannon (Grade 2), B pilot your mech (Special Grade)";
            case AUSPICIOUS_BEASTS -> "G Kaichi hunts your target, V Reiki slides you along, sneak + V Kirin numbs you (Grade 2), B Ryu (Grade 1)";
            case ENERGY_DISCHARGE -> "hold G Granite Blast, V Quick Discharge, hold B Split Blast (Grade 2)";
            default -> "G Blue, V Red, B Hollow Purple";
        };
    }

    /** How the roll's odds read to a player: by weight. */
    public String rarity() {
        return weight <= 10 ? "Rare" : weight <= 14 ? "Uncommon" : "Common";
    }

    public static Innate roll(RandomSource r) {
        int total = 0;
        for (Innate i : values()) total += i.weight;
        int pick = r.nextInt(total);
        for (Innate i : values()) {
            if ((pick -= i.weight) < 0) return i;
        }
        return LIMITLESS;
    }

    public static Innate byId(int id) {
        Innate[] all = values();
        return id >= 0 && id < all.length ? all[id] : LIMITLESS;
    }
}
