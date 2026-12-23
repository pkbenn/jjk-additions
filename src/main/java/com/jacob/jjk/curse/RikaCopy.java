package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rika's versions of the techniques she copies. Each is recognisably the original (same look and sound), reshaped
 * for a giant: one strong cast aimed at whoever she's fighting.
 */
public final class RikaCopy {
    private RikaCopy() {}

    public static void cast(RikaEntity r, ServerLevel sl, Innate t, LivingEntity target) {
        cast(r, sl, t, target, target.position(), r.manifested() ? 1.25f : 1f);
    }

    /** JJK Additions: rival sorcerers cast these too. at: where it's thrown (their target's feet, now or a moment ago). */
    public static void cast(CurseEntity r, ServerLevel sl, Innate t, LivingEntity target, Vec3 at, float k) {
        if (t == null) return;
        switch (t) {
            case LIMITLESS -> red(r, sl, target, at, 18 * k);
            case DISASTER_FLAMES -> eruption(r, sl, target, at, 16 * k);
            case ICE_FORMATION -> iceSpikes(r, sl, target, at, 14 * k);
            case BLOOD_MANIPULATION -> bloodBeam(r, sl, target, at, 16 * k);
            case CURSED_SPEECH -> stop(r, sl);
            case BOOGIE_WOOGIE -> swap(r, sl, target);
            case TEN_SHADOWS -> shadows(r, sl, target, 10 * k);
            case IDLE_TRANSFIGURATION -> soulTouch(r, sl, target, 12 * k);
            case PROJECTION_SORCERY -> frame(r, sl, target, 10 * k);
            case CURSED_SPIRIT_MANIPULATION -> release(r, sl, target);
            case IDLE_DEATH_GAMBLE -> balls(r, sl, target, at, 3 * k);
            case PUPPET_MANIPULATION, ENERGY_DISCHARGE -> cannon(r, sl, target, at, 16 * k);
            case AUSPICIOUS_BEASTS -> red(r, sl, target, at, 14 * k);   // the dragon goes straight through
        }
    }

    /** Puppet Manipulation: no puppets of her own, so she makes herself the cannon. */
    static void cannon(CurseEntity r, ServerLevel sl, LivingEntity t, Vec3 aimAt, float dmg) {
        Vec3 from = mouth(r);
        Vec3 to = aimAt.add(0, t.getBbHeight() * 0.5, 0);
        com.jacob.jjk.puppet.MechEntity.fireBeam(sl, r, null, from, to.subtract(from), from.distanceTo(to) + 2, 1.3, dmg, 2.0, false);
        sl.playSound(null, from.x, from.y, from.z, com.jacob.jjk.registry.ModSounds.CANNON_FIRE.get(), net.minecraft.sounds.SoundSource.HOSTILE, 2.5f, 0.8f);
    }

    static Vec3 mouth(CurseEntity r) {
        return r.position().add(0, r.getBbHeight() * 0.82, 0);
    }

    /** Limitless: her Red, a repelling blast down a line at the target. */
    static void red(CurseEntity r, ServerLevel sl, LivingEntity t, Vec3 aimAt, float dmg) {
        Vec3 from = mouth(r), aim = aimAt.add(0, t.getBbHeight() * 0.5, 0).subtract(from).normalize();
        double len = 22;
        Fx.at(sl, FxType.RED, from, aim, (float) len);
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.RED_BLAST.get(), SoundSource.HOSTILE, 3f, 0.8f);
        for (LivingEntity e : r.victims(new AABB(from, from.add(aim.scale(len))).inflate(2))) {
            Vec3 c = CurseEntity.center(e).subtract(from);
            double along = c.dot(aim);
            if (along < 0 || along > len || c.subtract(aim.scale(along)).length() > 2 + e.getBbWidth() * 0.5) continue;
            e.hurt(r.damageSources().mobAttack(r), dmg);
            e.setDeltaMovement(aim.scale(2.4).add(0, 0.5, 0));
            e.hurtMarked = true;
        }
    }

    /** Disaster Flames: the ground under the target glows, then erupts. */
    static void eruption(CurseEntity r, ServerLevel sl, LivingEntity t, Vec3 aimAt, float dmg) {
        Vec3 at = ground(sl, aimAt);
        Fx.at(sl, FxType.ERUPTION_WARN, at, Vec3.ZERO, 16);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.ERUPTION_RUMBLE.get(), SoundSource.HOSTILE, 2f, 0.8f);
        CurseTasks.later(sl, 16, () -> {
            if (!r.isAlive()) return;
            Fx.at(sl, FxType.MAGMA_ERUPTION, at, Vec3.ZERO, 3.5f);
            sl.playSound(null, at.x, at.y, at.z, ModSounds.ERUPTION.get(), SoundSource.HOSTILE, 3f, 0.8f);
            for (LivingEntity e : r.victims(new AABB(at, at).inflate(3.5, 4, 3.5))) {
                e.hurt(r.damageSources().mobAttack(r), dmg);
                e.igniteForSeconds(5);
                e.setDeltaMovement(e.getDeltaMovement().add(0, 1.0, 0));
                e.hurtMarked = true;
            }
        });
    }

    /** Ice Formation: a line of spikes racing along the ground to the target. */
    static void iceSpikes(CurseEntity r, ServerLevel sl, LivingEntity t, Vec3 aimAt, float dmg) {
        Vec3 dir = aimAt.subtract(r.position()).multiply(1, 0, 1).normalize();
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.ICE_SPIKE.get(), SoundSource.HOSTILE, 2.5f, 0.8f);
        java.util.Set<LivingEntity> hit = new java.util.HashSet<>();
        for (int i = 1; i <= 16; i++) {
            final int step = i;
            CurseTasks.later(sl, i, () -> {
                if (!r.isAlive()) return;
                Vec3 at = ground(sl, r.position().add(dir.scale(1.5 + step * 1.3)));
                Fx.at(sl, FxType.ICE_SPIKE, at, Vec3.ZERO, 2.6f);
                for (LivingEntity e : r.victims(new AABB(at, at).inflate(1.4, 2.5, 1.4))) {
                    if (!hit.add(e)) continue;
                    e.hurt(r.damageSources().mobAttack(r), dmg);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                    e.setTicksFrozen(Math.max(e.getTicksFrozen(), 140));
                    e.setDeltaMovement(e.getDeltaMovement().add(0, 0.6, 0));
                    e.hurtMarked = true;
                }
            });
        }
    }

    /** Blood Manipulation: a piercing beam of compressed blood, and the wound keeps bleeding. */
    static void bloodBeam(CurseEntity r, ServerLevel sl, LivingEntity t, Vec3 aimAt, float dmg) {
        Vec3 from = mouth(r), aim = aimAt.add(0, t.getBbHeight() * 0.5, 0).subtract(from).normalize();
        double len = 30;
        Fx.at(sl, FxType.BLOOD_BEAM, from, aim.scale(len), 0);
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.BLOOD_PIERCE.get(), SoundSource.HOSTILE, 3f, 0.8f);
        for (LivingEntity e : r.victims(new AABB(from, from.add(aim.scale(len))).inflate(1))) {
            Vec3 c = CurseEntity.center(e).subtract(from);
            double along = c.dot(aim);
            if (along < 0 || along > len || c.subtract(aim.scale(along)).length() > 0.9 + e.getBbWidth() * 0.5) continue;
            e.hurt(r.damageSources().mobAttack(r), dmg);
            ModEffects.bleed(e, r);
        }
    }

    /** Cursed Speech: "Stop." - every player around her is stopped where they stand. */
    static void stop(CurseEntity r, ServerLevel sl) {
        Fx.at(sl, FxType.SPEECH, mouth(r), r.getLookAngle(), com.jacob.jjk.innate.CursedSpeech.Command.STOP.ordinal());
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.SPEECH_STOP.get(), SoundSource.HOSTILE, 3f, 0.7f);
        for (LivingEntity e : r.victims(r.getBoundingBox().inflate(16))) {
            if (e.distanceTo(r) > 16) continue;
            if (e instanceof ServerPlayer) Stun.apply(e, 30, r);
            else e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4));
        }
    }

    /** Boogie Woogie: a clap, and she and the target trade places. */
    static void swap(CurseEntity r, ServerLevel sl, LivingEntity t) {
        Vec3 a = r.position(), b = t.position();
        Fx.on(r, FxType.CLAP);
        sl.playSound(null, a.x, a.y, a.z, ModSounds.CLAP.get(), SoundSource.HOSTILE, 3f, 0.8f);
        Fx.at(sl, FxType.SWAP, a.add(0, r.getBbHeight() * 0.5, 0), b.subtract(a).add(0, t.getBbHeight() * 0.5 - r.getBbHeight() * 0.5, 0), 0);
        r.teleportTo(b.x, b.y, b.z);
        if (t instanceof ServerPlayer sp) sp.teleportTo(a.x, a.y, a.z);
        else t.teleportTo(a.x, a.y, a.z);
        Fx.on(r, FxType.SNAP);
        Fx.on(t, FxType.SNAP);
        sl.playSound(null, b.x, b.y, b.z, ModSounds.SWAP.get(), SoundSource.HOSTILE, 2f, 0.8f);
        Stun.apply(t, 14, r);   // disoriented for a moment: long enough for her claw
    }

    /** Ten Shadows: the target's shadow swallows its legs and holds it. */
    static void shadows(CurseEntity r, ServerLevel sl, LivingEntity t, float dmg) {
        Fx.on(t, FxType.SHADOW_GRAB, 40);
        sl.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.SHADOW_SUMMON.get(), SoundSource.HOSTILE, 2f, 0.8f);
        t.hurt(r.damageSources().mobAttack(r), dmg);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6));
        Stun.apply(t, 20, r);
    }

    /** Idle Transfiguration: she reaches out and touches the soul - two stacks of Transfigured. */
    static void soulTouch(CurseEntity r, ServerLevel sl, LivingEntity t, float dmg) {
        Vec3 to = t.position().subtract(r.position());
        if (to.horizontalDistance() > 4) {   // she bounds in to reach them
            Vec3 at = t.position().subtract(to.multiply(1, 0, 1).normalize().scale(2.5));
            r.teleportTo(at.x, at.y, at.z);
        }
        Fx.onDir(t, FxType.SOUL_TOUCH, t.position().subtract(r.position()), 22);
        sl.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.SOUL_TOUCH.get(), SoundSource.HOSTILE, 2.5f, 0.8f);
        t.invulnerableTime = 0;
        t.hurt(r.damageSources().mobAttack(r), dmg);
        ModEffects.transfigure(t, r, 2);
    }

    /** Projection Sorcery: a dash past the target that freezes it in a frame. */
    static void frame(CurseEntity r, ServerLevel sl, LivingEntity t, float dmg) {
        Vec3 dir = t.position().subtract(r.position()).multiply(1, 0, 1).normalize();
        Vec3 end = t.position().add(dir.scale(3));
        Fx.onDir(r, FxType.PROJ_DASH, end.subtract(r.position()), 6);
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.PROJ_DASH.get(), SoundSource.HOSTILE, 2.5f, 0.8f);
        r.teleportTo(end.x, ground(sl, end).y, end.z);
        Fx.on(t, FxType.FRAME, 30);
        sl.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.FRAME_FREEZE.get(), SoundSource.HOSTILE, 2f, 0.9f);
        t.hurt(r.damageSources().mobAttack(r), dmg);
        Stun.apply(t, 30, r);
    }

    /** Cursed Spirit Manipulation: she lets out a few lesser curses of her own. */
    static void release(CurseEntity r, ServerLevel sl, LivingEntity t) {
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.SPIRIT_RELEASE.get(), SoundSource.HOSTILE, 2.5f, 0.8f);
        CurseType[] kinds = {r instanceof RikaEntity ? CurseType.LURKER : CurseType.FLY_HEAD, CurseType.FLY_HEAD, CurseType.FLY_HEAD};
        for (int i = 0; i < kinds.length; i++) {
            double a = i * Math.PI * 2 / kinds.length;
            Vec3 at = ground(sl, r.position().add(Math.cos(a) * 3, 0, Math.sin(a) * 3));
            CurseEntity c = com.jacob.jjk.registry.ModEntities.type(kinds[i]).create(sl);
            if (c == null) continue;
            c.moveTo(at.x, at.y, at.z, r.getYRot(), 0);
            c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.MOB_SUMMONED, null);
            c.setTarget(t);
            sl.addFreshEntity(c);
            Fx.at(sl, FxType.SPIRIT_RELEASE, at, r.getLookAngle(), c.getBbHeight());
            Fx.on(c, FxType.SPIRIT_EMERGE, 14);
        }
    }

    /** Idle Death Gamble: a spray of steel balls. */
    static void balls(CurseEntity r, ServerLevel sl, LivingEntity t, Vec3 aimAt, float each) {
        Vec3 from = mouth(r), aim = aimAt.add(0, t.getBbHeight() * 0.5, 0).subtract(from).normalize();
        Fx.at(sl, FxType.BALL_RUSH, from, aim, 20);
        sl.playSound(null, r.getX(), r.getY(), r.getZ(), ModSounds.BALL_RUSH.get(), SoundSource.HOSTILE, 3f, 0.8f);
        for (LivingEntity e : r.victims(new AABB(from, from.add(aim.scale(20))).inflate(4))) {
            Vec3 c = CurseEntity.center(e).subtract(from);
            double along = c.dot(aim);
            if (along < 0 || along > 20 || c.subtract(aim.scale(along)).length() > 1.5 + along * 0.18) continue;
            for (int i = 0; i < 6; i++) {   // most of the spray lands on someone in the cone
                e.invulnerableTime = 0;
                e.hurt(r.damageSources().mobAttack(r), each);
            }
            e.push(aim.x * 0.8, 0.3, aim.z * 0.8);
            e.hurtMarked = true;
        }
    }

    static Vec3 ground(ServerLevel sl, Vec3 p) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(p.x, p.y + 3, p.z);
        for (int i = 0; i < 10; i++) {
            if (!sl.getBlockState(m).isAir() && sl.getBlockState(m.above()).isAir()) return new Vec3(p.x, m.getY() + 1, p.z);
            m.move(0, -1, 0);
        }
        return p;   // no ground near (a ledge, a cave, mid-air): stay at the height of the fight, not the far-off surface
    }
}
