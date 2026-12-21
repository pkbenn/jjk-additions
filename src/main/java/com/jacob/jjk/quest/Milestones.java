package com.jacob.jjk.quest;

import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.SorcererData;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Milestones for the quest book. Each is a hidden advancement, jjk:quest/&lt;key&gt; (no display, so no toast and no
 * advancement-tab entry), with a single "done" criterion that only this class grants. FTB Quests reads them with
 * advancement tasks, and they work the same with any other quest mod (or none).
 *
 * Some are states checked every two seconds (grade, fingers, exorcisms); the rest are granted where they happen.
 */
public final class Milestones {
    // ---- granted where they happen
    public static final String PERFECT_DODGE = "perfect_dodge", BLACK_FLASH = "black_flash", SITE_CLEARED = "site_cleared",
            SIMPLE_DOMAIN = "simple_domain", DOMAIN_EXPANSION = "domain_expansion", DOMAIN_CLASH = "domain_clash",
            CURSE_SIGN_BROKEN = "curse_sign_broken", SURVIVED_CURSE_DOMAIN = "survived_curse_domain",
            TAKEOVER_RESISTED = "takeover_resisted", ALTAR_RITUAL = "altar_ritual", SUKUNA_DEFEATED = "sukuna_defeated",
            DOMAIN_REFINED = "domain_refined", DOMAIN_PERFECTED = "domain_perfected", OPEN_DOMAIN = "open_domain", INFINITY = "infinity", INFUSION = "infusion", REBORN = "reborn";

    /** Every key, for the advancement files and the self-test. Order doesn't matter. */
    public static final String[] ALL = {"awakened", "grade_3", "grade_2", "grade_1", "special_grade",
            "exorcise_1", "exorcise_10", "exorcise_50", "exorcise_150", "finger_1", "finger_5", "finger_10", "finger_15", "finger_20", "rct",
            PERFECT_DODGE, BLACK_FLASH, SITE_CLEARED, SIMPLE_DOMAIN, DOMAIN_EXPANSION, DOMAIN_CLASH, CURSE_SIGN_BROKEN,
            SURVIVED_CURSE_DOMAIN, TAKEOVER_RESISTED, ALTAR_RITUAL, SUKUNA_DEFEATED, DOMAIN_REFINED, DOMAIN_PERFECTED, OPEN_DOMAIN, INFINITY, INFUSION, REBORN};

    static final String[] GRADE_KEYS = {null, "grade_3", "grade_2", "grade_1", "special_grade"};
    static final int[] EXORCISE = {1, 10, 50, 150};
    static final int[] FINGERS = {1, 5, 10, 15, 20};

    /** Test hook: every grant asked for while the self-test runs (fake players can't hold advancements). */
    public static final java.util.Set<String> REQUESTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static boolean requested(net.minecraft.world.entity.Entity p, String key) {
        return REQUESTED.contains(p.getUUID() + ":" + key);
    }

    private Milestones() {}

    public static ResourceLocation id(String key) {
        return ResourceLocation.fromNamespaceAndPath("jjk", "quest/" + key);
    }

    /** Grants the milestone. Safe to call again: an advancement that's already done is left alone. */
    public static void grant(Player player, String key) {
        if (!(player instanceof ServerPlayer p)) return;
        if (com.jacob.jjk.SelfTest.ENABLED) REQUESTED.add(p.getUUID() + ":" + key);
        AdvancementHolder h = p.server.getAdvancements().get(id(key));
        if (h == null || p.getAdvancements().getOrStartProgress(h).isDone()) return;
        p.getAdvancements().award(h, "done");
    }

    public static boolean has(ServerPlayer p, String key) {
        AdvancementHolder h = p.server.getAdvancements().get(id(key));
        return h != null && p.getAdvancements().getOrStartProgress(h).isDone();
    }

    /** Grants the milestone to every player within the given distance (boss kills, shared fights). */
    public static void grantNear(net.minecraft.server.level.ServerLevel level, Vec3 at, double radius, String key) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(at, at).inflate(radius), x -> !x.isSpectator()))
            grant(p, key);
    }

    /** The state milestones: called from the player tick. */
    public static void tick(ServerPlayer p, SorcererData d) {
        if (p.tickCount % 40 == 7) check(p, d);
    }

    public static void check(ServerPlayer p, SorcererData d) {
        if (d.rolledInnate || d.restriction != Restriction.NONE) grant(p, "awakened");
        int g = d.grade();
        for (int i = 1; i <= Math.min(g, Grades.SPECIAL); i++) grant(p, GRADE_KEYS[i]);
        int ex = d.totalExorcised();
        for (int n : EXORCISE) if (ex >= n) grant(p, "exorcise_" + n);
        for (int n : FINGERS) if (d.fingers >= n) grant(p, "finger_" + n);
        if (d.rctAwakened) grant(p, "rct");
    }
}
