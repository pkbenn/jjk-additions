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
    public static final ModConfigSpec.DoubleValue JOIN_PROTECTION_CAP, JOIN_LOADED_GRACE, JOIN_MOVE_BLOCKS, COMBAT_TAG_SECONDS, RELOG_NO_PROTECT_MINUTES, SURE_HIT_DELAY, DOMAIN_EXTRA;
    public static final ModConfigSpec.DoubleValue BOSS_COMBAT_ARENA, BOSS_COMBAT_NATURAL, BOSS_REGEN_PERCENT, BOSS_LEASH, BOSS_RETARGET_SECONDS, BOSS_KNOCKBACK_RESISTANCE, BOSS_SUMMON_OWNER_RANGE;
    public static final ModConfigSpec.IntValue BOSS_RESPAWN_FRAGMENTS, TOP_BOSS_RESPAWN_FRAGMENTS;
    public static final ModConfigSpec.DoubleValue LURE_XP_MULT, CALLED_FINGER;
    public static final ModConfigSpec.IntValue ALTAR_CHITIN, ALTAR_SINEW, ALTAR_BONE, ALTAR_CORES;
    public static final ModConfigSpec.DoubleValue KENJAKU_REVEAL_RANGE, KENJAKU_RELEASE_SECONDS, KENJAKU_COPY_HEALTH, KENJAKU_TAKEOVER_MINUTES, KENJAKU_TAKEOVER_CHANCE, KENJAKU_HUNT_CHANCE, KENJAKU_HUNT_LEAVE_MINUTES,
            KENJAKU_GRAVITY_RANGE, KENJAKU_GRAVITY_SECONDS, KENJAKU_GRAVITY_COOLDOWN, KENJAKU_GRAVITY_DAMAGE,
            KENJAKU_UZUMAKI_HEALTH, KENJAKU_UZUMAKI_BASE, KENJAKU_UZUMAKI_PER_COPY, KENJAKU_UZUMAKI_COOLDOWN;
    public static final ModConfigSpec.IntValue KENJAKU_HUNT_MIN_GRADE;
    public static final ModConfigSpec.IntValue KENJAKU_MAX_COPIES;
    public static final ModConfigSpec.DoubleValue CURSED_ITEM_RATE, FINGER_OTHER_CHEST_RATE, FINGER_KILL_RATE,
            FINGER_HEALTH, FINGER_DAMAGE, FINGER_ENERGY, FINGER_XP;
    public static final ModConfigSpec.IntValue BOSS_MIN_GRADE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Double>> Q_VANILLA, Q_JJK, Q_BOSS, Q_CRAFT, Q_MIN, Q_MAX;
    public static final java.util.List<ModConfigSpec.ConfigValue<java.util.List<? extends Double>>> Q_CURSE = new java.util.ArrayList<>();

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
                .defineListAllowEmpty("bossHealth", java.util.List.of("sukuna=5000", "kenjaku=4200"), () -> "sukuna=5000", o -> o instanceof String str && str.matches("[a-z_]+=[0-9.]+"));
        GRADE_XP_MULT = b.comment("Multiplier on the total XP each sorcerer grade needs.")
                .defineInRange("gradeXpMultiplier", 3.0, 0.1, 100.0);
        KILL_XP_MULT = b.comment("Multiplier on the grade XP every kill (and every absorbed curse) gives.")
                .defineInRange("killXpMultiplier", 1.0, 0.0, 100.0);
        b.pop();
        b.comment("JJK Additions loot. Grade lists always run Grade 4, Grade 3, Grade 2, Grade 1, Special Grade.").push("loot");
        CURSED_ITEM_RATE = b.comment("Chance a cursed tool that would drop (any chest, or a curse kill) actually does. Fingers aren't cursed tools here.")
                .defineInRange("cursedItemRate", 0.5, 0.0, 1.0);
        FINGER_OTHER_CHEST_RATE = b.comment("Chance a Sukuna Finger in a chest that isn't one of this mod's own structure chests actually stays.")
                .defineInRange("fingerOtherChestRate", 0.1, 0.0, 1.0);
        FINGER_KILL_RATE = b.comment("Multiplier on every finger chance from a kill: curses, Special Grade bosses and ordinary mobs (Wither, Dragon, Warden...).",
                "The Finger Bearer's own finger is not affected (see calledBossFingerChance).")
                .defineInRange("fingerKillRate", 0.1, 0.0, 1.0);
        FINGER_HEALTH = b.comment("Max health each eaten Sukuna Finger gives (2 = one heart). Original JJK: 1.")
                .defineInRange("fingerHealth", 2.0, 0.0, 100.0);
        FINGER_DAMAGE = b.comment("Melee damage each eaten finger gives. Original JJK: 0.5.")
                .defineInRange("fingerDamage", 1.0, 0.0, 100.0);
        FINGER_ENERGY = b.comment("Max cursed energy each eaten finger gives. Original JJK: 20.")
                .defineInRange("fingerEnergy", 40.0, 0.0, 10000.0);
        FINGER_XP = b.comment("Grade XP for eating a finger. Original JJK: 20.")
                .defineInRange("fingerXp", 40.0, 0.0, 100000.0);
        Q_VANILLA = weights(b, "vanillaChestGradeWeights", "Grade weights for cursed weapons found in any chest that isn't this mod's own.", 40, 30, 18, 9, 3);
        Q_JJK = weights(b, "jjkChestGradeWeights", "Grade weights for cursed weapons in this mod's structure chests.", 20, 30, 28, 16, 6);
        String[] names = {"grade4", "grade3", "grade2", "grade1", "special"};
        double[][] drops = {{60, 30, 10, 0, 0}, {30, 45, 20, 5, 0}, {10, 30, 40, 17, 3}, {5, 15, 35, 35, 10}, {0, 5, 25, 40, 30}};
        for (int i = 0; i < 5; i++)
            Q_CURSE.add(weights(b, "curseDropGradeWeights_" + names[i], "Grade weights for a cursed weapon dropped by a " + names[i] + " curse.", drops[i]));
        Q_BOSS = weights(b, "bossGradeWeights", "Grade weights for a relic from a Special Grade boss.", 0, 0, 40, 40, 20);
        Q_CRAFT = weights(b, "craftedGradeWeights", "Grade weights for a cursed weapon that turns up in a player's inventory with no grade (crafted, or given by a command).", 25, 25, 25, 25, 0);
        BOSS_MIN_GRADE = b.comment("Lowest grade a boss relic can roll: 0 = Grade 4 ... 4 = Special Grade.")
                .defineInRange("bossMinGrade", 2, 0, 4);
        Q_MIN = weights(b, "gradeDamageMin", "Lowest attack damage multiplier (on the weapon's listed damage) at each grade.", 0.60, 0.75, 0.90, 1.05, 1.50);
        Q_MAX = weights(b, "gradeDamageMax", "Highest attack damage multiplier at each grade. The item's quality roll picks a point between min and max.", 0.75, 0.90, 1.05, 1.20, 1.80);
        b.pop();
        b.comment("JJK Additions join protection and the domain sure-hit delay.").push("protection");
        JOIN_PROTECTION_CAP = b.comment("Longest a player is protected after logging in, in seconds, even if their client never reports it has loaded.")
                .defineInRange("joinProtectionCapSeconds", 15.0, 0.0, 120.0);
        JOIN_LOADED_GRACE = b.comment("Protection lasts this many seconds after the client reports it has finished loading.")
                .defineInRange("loadedGraceSeconds", 1.0, 0.0, 30.0);
        JOIN_MOVE_BLOCKS = b.comment("Moving more than this many blocks sideways ends protection.")
                .defineInRange("joinMoveBlocks", 1.0, 0.0, 16.0);
        COMBAT_TAG_SECONDS = b.comment("Trading damage with a Special Grade tags a player for this many seconds.")
                .defineInRange("combatTagSeconds", 30.0, 0.0, 600.0);
        RELOG_NO_PROTECT_MINUTES = b.comment("Logging out while tagged: no join protection on a rejoin within this many minutes.")
                .defineInRange("relogNoProtectMinutes", 5.0, 0.0, 120.0);
        SURE_HIT_DELAY = b.comment("Seconds after a domain closes before its sure-hit starts (canon: 0). Applies to every domain: curse, boss and player.")
                .defineInRange("sureHitDelaySeconds", 5.0, 0.0, 30.0);
        DOMAIN_EXTRA = b.comment("Seconds added to every domain's length (JJK's base is 20 s, so 25 s by default; mastery still adds on top).")
                .defineInRange("domainExtraSeconds", 5.0, 0.0, 60.0);
        b.pop();
        b.comment("JJK Additions Special Grade arenas, leashes and regen.").push("bosses");
        BOSS_COMBAT_ARENA = b.comment("An arena boss starts healing this many seconds after its last hit traded with a player (or a player's nearby summon) and the last player inside its arena.")
                .defineInRange("arenaCombatSeconds", 30.0, 1.0, 600.0);
        BOSS_COMBAT_NATURAL = b.comment("The same for a Special Grade that spawned on its own (no arena).")
                .defineInRange("naturalCombatSeconds", 30.0, 1.0, 600.0);
        BOSS_REGEN_PERCENT = b.comment("Out of combat, a Special Grade heals this percent of its max health every second.")
                .defineInRange("regenPercentPerSecond", 1.0, 0.0, 100.0);
        BOSS_LEASH = b.comment("A naturally spawned Special Grade stays within this many blocks of where it appeared.")
                .defineInRange("naturalLeashBlocks", 56.0, 8.0, 512.0);
        BOSS_RETARGET_SECONDS = b.comment("Seconds a boss puts up with a target it can't reach before it switches or pulls them in.")
                .defineInRange("retargetSeconds", 6.0, 1.0, 120.0);
        BOSS_KNOCKBACK_RESISTANCE = b.comment("Knockback resistance added to every Special Grade (1 = none at all).")
                .defineInRange("knockbackResistance", 0.8, 0.0, 1.0);
        BOSS_SUMMON_OWNER_RANGE = b.comment("A summon's hits only count as its owner fighting the boss while the owner is within this many blocks.")
                .defineInRange("summonOwnerRange", 48.0, 1.0, 512.0);
        b.pop();
        b.comment("JJK Additions respawns: Cursed Remnants call bosses back, Curse Lures bring a site's ordinary curses back.").push("respawn");
        BOSS_RESPAWN_FRAGMENTS = b.comment("Seal Fragments the first call-back of a site boss costs. It doubles every time that boss is called back in a world.")
                .defineInRange("bossRespawnFragments", 1, 0, 1024);
        TOP_BOSS_RESPAWN_FRAGMENTS = b.comment("The same for Sukuna (and Kenjaku): the highest cost.")
                .defineInRange("topBossRespawnFragments", 4, 0, 1024);
        LURE_XP_MULT = b.comment("XP multiplier for curses brought back by a Curse Lure.")
                .defineInRange("luredCurseXpMultiplier", 0.5, 0.0, 1.0);
        CALLED_FINGER = b.comment("Chance a boss players called up drops a Sukuna Finger: a Finger Bearer called back with a Cursed Remnant, or Sukuna called back or summoned at his altar.",
                "A Finger Bearer woken from its own seal always drops one, and Sukuna torn out of a vessel drops 1-2.")
                .defineInRange("calledBossFingerChance", 0.1, 0.0, 1.0);
        ALTAR_CHITIN = b.comment("Sukuna's altar: what each summoning takes, besides one Cursed Remnant of another Special Grade. Curse Chitin (Grade 4 curses):")
                .defineInRange("altarChitin", 16, 1, 64);
        ALTAR_SINEW = b.comment("Cursed Sinew (Grade 3 curses):").defineInRange("altarSinew", 12, 1, 64);
        ALTAR_BONE = b.comment("Curse Bone (Grade 2 and 1 curses):").defineInRange("altarBone", 8, 1, 64);
        ALTAR_CORES = b.comment("Calamity Cores (Special Grades):").defineInRange("altarCores", 2, 1, 64);
        b.pop();
        b.comment("JJK Additions: Kenjaku, the secondary final boss.").push("kenjaku");
        KENJAKU_REVEAL_RANGE = b.comment("A player this close (in blocks) to the disguised Kenjaku makes him reveal himself. Hitting him does too.")
                .defineInRange("revealRange", 6.0, 1.0, 64.0);
        KENJAKU_MAX_COPIES = b.comment("Most stored disasters he can have out at once.")
                .defineInRange("maxStoredAlive", 2, 0, 8);
        KENJAKU_RELEASE_SECONDS = b.comment("Seconds from one release to the next (counted from the release, so killing them fast doesn't speed him up).")
                .defineInRange("releaseSeconds", 20.0, 1.0, 600.0);
        KENJAKU_COPY_HEALTH = b.comment("A stored disaster's health as a share of the real boss's.")
                .defineInRange("storedHealthShare", 0.5, 0.05, 1.0);
        KENJAKU_TAKEOVER_MINUTES = b.comment("Minutes between takeover rolls for players standing in a cleared boss site.")
                .defineInRange("takeoverMinutes", 10.0, 1.0, 1440.0);
        KENJAKU_TAKEOVER_CHANCE = b.comment("Chance per roll, per player in a cleared boss site, that Kenjaku appears there in disguise (never while another Kenjaku is alive).")
                .defineInRange("takeoverChance", 0.02, 0.0, 1.0);
        KENJAKU_HUNT_CHANCE = b.comment("Chance each nightfall, rolled for every player at or above huntMinGrade, that Kenjaku comes for them (never while another Kenjaku is alive).")
                .defineInRange("huntChance", 0.005, 0.0, 1.0);
        KENJAKU_HUNT_MIN_GRADE = b.comment("Lowest grade he hunts: 0 = Grade 4, 1 = Grade 3, 2 = Grade 2, 3 = Grade 1, 4 = Special Grade.")
                .defineInRange("huntMinGrade", 2, 0, 4);
        KENJAKU_HUNT_LEAVE_MINUTES = b.comment("After sunrise, a hunting Kenjaku leaves once he has gone this many real minutes without a fight.")
                .defineInRange("huntLeaveMinutes", 5.0, 0.0, 120.0);
        KENJAKU_GRAVITY_RANGE = b.comment("Gravity: pins every player within this many blocks to the ground (and drops anyone flying).")
                .defineInRange("gravityRange", 10.0, 0.0, 64.0);
        KENJAKU_GRAVITY_SECONDS = b.comment("How long Gravity holds them down.")
                .defineInRange("gravitySeconds", 2.0, 0.0, 30.0);
        KENJAKU_GRAVITY_COOLDOWN = b.comment("Seconds between Gravity casts.")
                .defineInRange("gravityCooldownSeconds", 30.0, 1.0, 600.0);
        KENJAKU_GRAVITY_DAMAGE = b.comment("Damage from the slam, before the curse damage multiplier.")
                .defineInRange("gravityDamage", 3.0, 0.0, 100.0);
        KENJAKU_UZUMAKI_HEALTH = b.comment("Maximum: Uzumaki: he only uses it below this share of his health, and only with stored copies out to swallow.")
                .defineInRange("uzumakiBelowHealth", 0.3, 0.0, 1.0);
        KENJAKU_UZUMAKI_BASE = b.comment("The beam's damage before any copies, before the curse damage multiplier.")
                .defineInRange("uzumakiBaseDamage", 5.0, 0.0, 500.0);
        KENJAKU_UZUMAKI_PER_COPY = b.comment("Extra beam damage for every copy he swallows, before the curse damage multiplier.")
                .defineInRange("uzumakiDamagePerCopy", 8.0, 0.0, 500.0);
        KENJAKU_UZUMAKI_COOLDOWN = b.comment("Seconds between Uzumaki beams.")
                .defineInRange("uzumakiCooldownSeconds", 30.0, 1.0, 600.0);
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

    private static ModConfigSpec.ConfigValue<java.util.List<? extends Double>> weights(ModConfigSpec.Builder b, String key, String comment, double... values) {
        java.util.List<Double> def = new java.util.ArrayList<>();
        for (double v : values) def.add(v);
        return b.comment(comment).defineList(key, def, () -> 0.0, o -> o instanceof Number n && n.doubleValue() >= 0);
    }

    /** One of the five-number grade lists; its default when unloaded or the wrong length. */
    public static double[] grades(ModConfigSpec.ConfigValue<java.util.List<? extends Double>> v) {
        try {
            if (SPEC.isLoaded() && v.get().size() == 5) return v.get().stream().mapToDouble(Number::doubleValue).toArray();
        } catch (Exception ignored) {}
        return v.getDefault().stream().mapToDouble(Number::doubleValue).toArray();
    }

    private ServerConfig() {}
}
