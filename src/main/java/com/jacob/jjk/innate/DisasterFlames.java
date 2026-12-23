package com.jacob.jjk.innate;

import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Disaster Flames: the heat of the earth itself.
 * G: Ember Insects, three burning insects that hunt what you're looking at and burst on it.
 * V: Eruption: the ground where you're looking glows, then bursts into a column of magma.
 * B: Flame Wave, a gout of fire in front of you; at Special Grade, Maximum: Meteor instead.
 */
public final class DisasterFlames {
    public static final int ERUPT_DELAY = 14, METEOR_DELAY = 40;
    public static final double ERUPT_RADIUS = 2.8, METEOR_RADIUS = 7;

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> insects(p, d);
            case 2 -> {
                Vec3 at = ground(p, 26);
                if (!Tech.ready(p, d, 2, 22, 70, 0, "Eruption")) return;
                eruption(p, at);
            }
            case 3 -> {
                if (d.grade() >= Grades.SPECIAL) {
                    if (!Tech.ready(p, d, 3, 80, 900, Grades.SPECIAL, "Maximum: Meteor")) return;
                    callMeteor(p);
                } else {
                    if (!Tech.ready(p, d, 3, 22, 100, 0, "Flame Wave")) return;
                    flameWave(p);
                }
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    /** The ground at the end of your line of sight (or straight below where it ends in the air). */
    static Vec3 ground(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        var hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        BlockPos b = BlockPos.containing(at.x, at.y + 0.1, at.z);
        for (int i = 0; i < 12 && !p.level().getBlockState(b.below()).isSolid(); i++) b = b.below();
        return new Vec3(at.x, b.getY(), at.z);
    }

    static void burn(ServerPlayer p, LivingEntity e, float dmg, int fireSec) {
        if (e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()))) e.igniteForSeconds(fireSec);
    }

    static List<LivingEntity> around(ServerPlayer p, Vec3 c, double r, double up) {
        return p.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(c.x - r, c.y - 1, c.z - r, c.x + r, c.y + up, c.z + r),
                e -> Aim.valid(p, e) && e.position().subtract(c).horizontalDistance() <= r);
    }

    static void insects(ServerPlayer p, SorcererData d) {
        LivingEntity t = Aim.entity(p, 28, 2.0, LivingEntity.class, e -> true);
        if (!Tech.ready(p, d, 1, 14, 40, 0, "Ember Insects")) return;
        ServerLevel sl = (ServerLevel) p.level();
        Tech.anim(p, AnimIds.EMBER_FLICK);   // before the insects, so clients know to launch them off the flick
        Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.8)).add(0, -0.3, 0);
        Vec3 aimAt = t != null ? t.getBoundingBox().getCenter() : p.getEyePosition().add(p.getLookAngle().scale(16));
        int travel = (int) Math.max(6, from.distanceTo(aimAt) / 0.9);
        for (int i = 0; i < 3; i++) {
            int due = travel + i * 3;
            Fx.at(sl, FxType.EMBER_INSECT, from, new Vec3(t == null ? -1 : t.getId(), due, i), 0);
            Vec3 fixed = aimAt;
            CurseTasks.later(sl, due, () -> {
                Vec3 c = t != null && t.isAlive() ? t.getBoundingBox().getCenter() : fixed;
                for (LivingEntity e : around(p, c.add(0, -1, 0), 1.6, 3)) burn(p, e, 4, 3);
                Fx.at(sl, FxType.EMBER_POP, c, Vec3.ZERO, 0);
                sl.playSound(null, c.x, c.y, c.z, ModSounds.EMBER_POP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.9f + p.getRandom().nextFloat() * 0.3f);
            });
        }
        Tech.sound(p, ModSounds.EMBER_SWARM.get(), 1.2f, 1f);
    }

    public static void eruption(ServerPlayer p, Vec3 at) {
        ServerLevel sl = (ServerLevel) p.level();
        Fx.at(sl, FxType.ERUPTION_WARN, at, Vec3.ZERO, ERUPT_DELAY);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.ERUPTION_RUMBLE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 1f);
        Tech.anim(p, AnimIds.ERUPTION);
        CurseTasks.later(sl, ERUPT_DELAY, () -> {
            for (LivingEntity e : around(p, at, ERUPT_RADIUS, 5)) {
                burn(p, e, 8, 5);
                e.setDeltaMovement(e.getDeltaMovement().multiply(0.4, 0, 0.4).add(0, 0.95, 0));
                e.hurtMarked = true;
            }
            Fx.at(sl, FxType.MAGMA_ERUPTION, at, Vec3.ZERO, (float) ERUPT_RADIUS);
            com.jacob.jjk.world.Terrain.groundCrater(sl, at, 2.2, 1.4, p, com.jacob.jjk.world.Terrain.STONE);
            com.jacob.jjk.domain.Domains.impact(sl, at, ERUPT_RADIUS, 30, p);
            sl.playSound(null, at.x, at.y, at.z, ModSounds.ERUPTION.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2.2f, 1f);
            for (int t = 10; t <= 40; t += 10)   // lava running down the cone keeps burning whoever stays on it
                CurseTasks.later(sl, t, () -> {
                    for (LivingEntity e : around(p, at, ERUPT_RADIUS + 0.8, 4)) burn(p, e, 1, 3);
                });
        });
    }

    public static List<LivingEntity> flameWave(ServerPlayer p) {
        List<LivingEntity> hit = Aim.cone(p, 9, 40);
        for (LivingEntity e : hit) {
            burn(p, e, 7, 4);
            Vec3 out = e.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            e.setDeltaMovement(e.getDeltaMovement().add(out.scale(0.5)).add(0, 0.15, 0));
            e.hurtMarked = true;
        }
        Fx.at((ServerLevel) p.level(), FxType.FLAME_WAVE, p.getEyePosition().add(0, -0.35, 0), p.getLookAngle(), 9);
        com.jacob.jjk.domain.Domains.impact((ServerLevel) p.level(), Aim.wallAhead(p, 9), 2, 12, p);
        Tech.anim(p, AnimIds.FLAME_WAVE);
        Tech.sound(p, ModSounds.FLAME_WAVE.get(), 1.6f, 1f);
        return hit;
    }

    /** JJK Additions: the long call before it falls. It lands where they're looking when the call ends; a stun breaks it. */
    static void callMeteor(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        int call = Math.max(1, com.jacob.jjk.config.CurseNumbers.ticks("charge.meteorSeconds") - METEOR_DELAY);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, call, 2, false, false));
        Tech.anim(p, AnimIds.METEOR);
        Tech.sound(p, ModSounds.FLAME_WAVE.get(), 1.6f, 0.5f);
        boolean[] broken = {false};
        for (int t = 5; t <= call; t += 5) {
            float k = t / (float) call;
            boolean last = t + 5 > call;
            CurseTasks.later(sl, t, () -> {
                if (broken[0]) return;
                if (p.isRemoved() || p.level() != sl || !Sorcery.canAct(p, Sorcery.data(p))) {
                    broken[0] = true;
                    return;
                }
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, p.getX(), p.getY() + 2.6, p.getZ(), 4 + (int) (k * 20), 0.3 + k, 0.3 + k * 0.5, 0.3 + k, 0.02);
                Sorcery.bar(p, "Maximum: Meteor " + Math.round(k * 100) + "%", net.minecraft.ChatFormatting.GOLD);
                if (last) meteor(p, ground(p, 44));
            });
        }
    }

    public static void meteor(ServerPlayer p, Vec3 at) {
        ServerLevel sl = (ServerLevel) p.level();
        Fx.at(sl, FxType.METEOR, at, Vec3.ZERO, METEOR_DELAY);
        sl.playSound(null, at.x, at.y + 20, at.z, ModSounds.METEOR_FALL.get(), net.minecraft.sounds.SoundSource.PLAYERS, 4f, 1f);
        Tech.anim(p, AnimIds.METEOR);
        Sorcery.bar(p, "Maximum: Meteor", net.minecraft.ChatFormatting.GOLD);
        CurseTasks.later(sl, METEOR_DELAY, () -> {
            for (LivingEntity e : around(p, at, METEOR_RADIUS, 8)) {
                double dist = e.position().subtract(at).horizontalDistance();
                float dmg = (float) (32 * (1 - 0.6 * dist / METEOR_RADIUS));
                burn(p, e, dmg, 8);
                Vec3 out = e.position().subtract(at).multiply(1, 0, 1);
                out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize();
                e.setDeltaMovement(out.scale(1.4).add(0, 0.8, 0));
                e.hurtMarked = true;
            }
            Fx.at(sl, FxType.METEOR_IMPACT, at, Vec3.ZERO, (float) METEOR_RADIUS);
            com.jacob.jjk.world.Terrain.groundCrater(sl, at, 5.5, 3.2, p, com.jacob.jjk.world.Terrain.STONE);
            com.jacob.jjk.domain.Domains.impact(sl, at, METEOR_RADIUS, 85, p);
            sl.playSound(null, at.x, at.y, at.z, ModSounds.METEOR_IMPACT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 5f, 1f);
        });
    }

    private DisasterFlames() {}
}
