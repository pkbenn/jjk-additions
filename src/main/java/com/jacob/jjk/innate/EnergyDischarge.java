package com.jacob.jjk.innate;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * JJK Additions, Cursed Energy Discharge: raw cursed energy, let out all at once.
 * G held: Granite Blast. Every tick held drains energy; letting go (or running dry) fires one thin shot that flies dead
 * straight, hits the first thing in its way and never breaks a block.
 * V: Quick Discharge, half a tap from the palm. B held: Split Blast, the same charge as several homing beams.
 * One formula for all three (config discharge.*), and it is never multiplied again by the grade bonus against mobs.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class EnergyDischarge {
    /** The technique id the client sends when G or B comes up. */
    public static final int RELEASE = 7;
    static final ResourceLocation SLOW = JJKMod.id("granite_charge");

    static final class Charge {
        final boolean split;
        float spent;
        int ticks;

        Charge(boolean split, float spent) {
            this.split = split;
            this.spent = spent;
        }
    }

    private static final Map<UUID, Charge> CHARGES = new HashMap<>();
    private static final Set<DamageSource> BLASTS = Collections.newSetFromMap(new WeakHashMap<>());

    public static float num(String key) {
        return (float) CurseNumbers.get("discharge." + key);
    }

    public static boolean isBlast(DamageSource s) {
        return BLASTS.contains(s);
    }

    /** The most one hit can ever do. */
    public static float cap() {
        return (float) (com.jacob.jjk.curse.CurseScaling.sukunaHealth() * num("sukunaCap"));
    }

    static int fullTicks() {
        return Math.max(1, Math.round(num("fullSeconds") * 20));
    }

    /** 0 at a tap, 1 at full. */
    static float charge(int ticks) {
        return Math.min(1f, ticks / (float) fullTicks());
    }

    public static float damage(int grade, float spent, float charge) {
        double raw = num("base") * CurseNumbers.gradeScale(grade) * (1 + spent / Math.max(1, num("energyDivisor"))) * (1 + (num("fullMultiplier") - 1) * charge);
        return (float) Math.min(raw, cap());
    }

    static double grow(String key, float charge) {
        return num(key) + (num(key + "Full") - num(key)) * charge;
    }

    public static boolean charging(Player p) {
        return CHARGES.containsKey(p.getUUID());
    }

    public static void key(ServerPlayer p, SorcererData d, int id) {
        if (charging(p)) return;
        if (id == 2) {
            if (!Tech.ready(p, d, 2, num("quickEnergy"), 40, 0, "Quick Discharge")) return;
            Tech.anim(p, AnimIds.BLOOD_FIRE);
            fire(p, damage(d.grade(), num("quickEnergy"), 0) * num("quickShare"));
        } else if (id == 1 || id == 3) {
            boolean split = id == 3;
            if (!Tech.ready(p, d, id, num("tapEnergy"), 0, split ? 2 : 0, split ? "Split Blast" : "Granite Blast")) return;
            CHARGES.put(p.getUUID(), new Charge(split, num("tapEnergy")));
            var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW, num("moveSpeed") - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            Tech.anim(p, AnimIds.BLOOD_COMPRESS);
            Tech.sound(p, ModSounds.BLOOD_COMPRESS.get(), 1.2f, 0.6f);
        }
        Sorcery.sync(p);
    }

    static Charge end(ServerPlayer p) {
        Charge c = CHARGES.remove(p.getUUID());
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SLOW);
        return c;
    }

    public static void tick(ServerPlayer p, SorcererData d) {
        Charge c = CHARGES.get(p.getUUID());
        if (c == null) return;
        if (!Sorcery.canAct(p, d) || d.innate != com.jacob.jjk.sorcery.Innate.ENERGY_DISCHARGE) {   // stunned, dead, sealed...: the energy is gone
            end(p);
            return;
        }
        if (c.ticks < fullTicks()) {
            float drain = num("drainPerSecond") / 20f, cost = drain * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
            if (d.energy < cost) {   // dry: it goes off by itself
                release(p);
                return;
            }
            d.energy -= cost;
            c.spent += drain;
            c.ticks++;
        }
        float k = charge(c.ticks);
        if (p.tickCount % 2 == 0) {
            Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(0.9)).add(0, -0.3, 0);
            p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 2 + (int) (k * 8), 0.15 + k * 0.3, 0.15 + k * 0.3, 0.15 + k * 0.3, 0.02);
        }
        if (p.tickCount % 4 == 0) {
            Sorcery.bar(p, k >= 1 ? "FULL" : "Charging " + Math.round(k * 100) + "%", k >= 1 ? ChatFormatting.GOLD : ChatFormatting.AQUA);
            Sorcery.sync(p);
        }
    }

    /** The key came up. */
    public static void release(ServerPlayer p) {
        Charge c = end(p);
        if (c == null) return;
        SorcererData d = Sorcery.data(p);
        float k = charge(c.ticks), dmg = damage(d.grade(), c.spent, k);
        d.innateCd[c.split ? 3 : 1] = c.split ? 160 : 100;
        Tech.anim(p, AnimIds.BLOOD_FIRE);
        if (c.split) split(p, dmg * num("splitTotal"), k);
        else shoot(p, dmg, k);
        Sorcery.sync(p);
    }

    static void hurt(ServerPlayer p, LivingEntity e, float dmg) {
        hurt(p, e, dmg, num("playerCap"));
    }

    private static void hurt(LivingEntity p, LivingEntity e, float dmg, float playerCap) {
        if (e instanceof Player) dmg = Math.min(dmg, e.getMaxHealth() * playerCap);
        DamageSource s = JjkDamage.tag(JjkDamage.technique(p, p));
        BLASTS.add(s);
        e.hurt(s, dmg);
    }

    /** A Granite Blast in the air. */
    static final class Shot {
        final LivingEntity owner;
        final ServerLevel level;
        final Vec3 dir;
        final float dmg, charge, playerCap;
        Vec3 at;
        double left;

        Shot(LivingEntity owner, Vec3 from, Vec3 dir, float dmg, float charge, float playerCap) {
            this.owner = owner;
            this.level = (ServerLevel) owner.level();
            this.dir = dir;
            this.at = from;
            this.dmg = dmg;
            this.charge = charge;
            this.playerCap = playerCap;
            this.left = grow("range", charge);
        }
    }

    private static final List<Shot> SHOTS = new ArrayList<>();

    static void shoot(ServerPlayer p, float dmg, float k) {
        Shot s = new Shot(p, p.getEyePosition(), p.getLookAngle(), dmg, k, num("playerCap"));
        SHOTS.add(s);
        Tech.sound(p, ModSounds.RED_BLAST.get(), 1.2f + k, 1.3f - 0.5f * k);
        p.push(-s.dir.x * (0.15 + 0.5 * k), 0.05, -s.dir.z * (0.15 + 0.5 * k));
        p.hurtMarked = true;
    }

    /** A curse fires a fully charged Granite Blast, at a share of what a sorcerer of its grade would do. */
    public static void shoot(com.jacob.jjk.curse.CurseEntity c, Vec3 from, Vec3 dir, double share, double playerCap) {
        float full = damage(c.grade(), num("tapEnergy") + num("drainPerSecond") * num("fullSeconds"), 1);
        SHOTS.add(new Shot(c, from, dir.normalize(), (float) (full * share), 1, (float) playerCap));
        c.level().playSound(null, c.getX(), c.getY(), c.getZ(), ModSounds.RED_BLAST.get(), c.getSoundSource(), 2.2f, 0.8f);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        fly();
    }

    /** One tick of flight for every shot. */
    public static void fly() {
        SHOTS.removeIf(EnergyDischarge::step);
    }

    /** True once the shot is spent. */
    private static boolean step(Shot s) {
        if (s.owner.isRemoved() || !s.owner.isAlive() || s.owner.level() != s.level) return true;
        Vec3 from = s.at, to = from.add(s.dir.scale(Math.min(s.left, num("shotSpeed"))));
        var wall = s.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s.owner));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        if (blocked) to = wall.getLocation();
        double width = num("shotWidth"), best = Double.MAX_VALUE;
        LivingEntity hit = null;
        AABB path = new AABB(from, to).inflate(width + 1);
        for (LivingEntity e : s.owner instanceof com.jacob.jjk.curse.CurseEntity c ? c.victims(path)
                : s.level.getEntitiesOfClass(LivingEntity.class, path, e -> Aim.valid((ServerPlayer) s.owner, e))) {
            AABB box = e.getBoundingBox().inflate(width);
            Vec3 touch = box.contains(from) ? from : box.clip(from, to).orElse(null);
            if (touch != null && touch.distanceToSqr(from) < best) {
                best = touch.distanceToSqr(from);
                hit = e;
            }
        }
        if (hit != null) to = from.add(s.dir.scale(Math.sqrt(best)));
        Fx.at(s.level, FxType.GRANITE_BEAM, from, to.subtract(from), (float) width);
        s.left -= num("shotSpeed");
        s.at = to;
        if (hit != null) hurt(s.owner, hit, s.dmg, s.playerCap);
        if (hit == null && !blocked && s.left > 0) return false;
        com.jacob.jjk.domain.Domains.impact(s.level, to, width + 1, 15 + 35 * s.charge, s.owner instanceof ServerPlayer p ? p : null);
        return true;
    }

    /** Quick Discharge: one short beam along the look, through everything, stopped by walls. */
    static void fire(ServerPlayer p, float dmg) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double len = Aim.clearRange(p, num("range")), width = num("width");
        Vec3 end = eye.add(look.scale(len));
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().expandTowards(look.scale(len)).inflate(width + 1),
                e -> Aim.valid(p, e) && e.getBoundingBox().inflate(width).clip(eye, end).isPresent())) hurt(p, e, dmg);
        ServerLevel sl = p.serverLevel();
        Fx.at(sl, FxType.GRANITE_BEAM, eye.add(look.scale(0.7)).add(0, -0.25, 0), look.scale(len), (float) width);
        com.jacob.jjk.domain.Domains.impact(sl, end, width + 1, 15, p);
        Tech.sound(p, ModSounds.RED_BLAST.get(), 1.2f, 1.3f);
        p.push(-look.x * 0.15, 0.05, -look.z * 0.15);
        p.hurtMarked = true;
    }

    /** The charge divides: each beam finds the nearest target in front that has the fewest beams on it already. */
    static List<LivingEntity> split(ServerPlayer p, float total, float k) {
        int n = Math.max(1, Math.round(num("splitBeams")));
        List<LivingEntity> seen = new ArrayList<>(Aim.cone(p, grow("range", k), 40));
        seen.sort(Comparator.comparingDouble(e -> e.distanceToSqr(p)));
        List<LivingEntity> out = new ArrayList<>();
        // a player takes one capped blast, not n of them
        Map<LivingEntity, Float> shares = new java.util.LinkedHashMap<>();
        for (int i = 0; i < n && !seen.isEmpty(); i++) shares.merge(seen.get(i % seen.size()), total / n, Float::sum);
        Vec3 from = p.getEyePosition().add(0, -0.25, 0);
        int i = 0;
        for (var en : shares.entrySet()) {
            LivingEntity e = en.getKey();
            hurt(p, e, en.getValue());
            Fx.at(p.serverLevel(), FxType.GRANITE_BEAM, from, e.getBoundingBox().getCenter().subtract(from), (float) grow("width", k) * 0.5f);
            out.add(e);
            i++;
        }
        if (i == 0) for (int b = 0; b < n; b++) {   // nothing to find: they fan out
            Vec3 dir = Vec3.directionFromRotation(p.getXRot(), p.getYRot() + (b - (n - 1) / 2f) * 12);
            Fx.at(p.serverLevel(), FxType.GRANITE_BEAM, from, dir.scale(grow("range", k) * 0.6), (float) grow("width", k) * 0.5f);
        }
        Tech.sound(p, ModSounds.RED_BLAST.get(), 1.4f, 1.4f);
        return out;
    }

    /** A real hit knocks the charge out of them. */
    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getNewDamage() > num("breakDamage") && charging(p)) {
            end(p);
            Sorcery.bar(p, "Your charge breaks", ChatFormatting.RED);
        }
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        CHARGES.remove(event.getEntity().getUUID());
    }

    private EnergyDischarge() {}
}
