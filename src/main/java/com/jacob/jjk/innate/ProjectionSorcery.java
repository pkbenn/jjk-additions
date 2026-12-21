package com.jacob.jjk.innate;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Projection Sorcery: one second is cut into 24 frames, and you move through a plan you've already made. Anyone you
 * touch is forced into the same rule; they can't follow it, so they freeze in a frame.
 * V: a planned dash. Just after it ends there's a beat: press V on the beat to chain a faster one (up to 3).
 *    Press too early and you've broken your own plan: you freeze instead.
 * G: a frame-touch: the next thing you hit (within 3s) is frozen in a frame.
 * B: 24 FPS Rampage: a few seconds of extreme speed, freezing everything you brush past. Grade 1.
 */
public final class ProjectionSorcery {
    public static final int DASH_TICKS = 6, BEAT_FROM = 3, BEAT_TO = 10, FRAME_TICKS = 30, RAMPAGE_TICKS = 70;
    public static final double DASH_DIST = 9;

    static final class State {
        int dashLeft, chain, sinceDash = 99, markTicks, rampage;
        Vec3 dir = Vec3.ZERO;
        final Set<UUID> touched = new HashSet<>();
    }

    static final Map<UUID, State> STATES = new HashMap<>();

    static State st(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    public static int chain(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null ? 0 : s.chain;
    }

    public static boolean dashing(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.dashLeft > 0;
    }

    public static boolean frameMarked(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.markTicks > 0;
    }

    public static void key(ServerPlayer p, SorcererData d, int id) {
        State s = st(p);
        switch (id) {
            case 2 -> {
                if (s.dashLeft > 0 || !com.jacob.jjk.armor.CursedArmor.canDash(p)) return;
                boolean onBeat = s.chain > 0 && s.sinceDash >= BEAT_FROM && s.sinceDash <= BEAT_TO;
                if (s.chain > 0 && s.sinceDash < BEAT_FROM) {   // broke your own plan
                    s.chain = 0;
                    Stun.apply(p, 20, p);
                    Fx.on(p, FxType.FRAME, 20);
                    Sorcery.bar(p, "Off the beat: you're frozen in your own frame", ChatFormatting.RED);
                    Tech.sound(p, ModSounds.FRAME_FREEZE.get(), 1f, 0.7f);
                    return;
                }
                if (onBeat && s.chain < 3) {
                    float cost = 6 * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
                    if (d.energy < cost) return;
                    d.energy -= cost;
                    s.chain++;
                } else {
                    if (!Tech.ready(p, d, 2, 12, 30, 0, "Projection")) return;
                    s.chain = 1;
                }
                startDash(p, s);
            }
            case 1 -> {
                if (!Tech.ready(p, d, 1, 10, 60, 0, "Frame Touch")) return;
                s.markTicks = 60;
                Tech.anim(p, AnimIds.PROJ_FRAME);
                Fx.on(p, FxType.PROJ_MARK);
                Tech.sound(p, ModSounds.FRAME_FREEZE.get(), 0.6f, 1.6f);
                Sorcery.bar(p, "Your next touch freezes them in a frame", ChatFormatting.AQUA);
            }
            case 3 -> {
                if (!Tech.ready(p, d, 3, 40, 400, 3, "24 FPS Rampage")) return;
                s.rampage = RAMPAGE_TICKS;
                s.touched.clear();
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, RAMPAGE_TICKS, 5, false, false));
                Tech.anim(p, AnimIds.PROJ_DASH);
                Tech.sound(p, ModSounds.PROJ_DASH.get(), 1.5f, 0.8f);
                Sorcery.bar(p, "24 FPS Rampage", ChatFormatting.AQUA);
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    static void startDash(ServerPlayer p, State s) {
        Vec3 look = p.getLookAngle();
        s.dir = new Vec3(look.x, Math.max(-0.2, Math.min(0.35, look.y)), look.z).normalize();
        s.dashLeft = DASH_TICKS;
        s.sinceDash = 0;
        s.touched.clear();
        Tech.anim(p, AnimIds.PROJ_DASH);
        Fx.onDir(p, FxType.PROJ_DASH, s.dir.scale(DASH_DIST * (1 + (s.chain - 1) * 0.25)), DASH_TICKS);
        Tech.sound(p, ModSounds.PROJ_DASH.get(), 1.2f, 0.9f + s.chain * 0.15f);
    }

    /** Freeze it in a frame: a stun drawn as a sheet of film around it. */
    public static void freeze(ServerPlayer p, LivingEntity t, int ticks) {
        if (!Aim.valid(p, t)) return;
        int got = Stun.apply(t, ticks, p);
        t.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(p.damageSources().playerAttack(p)), 3 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()));
        if (got > 0) Fx.on(t, FxType.FRAME, got);
        Tech.sound(t, ModSounds.FRAME_FREEZE.get(), 1.1f, 1f);
    }

    /** A melee hit by a frame-marked user freezes the target. Called from the damage event. */
    public static void onMelee(ServerPlayer p, LivingEntity t) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.markTicks <= 0) return;
        s.markTicks = 0;
        freeze(p, t, FRAME_TICKS + 10);
    }

    public static void tick(ServerPlayer p, SorcererData d) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (s.markTicks > 0) s.markTicks--;
        if (s.dashLeft > 0) {
            double speed = DASH_DIST * (1 + (s.chain - 1) * 0.25) / DASH_TICKS;
            Vec3 v = s.dir.scale(speed);
            p.setDeltaMovement(v);
            p.hurtMarked = true;
            p.fallDistance = 0;
            sweep(p, s, p.getBoundingBox().expandTowards(v).inflate(0.6), 3 + s.chain * 1.5f);
            if (--s.dashLeft == 0) {
                p.setDeltaMovement(s.dir.scale(0.2));
                p.hurtMarked = true;
                s.sinceDash = 0;
                Fx.on(p, FxType.CAST_ANIM, -1);
            }
        } else if (s.chain > 0) {
            s.sinceDash++;
            if (s.sinceDash > BEAT_TO) s.chain = 0;   // missed the beat: the chain lapses, no harm done
        }
        if (s.rampage > 0) {
            if (--s.rampage == 0) Fx.on(p, FxType.CAST_ANIM, -1);
            p.fallDistance = 0;
            if (p.getDeltaMovement().horizontalDistanceSqr() > 0.01) sweep(p, s, p.getBoundingBox().inflate(1.2), 5);
            if (p.level().getGameTime() % 2 == 0) Fx.on(p, FxType.PROJ_TRAIL);
        }
    }

    static void sweep(ServerPlayer p, State s, AABB box, float dmg) {
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, e -> Aim.valid(p, e) && !s.touched.contains(e.getUUID()))) {
            s.touched.add(e.getUUID());
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(p.damageSources().playerAttack(p)), dmg * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()));
            freeze(p, e, FRAME_TICKS);
        }
    }

    public static void clear() {
        STATES.clear();
    }

    private ProjectionSorcery() {}
}
