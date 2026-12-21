package com.jacob.jjk.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server settings: config/jjk-server.toml in the server folder (NeoForge 21 keeps server configs there).
 * Admins can change these while the server runs; they take effect at once.
 */
public final class ServerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue TERRAIN_BREAKS, TERRAIN_HEALS, PURPLE_HEALS;
    public static final ModConfigSpec.IntValue HEAL_SECONDS, MAX_BLOCKS_PER_BLAST, HEAL_PER_TICK;
    public static final ModConfigSpec.DoubleValue PVP_TECHNIQUE_DAMAGE;
    public static final ModConfigSpec.BooleanValue DOMAIN_CUTSCENES;
    public static final ModConfigSpec.DoubleValue CURSE_HEALTH_MULT, CURSE_DAMAGE_MULT, SPECIAL_MIN_HEALTH, GRADE_XP_MULT, KILL_XP_MULT;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> BOSS_HEALTH;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Blocks broken by techniques (craters, Hollow Purple, Leap Strike...).").push("terrain");
        TERRAIN_BREAKS = b.comment("Techniques break blocks. Off: they still throw visual debris, but the world is never touched.")
                .define("techniquesBreakBlocks", true);
        TERRAIN_HEALS = b.comment("Broken blocks rebuild themselves after a while (recommended for servers).")
                .define("brokenBlocksHeal", true);
        HEAL_SECONDS = b.comment("Seconds before a broken block starts to rebuild.")
                .defineInRange("healDelaySeconds", 60, 5, 3600);
        HEAL_PER_TICK = b.comment("Most blocks rebuilt per tick across a world (keeps big Purple craters from causing a lag spike).")
                .defineInRange("healBlocksPerTick", 120, 10, 5000);
        MAX_BLOCKS_PER_BLAST = b.comment("Most blocks one ordinary blast may break (Hollow Purple is exempt).")
                .defineInRange("maxBlocksPerBlast", 600, 0, 20000);
        PURPLE_HEALS = b.comment("Hollow Purple's erasure heals too. Off (default): Purple's crater is permanent; every other technique's damage still heals.")
                .define("hollowPurpleHeals", false);
        b.pop();
        b.push("combat");
        PVP_TECHNIQUE_DAMAGE = b.comment("Multiplier on technique damage between players (1.0 = as balanced; mobs aren't affected).")
                .defineInRange("pvpTechniqueDamage", 1.0, 0.0, 4.0);
        b.pop();
        b.comment("Cinematics.").push("cinematics");
        DOMAIN_CUTSCENES = b.comment("A short cutscene when a domain opens, for its caster and everyone it catches. Everyone in it is held still and can't be hurt",
                "(or hurt anyone) for those three seconds, so it stays fair. Players can turn the camera work off for themselves in their client config.")
                .define("domainCutscenes", true);
        b.pop();
        b.comment("JJK Additions difficulty. Changes apply to curses as they next load, and to XP at once.").push("difficulty");
        CURSE_HEALTH_MULT = b.comment("Multiplier on every curse's max health, tamed curses included.")
                .defineInRange("curseHealthMultiplier", 2.0, 0.1, 20.0);
        CURSE_DAMAGE_MULT = b.comment("Multiplier on all damage a curse deals: melee, techniques, projectiles and domains. Tamed curses included.")
                .defineInRange("curseDamageMultiplier", 2.0, 0.1, 20.0);
        SPECIAL_MIN_HEALTH = b.comment("Special Grade curses never have less max health than this (after the multiplier).")
                .defineInRange("specialGradeMinHealth", 1500.0, 0.0, 1000000.0);
        BOSS_HEALTH = b.comment("Exact max health for particular curses, overriding the two settings above. Format: curse_id=health.")
                .defineListAllowEmpty("bossHealth", java.util.List.of("sukuna=5000"), () -> "sukuna=5000", o -> o instanceof String str && str.matches("[a-z_]+=[0-9.]+"));
        GRADE_XP_MULT = b.comment("Multiplier on the total XP each sorcerer grade needs.")
                .defineInRange("gradeXpMultiplier", 3.0, 0.1, 100.0);
        KILL_XP_MULT = b.comment("Multiplier on the grade XP every kill (and every absorbed curse) gives.")
                .defineInRange("killXpMultiplier", 1.0, 0.0, 100.0);
        b.pop();
        SPEC = b.build();
    }

    /** Read a value safely even before the config has loaded (self-tests, early ticks). */
    public static boolean get(ModConfigSpec.BooleanValue v, boolean fallback) {
        try { return SPEC.isLoaded() ? v.get() : fallback; } catch (Exception e) { return fallback; }
    }

    public static int get(ModConfigSpec.IntValue v, int fallback) {
        try { return SPEC.isLoaded() ? v.get() : fallback; } catch (Exception e) { return fallback; }
    }

    public static double get(ModConfigSpec.DoubleValue v, double fallback) {
        try { return SPEC.isLoaded() ? v.get() : fallback; } catch (Exception e) { return fallback; }
    }

    public static java.util.List<? extends String> get(ModConfigSpec.ConfigValue<java.util.List<? extends String>> v, java.util.List<? extends String> fallback) {
        try { return SPEC.isLoaded() ? v.get() : fallback; } catch (Exception e) { return fallback; }
    }

    private ServerConfig() {}
}
