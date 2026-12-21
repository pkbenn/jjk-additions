package com.jacob.jjk.innate;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Picking what a technique is aimed at: the thing under the crosshair (with some slack), or everything in a cone. */
public final class Aim {
    /** Can a technique affect this at all? Not yourself, not creative/spectator players, nothing dead. */
    public static boolean valid(ServerPlayer caster, Entity e) {
        if (e == caster || !e.isAlive() || e.isSpectator()) return false;
        if (e instanceof Player p && p.isCreative()) return false;
        if (e instanceof com.jacob.jjk.shadows.ShikigamiEntity s && s.owner() == caster && !s.isWild()) return false;
        return true;
    }

    /** Where the look ray first meets a block within range (or where it ends). */
    public static Vec3 wallAhead(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        return eye.add(p.getLookAngle().scale(clearRange(p, range)));
    }

    /** Distance to the first block along the look direction, up to range. */
    static double clearRange(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        var hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? range : hit.getLocation().distanceTo(eye);
    }

    /** The entity nearest the crosshair line (within slack blocks of it), closest first, not through walls. */
    public static <T extends Entity> T entity(ServerPlayer p, double range, double slack, Class<T> cls, Predicate<T> filter) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double reach = clearRange(p, range);
        AABB box = p.getBoundingBox().expandTowards(look.scale(reach)).inflate(slack + 1);
        T best = null;
        double bestScore = Double.MAX_VALUE;
        for (T e : p.level().getEntitiesOfClass(cls, box, e -> valid(p, e) && filter.test(e))) {
            Vec3 c = e.getBoundingBox().getCenter();
            double along = c.subtract(eye).dot(look);
            if (along < 0.5 || along > reach + e.getBbWidth()) continue;
            double off = c.subtract(eye.add(look.scale(along))).length() - e.getBbWidth() * 0.5;
            if (off > slack) continue;
            double score = off * 4 + along * 0.1;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    /** Every living thing in a cone in front of the caster, nearest first. */
    public static List<LivingEntity> cone(ServerPlayer p, double range, double halfAngleDeg) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double cos = Math.cos(Math.toRadians(halfAngleDeg));
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> valid(p, e))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d > range || d < 0.01) continue;
            if (to.normalize().dot(look) < cos && d > 2.0) continue;
            if (!p.hasLineOfSight(e)) continue;
            out.add(e);
        }
        out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        return out;
    }

    private Aim() {}
}
