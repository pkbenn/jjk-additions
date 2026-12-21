package com.jacob.jjk.innate;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Blood Manipulation: the user's own blood is the weapon, so every technique costs health as well as cursed energy.
 * G: Piercing Blood, compressed between the palms and fired as a beam that punches through several targets.
 * V: Supernova, orbs of blood gathered around the body that burst in every direction.
 * B: Flowing Red Scale, blood pushed hard through the body for a while (faster, stronger, tougher), then a crash.
 * Anything the blood cuts keeps bleeding.
 */
public final class BloodManipulation {
    public static final int PIERCE_WINDUP = 12, PIERCE_CD = 60, NOVA_WINDUP = 16, NOVA_CD = 120, SCALE_TICKS = 300, CRASH_TICKS = 100, SCALE_CD = 600;
    public static final double PIERCE_RANGE = 40, NOVA_RADIUS = 7;

    public static void key(ServerPlayer p, SorcererData d, int id) {
        if (d.bloodCharge > 0 || d.supernova > 0) return;   // already shaping blood
        if (d.innateCd[id] > 0) {
            Sorcery.bar(p, String.format("Ready in %.1fs", d.innateCd[id] / 20f), ChatFormatting.GRAY);
            return;
        }
        switch (id) {
            case 1 -> {
                if (!pay(p, d, 15, 2)) return;
                d.bloodCharge = PIERCE_WINDUP;
                d.innateCd[1] = PIERCE_CD;
                Fx.on(p, FxType.CAST_ANIM, AnimIds.BLOOD_COMPRESS);
                Fx.on(p, FxType.BLOOD_CHARGE, PIERCE_WINDUP);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, PIERCE_WINDUP + 4, 2, false, false));
                p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.BLOOD_COMPRESS.get(), SoundSource.PLAYERS, 1.2f, 1f);
            }
            case 2 -> {
                if (!pay(p, d, 20, 3)) return;
                d.supernova = NOVA_WINDUP;
                d.innateCd[2] = NOVA_CD;
                Fx.on(p, FxType.CAST_ANIM, AnimIds.SUPERNOVA);
                Fx.on(p, FxType.SUPERNOVA_ORBS, NOVA_WINDUP);
                p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.BLOOD_COMPRESS.get(), SoundSource.PLAYERS, 1.2f, 0.7f);
            }
            case 3 -> {
                if (d.redScale != 0) return;
                if (!pay(p, d, 20, 3)) return;
                d.redScale = SCALE_TICKS;
                d.innateCd[3] = SCALE_CD;
                for (var e : new net.minecraft.core.Holder[]{MobEffects.MOVEMENT_SPEED, MobEffects.JUMP})
                    p.addEffect(new MobEffectInstance(e, SCALE_TICKS, 1, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, SCALE_TICKS, 0, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, SCALE_TICKS, 0, false, false, true));
                Fx.on(p, FxType.CAST_ANIM, AnimIds.RED_SCALE);
                Fx.on(p, FxType.RED_SCALE, 1);
                p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.RED_SCALE.get(), SoundSource.PLAYERS, 1.4f, 1f);
                Sorcery.bar(p, "Flowing Red Scale", ChatFormatting.RED);
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    /** Spend cursed energy and blood. Refuses if it would leave you with less than a heart. */
    static boolean pay(ServerPlayer p, SorcererData d, float ce, float hp) {
        float cost = ce * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return false;
        }
        if (p.getHealth() <= hp + 2 && !p.isCreative()) {
            Sorcery.bar(p, "Not enough blood left to shape", ChatFormatting.DARK_RED);
            return false;
        }
        d.energy -= cost;
        if (!p.isCreative()) p.setHealth(p.getHealth() - hp);
        Fx.at((ServerLevel) p.level(), FxType.BLEED, p.getBoundingBox().getCenter(), Vec3.ZERO, p.getBbHeight());
        return true;
    }

    public static void tick(ServerPlayer p, SorcererData d) {
        if (d.bloodCharge > 0 && --d.bloodCharge == 0) pierce(p);
        if (d.supernova > 0 && --d.supernova == 0) supernova(p);
        if (d.redScale > 0) {
            if (p.tickCount % 8 == 0) Fx.on(p, FxType.RED_SCALE, 0);
            if (--d.redScale == 0) {   // the blood slows: a crash
                d.redScale = -CRASH_TICKS;
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CRASH_TICKS, 0, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, CRASH_TICKS, 0, false, true));
                Sorcery.bar(p, "Your blood slows", ChatFormatting.DARK_RED);
            }
        } else if (d.redScale < 0) d.redScale++;
    }

    /** The beam: straight along the look, through up to three bodies, stopped by walls. */
    public static List<LivingEntity> pierce(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        var clip = p.level().clip(new ClipContext(eye, eye.add(look.scale(PIERCE_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double len = clip.getType() == HitResult.Type.MISS ? PIERCE_RANGE : clip.getLocation().distanceTo(eye);
        List<LivingEntity> hits = new ArrayList<>();
        AABB box = p.getBoundingBox().expandTowards(look.scale(len)).inflate(1.5);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, e -> Aim.valid(p, e))) {
            // the beam has some thickness: anything whose (slightly padded) box it passes through
            if (e.getBoundingBox().inflate(0.35).clip(eye, eye.add(look.scale(len))).isPresent()) hits.add(e);
        }
        hits.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        if (hits.size() > 3) hits = new ArrayList<>(hits.subList(0, 3));
        for (LivingEntity e : hits) {
            if (e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), 12 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()))) ModEffects.bleed(e, p);
        }
        Vec3 from = eye.add(look.scale(0.6)).add(0, -0.25, 0);
        Fx.at((ServerLevel) p.level(), FxType.BLOOD_BEAM, from, look.scale(len), 0);
        com.jacob.jjk.domain.Domains.impact((ServerLevel) p.level(), eye.add(look.scale(len)), 1.5, 22, p);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.BLOOD_FIRE);
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.BLOOD_PIERCE.get(), SoundSource.PLAYERS, 1.8f, 1f);
        p.push(-look.x * 0.25, 0.05, -look.z * 0.25);
        p.hurtMarked = true;
        return hits;
    }

    /** The burst: everything around takes a hit, bleeds, and is thrown outward. */
    public static List<LivingEntity> supernova(ServerPlayer p) {
        List<LivingEntity> hit = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(NOVA_RADIUS),
                e -> Aim.valid(p, e) && e.distanceTo(p) <= NOVA_RADIUS && p.hasLineOfSight(e));
        for (LivingEntity e : hit) {
            if (e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), 7 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()))) ModEffects.bleed(e, p);
            Vec3 out = e.position().subtract(p.position()).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize();
            e.setDeltaMovement(e.getDeltaMovement().add(out.scale(0.6)).add(0, 0.25, 0));
            e.hurtMarked = true;
        }
        Fx.at((ServerLevel) p.level(), FxType.SUPERNOVA_BURST, p.position().add(0, 1.1, 0), Vec3.ZERO, (float) NOVA_RADIUS);
        com.jacob.jjk.domain.Domains.impact((ServerLevel) p.level(), p.position().add(0, 1.1, 0), NOVA_RADIUS, 25, p);
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.SUPERNOVA.get(), SoundSource.PLAYERS, 2f, 1f);
        return hit;
    }

    private BloodManipulation() {}
}
