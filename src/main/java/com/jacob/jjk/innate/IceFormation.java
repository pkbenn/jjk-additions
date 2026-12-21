package com.jacob.jjk.innate;

import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Ice Formation: cursed energy turned to cold.
 * G: Frost Calm, a wave of freezing air in front of you that slows and frosts everything in it.
 * V: a line of ice spikes bursting up out of the ground toward where you're looking.
 * B: Encase: whatever you're looking at is locked in a block of ice. Grade 1; at Special Grade the ice spreads.
 */
public final class IceFormation {
    public static final int SPIKES = 14, ENCASE_TICKS = 60;

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> frost(p, d);
            case 2 -> {
                if (!Tech.ready(p, d, 2, 20, 70, 0, "Ice Spikes")) return;
                spikes(p);
            }
            case 3 -> {
                LivingEntity t = Aim.entity(p, 22, 1.2, LivingEntity.class, e -> true);
                if (t == null) {
                    Sorcery.bar(p, "Nothing to encase", net.minecraft.ChatFormatting.GRAY);
                    return;
                }
                if (!Tech.ready(p, d, 3, 30, 240, 3, "Encase")) return;
                encase(p, t, ENCASE_TICKS);
                if (d.grade() >= Grades.SPECIAL) for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(3.5),
                        e -> e != t && Aim.valid(p, e))) encase(p, e, ENCASE_TICKS / 2);
                Tech.anim(p, AnimIds.ENCASE);
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    static void chill(LivingEntity e, int amp, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, amp, false, true));
        e.setTicksFrozen(Math.min(e.getTicksRequiredToFreeze() + 200, e.getTicksFrozen() + ticks + 40));
    }

    public static List<LivingEntity> frost(ServerPlayer p, SorcererData d) {
        if (!Tech.ready(p, d, 1, 16, 50, 0, "Frost Calm")) return List.of();
        List<LivingEntity> hit = Aim.cone(p, 11, 35);
        for (LivingEntity e : hit) {
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(new net.minecraft.world.damagesource.DamageSource(p.damageSources().freeze().typeHolder(), p)), 5 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()));
            chill(e, 2, 80);
            e.clearFire();
        }
        Fx.at((ServerLevel) p.level(), FxType.FROST_WAVE, p.getEyePosition().add(0, -0.35, 0), p.getLookAngle(), 11);
        com.jacob.jjk.domain.Domains.impact((ServerLevel) p.level(), Aim.wallAhead(p, 11), 2, 10, p);
        Tech.anim(p, AnimIds.FROST_WAVE);
        Tech.sound(p, ModSounds.FROST_WAVE.get(), 1.4f, 1f);
        return hit;
    }

    /** Spikes break the surface one after another along the line, each throwing up and freezing what's above it. */
    public static void spikes(ServerPlayer p) {
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 dir = p.getLookAngle().multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 pos = p.position();
        Set<Integer> hitIds = new HashSet<>();
        Tech.anim(p, AnimIds.ICE_SPIKES);
        for (int i = 1; i <= SPIKES; i++) {
            Vec3 c = pos.add(dir.scale(i * 1.05));
            BlockPos b = BlockPos.containing(c.x, c.y + 1.5, c.z);
            int k = 0;
            while (k++ < 5 && !sl.getBlockState(b.below()).isSolid()) b = b.below();
            if (sl.getBlockState(b).isSolid()) break;   // a wall stops the line
            Vec3 at = new Vec3(c.x, b.getY(), c.z);
            float h = 1.4f + (float) Math.sin(i * 1.7) * 0.4f + i * 0.06f;
            CurseTasks.later(sl, i, () -> {
                Fx.at(sl, FxType.ICE_SPIKE, at, Vec3.ZERO, h);
                com.jacob.jjk.domain.Domains.impact(sl, at.add(0, 1, 0), 1.5, 6, p);
                if (at.distanceTo(p.position()) < 30) sl.playSound(null, at.x, at.y, at.z, ModSounds.ICE_SPIKE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 0.85f + sl.random.nextFloat() * 0.3f);
                for (LivingEntity e : DisasterFlames.around(p, at, 1.3, h + 0.5)) {
                    if (!hitIds.add(e.getId())) continue;
                    e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), 8 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()));
                    e.setDeltaMovement(e.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, 0.7, 0));
                    e.hurtMarked = true;
                    chill(e, 2, 60);
                }
            });
        }
    }

    public static void encase(ServerPlayer p, LivingEntity t, int ticks) {
        int got = Stun.apply(t, t instanceof Player ? ticks / 2 : ticks, p);
        t.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(new net.minecraft.world.damagesource.DamageSource(p.damageSources().freeze().typeHolder(), p)), 4 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()));
        chill(t, 4, ticks);
        if (got > 0) Fx.on(t, FxType.ENCASE, got);
        Tech.sound(t, ModSounds.ENCASE.get(), 1.4f, 1f);
    }

    private IceFormation() {}
}
