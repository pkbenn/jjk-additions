package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.domain.Domains;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The dodge every sorcerer has, whatever their technique (and Heavenly Restriction too, a little better).
 * A short hop in the direction you're holding (backwards if none), with a few frames where attacks miss.
 * Slipping an attack inside those frames is a perfect dodge: the cooldown comes back almost at once.
 * What can't be dodged: a domain's sure-hit on the people it holds, and anything that bypasses invulnerability.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Dodge {
    public static final int COOLDOWN = 24, HR_COOLDOWN = 16, PERFECT_COOLDOWN = 8;
    public static final int IFRAMES = 6, HR_IFRAMES = 7;
    public static final double SPEED = 0.82, HR_SPEED = 1.0, AIR_SPEED = 0.6;

    /** Game time at which each player may dodge again. */
    static final Map<UUID, Long> READY = new HashMap<>();
    /** Game time until which each player's dodge frames last. */
    static final Map<UUID, Long> EVADING = new HashMap<>();
    /** Players who have dodged since they last stood on the ground (one air dodge per jump). */
    static final Set<UUID> AIR_USED = new HashSet<>();
    /** Players who already got their perfect dodge this dodge. */
    static final Set<UUID> PERFECTED = new HashSet<>();

    private Dodge() {}

    /** input = (forward + 1) * 3 + (left + 1), each of forward/left in -1..1; 4 means nothing held. */
    public static boolean dodge(ServerPlayer p, int input) {
        if (com.jacob.jjk.cine.Cinematics.inCutscene(p)) return false;
        if (!p.isAlive() || p.isSpectator() || p.isPassenger() || p.isSleeping() || p.isFallFlying() || p.isInWater()) return false;
        long now = p.level().getGameTime();
        UUID id = p.getUUID();
        if (now < READY.getOrDefault(id, 0L)) return false;
        boolean ground = p.onGround();
        if (ground) AIR_USED.remove(id);
        else if (AIR_USED.contains(id)) return false;
        if (!com.jacob.jjk.armor.CursedArmor.canDash(p)) return false;

        int f = Math.max(-1, Math.min(1, input / 3 - 1)), s = Math.max(-1, Math.min(1, input % 3 - 1));
        if (input < 0 || input > 8 || (f == 0 && s == 0)) { f = -1; s = 0; }
        Vec3 fwd = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 left = new Vec3(fwd.z, 0, -fwd.x);
        Vec3 dir = fwd.scale(f).add(left.scale(s)).normalize();

        boolean hr = Sorcery.data(p).restriction == Restriction.PHYSICAL;
        double speed = !ground ? AIR_SPEED : hr ? HR_SPEED : SPEED;
        int cd = hr ? HR_COOLDOWN : COOLDOWN;
        Vec3 v = dir.scale(speed);
        p.setDeltaMovement(v.x, ground ? 0.22 : Math.max(p.getDeltaMovement().y, 0.12), v.z);
        p.hurtMarked = true;
        p.fallDistance = 0;
        p.causeFoodExhaustion(0.4f);
        if (!ground) AIR_USED.add(id);

        READY.put(id, now + cd);
        EVADING.put(id, now + (hr ? HR_IFRAMES : IFRAMES));
        PERFECTED.remove(id);

        int anim = s > 0 ? AnimIds.DODGE_LEFT : s < 0 ? AnimIds.DODGE_RIGHT : f > 0 ? AnimIds.DODGE_FORWARD : AnimIds.DODGE_BACK;
        Fx.on(p, FxType.CAST_ANIM, anim);
        Fx.onDir(p, FxType.DODGE, dir, cd);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.DODGE.get(), SoundSource.PLAYERS,
                0.9f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        return true;
    }

    /** Inside the dodge frames right now. */
    public static boolean evading(Entity e) {
        return e.level().getGameTime() < EVADING.getOrDefault(e.getUUID(), 0L);
    }

    /** Ticks until this player can dodge again (0 = ready). */
    public static int cooldown(ServerPlayer p) {
        return (int) Math.max(0, READY.getOrDefault(p.getUUID(), 0L) - p.level().getGameTime());
    }

    /** Whether this hit is one a dodge can slip: an attack from someone or something, not a sure-hit. */
    public static boolean dodgeable(LivingEntity victim, DamageSource s) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Entity by = s.getEntity(), direct = s.getDirectEntity();
        if (by == null && direct == null) return false;   // fire, falling, drowning, starving: no one to dodge
        Domains.Active held = Domains.holding(victim);
        return held == null || by == null || !held.owner.equals(by.getUUID());   // the sure-hit always lands
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingIncomingDamageEvent event) {
        LivingEntity v = event.getEntity();
        if (!(v instanceof ServerPlayer p) || !evading(p) || !dodgeable(p, event.getSource())) return;
        event.setCanceled(true);
        if (PERFECTED.add(p.getUUID())) {
            ServerLevel sl = p.serverLevel();
            READY.put(p.getUUID(), Math.min(READY.getOrDefault(p.getUUID(), 0L), sl.getGameTime() + PERFECT_COOLDOWN));
            Fx.on(p, FxType.DODGE_PERFECT, PERFECT_COOLDOWN);
            com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.PERFECT_DODGE);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.DODGE_PERFECT.get(), SoundSource.PLAYERS, 1f, 1f);
        }
    }

    /** Test hook: is a perfect dodge recorded for this player's current dodge. */
    public static boolean perfected(ServerPlayer p) {
        return PERFECTED.contains(p.getUUID());
    }

    public static void forget(UUID id) {
        READY.remove(id);
        EVADING.remove(id);
        AIR_USED.remove(id);
        PERFECTED.remove(id);
    }

    public static void clear() {
        READY.clear();
        EVADING.clear();
        AIR_USED.clear();
        PERFECTED.clear();
    }
}
