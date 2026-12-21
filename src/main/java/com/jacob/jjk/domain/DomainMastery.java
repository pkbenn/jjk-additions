package com.jacob.jjk.domain;

import com.jacob.jjk.quest.Milestones;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Domain mastery: a domain is perfected by using it. Points come from opening it, from keeping enemies under its
 * sure-hit, and from clashes (more for a win, a little for a loss). Six levels, Unrefined to Perfected. Each level
 * makes the domain more refined in a clash, tougher, cheaper, quicker to recover and longer-lasting. A Perfected
 * domain can also be opened without a barrier (sneak + the domain key): see Domains.expand.
 *
 * Paced for about 16-20 domains to Perfected (each is 10 for opening it plus up to 15 for its sure-hit, and a domain
 * recovers in 5 minutes), so it takes a couple of hours of real use on top of reaching Grade 1.
 */
public final class DomainMastery {
    public static final int[] THRESHOLDS = {0, 40, 100, 180, 280, 400};
    public static final String[] NAMES = {"Unrefined", "Steady", "Refined", "Honed", "Masterful", "Perfected"};
    public static final int PERFECTED = 5;
    /** Points: opening the domain, each second an enemy spends under its sure-hit (capped per domain), clashes. */
    public static final int OPENED = 10, PRESSURE_CAP = 15, CLASH_WIN = 20, CLASH_LOSS = 5;

    /** Per level: refinement +3, barrier +10%, cost -5%, cooldown -6%, duration +10%. At Perfected: +15, +50%, -25%, -30%, +50%. */
    public static final float REFINE_PER = 3, BARRIER_PER = 0.10f, COST_PER = 0.05f, COOLDOWN_PER = 0.06f, DURATION_PER = 0.10f;

    /** The barrier-less domain: far wider, half as long, half again the cost. */
    public static final double OPEN_RADIUS = 26;
    public static final float OPEN_COST = 1.5f, OPEN_DURATION = 0.5f;

    private DomainMastery() {}

    public static int level(int points) {
        int l = 0;
        for (int i = 0; i < THRESHOLDS.length; i++) if (points >= THRESHOLDS[i]) l = i;
        return l;
    }

    public static int level(SorcererData d) {
        return level(d.domainMastery);
    }

    /** Points needed for the next level, or -1 when Perfected. */
    public static int next(int level) {
        return level + 1 < THRESHOLDS.length ? THRESHOLDS[level + 1] : -1;
    }

    public static float refinement(int level) {
        return REFINE_PER * level;
    }

    public static float barrier(int level) {
        return 1 + BARRIER_PER * level;
    }

    public static float cost(DomainType type, int level, boolean open) {
        return type.cost * (1 - COST_PER * level) * (open ? OPEN_COST : 1);
    }

    public static int cooldown(DomainType type, int level) {
        return Math.round(type.cooldown * (1 - COOLDOWN_PER * level));
    }

    public static int duration(DomainType type, int level, boolean open) {
        return Math.round(type.duration * (1 + DURATION_PER * level) * (open ? OPEN_DURATION : 1));
    }

    public static void gain(ServerPlayer p, int points) {
        if (points <= 0) return;
        SorcererData d = Sorcery.data(p);
        int before = level(d);
        d.domainMastery = Math.min(THRESHOLDS[PERFECTED], d.domainMastery + points);
        int after = level(d);
        if (after > before) {
            Sorcery.title(p, Component.literal(after == PERFECTED ? "DOMAIN PERFECTED" : "Domain " + NAMES[after]).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                    Component.literal(after == PERFECTED ? "Sneak as you cast it to open it without a barrier" : "Your domain grows more refined").withStyle(ChatFormatting.WHITE));
            Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.LEVEL_UP.get(), 1f, 0.8f);
        }
        if (after >= 2) Milestones.grant(p, Milestones.DOMAIN_REFINED);
        if (after >= PERFECTED) Milestones.grant(p, Milestones.DOMAIN_PERFECTED);
        Sorcery.sync(p);
    }
}
