package com.jacob.jjk.sorcery;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.shadows.ShikigamiEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Sorcerers grow by fighting as sorcerers. A kill only gives XP if at least half of the damage the player did to it was
 * jujutsu damage: techniques, domains, Bleeding and Transfigured, a Divergent Fist or Black Flash, a cursed tool, a
 * Heavenly Restriction body, their shikigami or released curses. A plain sword, a bow, lava or a fall doesn't count.
 *
 * The mod tags every damage source it creates (each is a fresh object, so tagging one never tags vanilla damage);
 * damage dealt directly by one of the mod's own entities (shikigami, curses, projectiles) counts too.
 */
public final class JjkDamage {
    private static final Set<DamageSource> TAGGED = Collections.newSetFromMap(new WeakHashMap<>());
    /** Jujutsu melee (a cursed tool's swing, a Heavenly-Restricted body's blow): counts for XP, but isn't a technique. */
    private static final Set<DamageSource> MELEE = Collections.newSetFromMap(new WeakHashMap<>());
    /** Damage each player has done to each living thing: [jujutsu, total]. */
    private static final Map<LivingEntity, Map<UUID, float[]>> TALLY = new WeakHashMap<>();

    /** Mark a damage source the mod made as jujutsu damage. */
    /** The mod's own damage types: techniques show "was exorcised by X's cursed technique" in chat, Purple its own line. */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> TECHNIQUE =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, com.jacob.jjk.JJKMod.id("technique"));
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> HOLLOW_PURPLE =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE, com.jacob.jjk.JJKMod.id("hollow_purple"));

    /** A cursed technique's damage: direct is what struck (the caster, a projectile, a shikigami), attacker who gets the credit. */
    public static DamageSource technique(Entity direct, Entity attacker) {
        return of(direct, attacker, TECHNIQUE);
    }

    public static DamageSource purple(Entity direct, Entity attacker) {
        return of(direct, attacker, HOLLOW_PURPLE);
    }

    private static DamageSource of(Entity direct, Entity attacker, net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> key) {
        var reg = direct.level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE);
        return new DamageSource(reg.getHolderOrThrow(key), direct, attacker);
    }

    public static DamageSource tag(DamageSource s) {
        if (s != null) TAGGED.add(s);
        return s;
    }

    /** Hollow Purple's own hits, which a few beings (WITHSTANDS_PURPLE) live through. */
    private static final Set<DamageSource> PURPLE = Collections.newSetFromMap(new WeakHashMap<>());
    public static final net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> WITHSTANDS_PURPLE =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, com.jacob.jjk.JJKMod.id("withstands_purple"));
    /** The most of its maximum health one Hollow Purple can take from them. */
    public static final float PURPLE_CAP = 0.5f;

    public static DamageSource tagPurple(DamageSource s) {
        PURPLE.add(s);
        return tag(s);
    }

    /** Mahoraga (and later Sukuna) can't be killed by Hollow Purple: half their health at most, and never the last of it. */
    public static float purpleCap(LivingEntity target, DamageSource s, float damage) {
        if (!PURPLE.contains(s) || !target.getType().is(WITHSTANDS_PURPLE)) return damage;
        return Math.max(0f, Math.min(damage, Math.min(target.getMaxHealth() * PURPLE_CAP, target.getHealth() - 1f)));
    }

    /** Cursed weapons' and cursed objects' own abilities: jujutsu, but not a cursed technique. */
    private static final Set<DamageSource> WEAPON = Collections.newSetFromMap(new WeakHashMap<>());

    public static DamageSource tagWeapon(DamageSource s) {
        if (s != null) WEAPON.add(s);
        return tag(s);
    }

    public static boolean isWeapon(DamageSource s) {
        return WEAPON.contains(s);
    }

    public static DamageSource tagMelee(DamageSource s) {
        MELEE.add(s);
        return tag(s);
    }

    /** A technique, shikigami, domain or cursed-tool ability (not a plain swing): the kind that grows with grade. */
    public static boolean isTechnique(DamageSource s) {
        return isJjk(s) && !MELEE.contains(s);
    }

    public static boolean isJjk(DamageSource s) {
        if (TAGGED.contains(s)) return true;
        Entity direct = s.getDirectEntity();
        return direct != null && "jjk".equals(BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getNamespace());
    }

    /** Who gets the credit: a player, or the summoner of a shikigami / master of a released curse. */
    public static ServerPlayer credit(Entity attacker) {
        if (attacker instanceof ShikigamiEntity s && !s.isWild() && s.owner() != null) attacker = s.owner();
        if (attacker instanceof CurseEntity c && c.isServant()) attacker = c.master();
        if (attacker instanceof com.jacob.jjk.puppet.PuppetEntity pu && pu.owner() != null) attacker = pu.owner();
        if (attacker instanceof com.jacob.jjk.puppet.MechEntity m && m.pilot() != null) attacker = m.pilot();
        return attacker instanceof ServerPlayer p ? p : null;
    }

    /** Called with the damage actually dealt (after armour). */
    public static void record(LivingEntity victim, DamageSource s, float amount) {
        if (amount <= 0) return;
        ServerPlayer p = credit(s.getEntity());
        if (p == null) return;
        if (p != s.getEntity() && !present(p, victim)) return;   // a summon working while its master is away earns them nothing
        float[] t = TALLY.computeIfAbsent(victim, k -> new HashMap<>()).computeIfAbsent(p.getUUID(), k -> new float[2]);
        if (isJjk(s)) t[0] += amount;
        t[1] += amount;
    }

    /** Total damage each player has dealt to this (any kind), by player id. */
    public static Map<UUID, Float> dealt(LivingEntity victim) {
        Map<UUID, Float> out = new HashMap<>();
        Map<UUID, float[]> m = TALLY.get(victim);
        if (m != null) for (var e : m.entrySet()) out.put(e.getKey(), e.getValue()[1]);
        return out;
    }

    /** When each player last moved or looked around (server ticks), and where they were looking then. */
    private static final Map<UUID, double[]> SEEN = new HashMap<>();

    /** Call once a second per player. */
    public static void seen(ServerPlayer p) {
        double[] now = {p.getX(), p.getZ(), p.getYRot(), p.getXRot(), p.server.getTickCount()};
        double[] was = SEEN.get(p.getUUID());
        if (was == null || was[0] != now[0] || was[1] != now[1] || was[2] != now[2] || was[3] != now[3]) SEEN.put(p.getUUID(), now);
    }

    /** Is the master near their summon's victim and at the controls (moved or looked around lately)? */
    static boolean present(ServerPlayer p, LivingEntity victim) {
        double[] was = SEEN.get(p.getUUID());
        if (was != null && p.server.getTickCount() - was[4] > com.jacob.jjk.config.CurseNumbers.get("xp.summonIdleSeconds") * 20) return false;
        double r = com.jacob.jjk.config.CurseNumbers.get("xp.summonRange");
        return p.level() == victim.level() && p.distanceToSqr(victim) <= r * r;
    }

    /** XP for a kill, scaled by how much of its health players' jujutsu really took: full from xp.fullShare of it up. */
    public static int scaled(LivingEntity victim, int xp) {
        Map<UUID, float[]> m = TALLY.get(victim);
        float jujutsu = 0;
        if (m != null) for (float[] t : m.values()) jujutsu += t[0];
        double full = victim.getMaxHealth() * com.jacob.jjk.config.CurseNumbers.get("xp.fullShare");
        return full <= 0 || jujutsu >= full ? xp : (int) Math.round(xp * jujutsu / full);
    }

    /** Did this player kill it mostly with jujutsu? */
    public static boolean earned(LivingEntity victim, ServerPlayer p) {
        Map<UUID, float[]> m = TALLY.get(victim);
        float[] t = m == null ? null : m.get(p.getUUID());
        return t != null && t[1] > 0 && t[0] * 2 >= t[1];
    }

    /** Curses exorcised with jujutsu, and by whom: a cursed site only pays XP to the sorcerers who really fought it. */
    private static final Map<UUID, UUID> EXORCISED_BY = new HashMap<>();

    public static void exorcisedBy(LivingEntity curse, ServerPlayer p) {
        if (EXORCISED_BY.size() > 4096) EXORCISED_BY.clear();
        EXORCISED_BY.put(curse.getUUID(), p.getUUID());
    }

    /** Who earned these curses (null for ones it doesn't know about, e.g. killed before a restart). */
    public static UUID exorcist(UUID curse) {
        return EXORCISED_BY.get(curse);
    }

    public static void clear() {
        TAGGED.clear();
        MELEE.clear();
        PURPLE.clear();
        TALLY.clear();
        EXORCISED_BY.clear();
        SEEN.clear();
    }

    private JjkDamage() {}
}
