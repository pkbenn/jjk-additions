package com.jacob.jjk.innate;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Boogie Woogie: clap, and two things that hold cursed energy trade places. V swaps you with what you're looking at.
 * G marks something; B then swaps the marked thing with what you're looking at (or with you, if you're looking at
 * nothing). Every clap looks and sounds the same, so a clap with nothing to swap is a feint your opponent can't read.
 */
public final class BoogieWoogie {
    public static final double RANGE = 32;
    public static final float COST = 8;
    public static final int CD = 12, FEINT_CD = 8, MARK_TICKS = 600;
    /** When things were last swapped (a Prison Realm distraction for 2s). */
    static final Map<UUID, Long> SWAPPED = new HashMap<>();

    public static void init() {
        com.jacob.jjk.prison.PrisonRealm.DISTRACTIONS.add(t -> SWAPPED.getOrDefault(t.getUUID(), -100L) > t.level().getGameTime() - 40);
    }

    public static boolean hasMark(SorcererData d) {
        return d.boogieMark != null && d.boogieMark.isAlive() && d.boogieMarkTicks > 0;
    }

    /** What can be swapped: living things (not bosses), dropped items, projectiles in flight. */
    public static boolean swappable(Entity e) {
        if (e instanceof LivingEntity le) return e instanceof com.jacob.jjk.curse.CurseEntity || !le.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
        return e instanceof ItemEntity || e instanceof Projectile;
    }

    static Entity look(ServerPlayer p) {
        return Aim.entity(p, RANGE, 1.0, Entity.class, BoogieWoogie::swappable);
    }

    public static void key(ServerPlayer p, SorcererData d, int id) {
        int slot = id;
        if (d.innateCd[slot] > 0) return;
        switch (id) {
            case 1 -> {   // G: mark
                Entity t = look(p);
                if (t == null) {
                    if (hasMark(d)) Sorcery.bar(p, "Mark cleared", ChatFormatting.GRAY);
                    d.boogieMark = null;
                    d.boogieMarkTicks = 0;
                } else {
                    d.boogieMark = t;
                    d.boogieMarkTicks = MARK_TICKS;
                    Fx.only(p, FxType.BOOGIE_MARK, t.getBoundingBox().getCenter(), Vec3.ZERO, t.getId());
                    Sorcery.bar(p, "Marked: " + t.getName().getString(), ChatFormatting.GOLD);
                }
                d.innateCd[slot] = 6;
            }
            case 2 -> {   // V: me <-> what I'm looking at
                Entity t = look(p);
                if (t == null) feint(p, d, slot);
                else swap(p, d, p, t, slot);
            }
            case 3 -> {   // B: the mark <-> what I'm looking at (or me)
                if (!hasMark(d) || d.boogieMark.level() != p.level() || d.boogieMark.distanceToSqr(p) > 64 * 64) {
                    d.boogieMark = null;
                    feint(p, d, slot);
                    break;
                }
                Entity t = look(p);
                if (t == null || t == d.boogieMark) t = p;
                swap(p, d, d.boogieMark, t, slot);
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    static void clap(ServerPlayer p) {
        Fx.on(p, FxType.CAST_ANIM, AnimIds.CLAP);
        Fx.on(p, FxType.CLAP);
        p.level().playSound(null, p.getX(), p.getY() + 1.2, p.getZ(), ModSounds.CLAP.get(), SoundSource.PLAYERS, 1.6f, 0.95f + p.getRandom().nextFloat() * 0.1f);
    }

    static void feint(ServerPlayer p, SorcererData d, int slot) {
        clap(p);
        d.innateCd[slot] = FEINT_CD;
    }

    /** Trade places. Facing is kept; living things lose their footing (and mobs lose track of who they were fighting). */
    public static boolean swap(ServerPlayer p, SorcererData d, Entity a, Entity b, int slot) {
        if (a == b || a.level() != b.level() || !(a.level() instanceof ServerLevel sl)) return false;
        float cost = COST * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return false;
        }
        d.energy -= cost;
        if (slot >= 0) d.innateCd[slot] = CD;
        clap(p);
        for (Entity e : new Entity[]{a, b}) {
            if (e.isPassenger()) e.stopRiding();
            if (e.isVehicle()) e.ejectPassengers();
        }
        Vec3 pa = a.position(), pb = b.position();
        Vec3 va = a.getDeltaMovement(), vb = b.getDeltaMovement();
        place(a, pb);
        place(b, pa);
        // projectiles keep flying the way they were going; anything alive is set down still
        a.setDeltaMovement(a instanceof LivingEntity ? Vec3.ZERO : va);
        b.setDeltaMovement(b instanceof LivingEntity ? Vec3.ZERO : vb);
        long now = sl.getGameTime();
        SWAPPED.put(a.getUUID(), now);
        SWAPPED.put(b.getUUID(), now);
        for (Entity e : new Entity[]{a, b}) if (e instanceof Mob m) m.setTarget(null);
        Fx.on(a, FxType.SNAP);   // a swap is instant: don't let other players' clients slide them past each other
        Fx.on(b, FxType.SNAP);
        Fx.at(sl, FxType.SWAP, pa.add(0, a.getBbHeight() * 0.5, 0), pb.add(0, b.getBbHeight() * 0.5, 0).subtract(pa.add(0, a.getBbHeight() * 0.5, 0)), 0);
        sl.playSound(null, pa.x, pa.y, pa.z, ModSounds.SWAP.get(), SoundSource.PLAYERS, 1f, 1.1f);
        sl.playSound(null, pb.x, pb.y, pb.z, ModSounds.SWAP.get(), SoundSource.PLAYERS, 1f, 0.9f);
        return true;
    }

    static void place(Entity e, Vec3 at) {
        e.fallDistance = 0;
        if (e instanceof net.neoforged.neoforge.common.util.FakePlayer) e.moveTo(at.x, at.y, at.z);
        else if (e instanceof ServerPlayer sp) sp.connection.teleport(at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
        else e.teleportTo(at.x, at.y, at.z);
        e.hurtMarked = true;
    }

    /** Per player: the mark fades, and its owner keeps seeing where it is. */
    public static void tick(ServerPlayer p, SorcererData d) {
        if (d.boogieMarkTicks > 0 && --d.boogieMarkTicks == 0) d.boogieMark = null;
        if (d.boogieMark != null && !d.boogieMark.isAlive()) {
            d.boogieMark = null;
            d.boogieMarkTicks = 0;
        }
        if (d.boogieMark != null && p.tickCount % 10 == 0 && d.boogieMark.level() == p.level())
            Fx.only(p, FxType.BOOGIE_MARK, d.boogieMark.getBoundingBox().getCenter(), Vec3.ZERO, d.boogieMark.getId());
    }

    /** Forget swaps older than a minute (the map only matters for 2 s after a swap). */
    public static void prune(long now) {
        SWAPPED.values().removeIf(t -> t < now - 1200);
    }

    public static void clear() {
        SWAPPED.clear();
    }

    private BoogieWoogie() {}
}
