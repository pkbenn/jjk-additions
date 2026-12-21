package com.jacob.jjk.sukuna;

import com.jacob.jjk.domain.DomainEffects;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.world.Terrain;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shrine, Sukuna's technique, shared by Sukuna himself and by a vessel he's taken over. Dismantle: a cut that flies
 * out and lands at range. Cleave: up close, a cut that adapts to its target (the tougher, the harder it hits).
 * Fuga: the flame arrow (his own body only).
 */
public final class Shrine {
    private Shrine() {}

    static Vec3 mid(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.55, 0);
    }

    static void sound(Entity at, SoundEvent s, float vol, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), s, SoundSource.HOSTILE, vol, pitch * (0.95f + at.getRandom().nextFloat() * 0.1f));
    }

    /** Dismantle: a slash thrown from by at target. Stopped by walls. Returns whether it landed. */
    public static boolean dismantle(LivingEntity by, LivingEntity target, float dmg) {
        if (!(by.level() instanceof ServerLevel sl)) return false;
        Vec3 from = by.getEyePosition().subtract(0, 0.3, 0), to = mid(target);
        var clip = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by));
        boolean blocked = clip.getType() != HitResult.Type.MISS && clip.getLocation().distanceTo(from) < from.distanceTo(to) - 0.5;
        Vec3 end = blocked ? clip.getLocation() : to;
        Fx.at(sl, FxType.SHRINE_SLASH, from, end.subtract(from), blocked ? 0 : 1);
        sound(by, ModSounds.DISMANTLE.get(), 1.4f, 1.1f);
        if (blocked) {   // the wall takes the cut instead
            Terrain.breakAt(sl, BlockPos.containing(clip.getLocation().add(end.subtract(from).normalize().scale(0.2))), by, Terrain.STONE, false);
            return false;
        }
        target.invulnerableTime = 0;
        return target.hurt(JjkDamage.tag(JjkDamage.technique(by, by)), dmg);
    }

    /** Cleave: up close, damage = base plus a share of the target's own toughness. */
    public static boolean cleave(LivingEntity by, LivingEntity target, float base, float share) {
        if (!(by.level() instanceof ServerLevel sl)) return false;
        float dmg = base + Math.min(30, target.getMaxHealth() * share);
        Fx.onDir(target, FxType.SHRINE_CLEAVE, target.position().subtract(by.position()), 1);
        sound(target, ModSounds.SHRINE_CLEAVE.get(), 1.5f, 1f);
        target.invulnerableTime = 0;
        return target.hurt(JjkDamage.tag(JjkDamage.technique(by, by)), dmg);
    }

    /** Whether a sure-hit can find this one (a Simple Domain or no cursed energy keeps them out of it). */
    public static boolean exposed(LivingEntity e) {
        return !DomainEffects.immune(e);
    }

    /** A blink toward the target, stopping a couple of blocks short and short of walls. Returns where it landed. */
    public static Vec3 flashStep(LivingEntity by, LivingEntity target, double stopShort) {
        Vec3 start = by.position();
        Vec3 flat = target.position().subtract(start).multiply(1, 0, 1);
        double dist = flat.length() - stopShort;
        if (dist <= 0.5) return start;
        Vec3 dir = flat.normalize();
        Vec3 eye = start.add(0, by.getBbHeight() * 0.5, 0);
        var clip = by.level().clip(new ClipContext(eye, eye.add(dir.scale(dist)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, by));
        if (clip.getType() != HitResult.Type.MISS) dist = Math.max(0, clip.getLocation().distanceTo(eye) - 0.8);
        Vec3 end = start.add(dir.scale(dist));
        while (dist > 0 && !by.level().noCollision(by, by.getBoundingBox().move(end.subtract(start)))) {
            dist -= 0.5;
            end = start.add(dir.scale(Math.max(0, dist)));
        }
        while (dist > 0 && !grounded(by, end)) {   // never step out over a ledge
            dist -= 0.5;
            end = start.add(dir.scale(Math.max(0, dist)));
        }
        if (dist <= 0.5) return start;
        if (by.level() instanceof ServerLevel sl) Fx.at(sl, FxType.FLASH_STEP, start, dir, (float) dist);   // the afterimage trail
        by.teleportTo(end.x, end.y, end.z);
        by.fallDistance = 0;
        sound(by, ModSounds.FLASH_STEP.get(), 1.2f, 0.8f);
        return end;
    }

    /** True when there's something solid within 3 blocks under this spot (or the stepper is already airborne). */
    static boolean grounded(LivingEntity by, Vec3 at) {
        if (!by.onGround()) return true;
        net.minecraft.core.BlockPos b = net.minecraft.core.BlockPos.containing(at.x, at.y - 0.01, at.z);
        for (int k = 0; k < 4; k++) if (!by.level().getBlockState(b.below(k)).getCollisionShape(by.level(), b.below(k)).isEmpty()) return true;
        return false;
    }
}
