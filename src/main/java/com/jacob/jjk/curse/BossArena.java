package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.protect.JoinProtection;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JJK Additions: Special Grade arenas, leashes, out-of-combat regen and hazard immunity (server config "bosses").
 *
 * A seal boss keeps its site's box (saved on the boss); any other Special Grade gets a leash round where it first
 * appeared. Players only hurt it from inside (projectiles and summons traced to their owner); outside hits are
 * negated with an "immune" cue. It returns if dragged out, retargets or pulls a stuck target in after 6 s, and goes
 * home with nobody inside. 30 s after the last hit traded with a player (or a player's nearby summon) and the last
 * player inside its arena or leash, it heals 1% a second.
 * Nothing here runs while it is inside a domain.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class BossArena {
    static final String TAG = "jjk_arena";
    public static final ResourceLocation KNOCKBACK_ID = JJKMod.id("boss_knockback");

    /** Transient per-boss state: last hit traded with a player, last time it reached its target, who that was. */
    static final class State {
        long combat = Long.MIN_VALUE / 2, present = Long.MIN_VALUE / 2, reach, none;
        UUID target;
    }

    static final Map<UUID, State> STATE = new HashMap<>();

    static State state(Entity e) {
        return STATE.computeIfAbsent(e.getUUID(), k -> new State());
    }

    public static boolean special(Entity e) {
        return e instanceof CurseEntity c && c.curseType().isSpecial();
    }

    /** A wild Special Grade (not someone's servant). */
    public static boolean boss(Entity e) {
        return e instanceof CurseEntity c && c.curseType().isSpecial() && !c.isServant();
    }

    // ---------------------------------------------------------------- the arena, saved on the boss

    public static void setArena(LivingEntity boss, AABB box, Vec3 home) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", boss.level().dimension().location().toString());
        t.putDouble("x0", box.minX); t.putDouble("y0", box.minY); t.putDouble("z0", box.minZ);
        t.putDouble("x1", box.maxX); t.putDouble("y1", box.maxY); t.putDouble("z1", box.maxZ);
        t.putDouble("hx", home.x); t.putDouble("hy", home.y); t.putDouble("hz", home.z);
        t.putBoolean("natural", false);
        boss.getPersistentData().put(TAG, t);
    }

    public static void setLeash(LivingEntity boss, Vec3 home) {
        CompoundTag t = new CompoundTag();
        t.putString("dim", boss.level().dimension().location().toString());
        t.putDouble("hx", home.x); t.putDouble("hy", home.y); t.putDouble("hz", home.z);
        t.putBoolean("natural", true);
        boss.getPersistentData().put(TAG, t);
    }

    static CompoundTag data(Entity boss) {
        CompoundTag t = boss.getPersistentData().getCompound(TAG);
        return t.isEmpty() ? null : t;
    }

    public static boolean natural(Entity boss) {
        CompoundTag t = data(boss);
        return t != null && t.getBoolean("natural");
    }

    public static Vec3 home(Entity boss) {
        CompoundTag t = data(boss);
        return t == null ? boss.position() : new Vec3(t.getDouble("hx"), t.getDouble("hy"), t.getDouble("hz"));
    }

    /** Does the arena/leash apply here (its own dimension, not inside a domain)? */
    static boolean active(Entity boss) {
        CompoundTag t = data(boss);
        return t != null && boss.level().dimension().location().toString().equals(t.getString("dim"));
    }

    /** Is this spot inside the boss's arena box, or within its leash? */
    public static boolean inside(Entity boss, Vec3 at) {
        CompoundTag t = data(boss);
        if (t == null) return true;
        if (t.getBoolean("natural")) {
            double dx = at.x - t.getDouble("hx"), dz = at.z - t.getDouble("hz"), r = ServerConfig.get(ServerConfig.BOSS_LEASH, 56);
            return dx * dx + dz * dz <= r * r;
        }
        return new AABB(t.getDouble("x0"), t.getDouble("y0"), t.getDouble("z0"), t.getDouble("x1"), t.getDouble("y1"), t.getDouble("z1")).contains(at);
    }

    /** A player who counts as present: alive, playing, past join protection, and inside. */
    static boolean present(Entity boss, Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !JoinProtection.isProtected(p) && inside(boss, p.position());
    }

    static int combatTicks(Entity boss) {
        return (int) Math.round(ServerConfig.get(natural(boss) ? ServerConfig.BOSS_COMBAT_NATURAL : ServerConfig.BOSS_COMBAT_ARENA, natural(boss) ? 25 : 12) * 20);
    }

    public static boolean inCombat(Entity boss, long now) {
        return now - state(boss).combat < combatTicks(boss);
    }

    /** The player a hit is really from (a player, or the owner of a summon or projectile), if they're near enough to count. */
    static Player fighter(DamageSource src, Entity boss) {
        Entity e = src.getEntity() != null ? src.getEntity() : src.getDirectEntity();
        Player p = JoinProtection.ownerOf(e);
        if (p == null || e == p) return p;
        double r = ServerConfig.get(ServerConfig.BOSS_SUMMON_OWNER_RANGE, 48);
        return p.distanceToSqr(boss) <= r * r ? p : null;   // a summon counts only while its owner is nearby
    }

    // ---------------------------------------------------------------- once a second

    public static void tick(CurseEntity boss, long now, List<? extends ServerPlayer> players) {
        if (!boss(boss) || !active(boss) || !(boss.level() instanceof ServerLevel sl)) return;
        State s = state(boss);
        Vec3 home = home(boss);
        if (!inside(boss, boss.position()) || boss.getY() < sl.getMinBuildHeight() + 2) {   // dragged, knocked, wandered or fallen out: back it goes
            goHome(boss, home);
            return;
        }
        List<ServerPlayer> here = new ArrayList<>();
        for (ServerPlayer p : players) if (present(boss, p)) here.add(p);
        if (!here.isEmpty()) s.present = now;   // anyone inside the arena (the whole site) holds its healing off
        if (!inCombat(boss, now) && now - s.present >= combatTicks(boss) && boss.getHealth() < boss.getMaxHealth())
            boss.heal(boss.getMaxHealth() * (float) ServerConfig.get(ServerConfig.BOSS_REGEN_PERCENT, 1) / 100f);   // a little each second, never all at once

        int patience = (int) Math.round(ServerConfig.get(ServerConfig.BOSS_RETARGET_SECONDS, 6) * 20);
        if (here.isEmpty()) {
            if (s.none == 0) s.none = now;
            if (now - s.none >= patience) {
                boss.setTarget(null);
                if (boss.position().distanceToSqr(home) > 16) goHome(boss, home);
            }
            return;
        }
        s.none = 0;
        LivingEntity t = boss.getTarget();
        UUID tid = t == null ? null : t.getUUID();
        if (tid == null || !tid.equals(s.target)) {   // a new target: give it the full patience
            s.target = tid;
            s.reach = now;
        }
        if (t == null) {
            boss.setTarget(nearest(boss, here, null));
            return;
        }
        if (now - s.reach < patience) return;
        // 6 s without reaching its target (it left, or it's perched out of reach): someone else inside, or pull it in
        ServerPlayer other = nearest(boss, here, t);
        if (other != null) boss.setTarget(other);
        else if (t instanceof ServerPlayer sp && here.contains(sp)) {
            if (safePull(sl, boss.position(), sp.position())) gapClose(boss, sp);
            else {   // never drag anyone over a drop or lava: it comes to them instead
                Vec3 at = Kenjaku.spot(sl, sp, sp.getBoundingBox().inflate(8, 8, 8), sl.random, 3, 4);
                if (!at.equals(sp.position()) && inside(boss, at)) boss.teleportTo(at.x, at.y, at.z);
            }
        }
        s.reach = now;
    }

    static ServerPlayer nearest(Entity boss, List<ServerPlayer> here, Entity not) {
        ServerPlayer best = null;
        for (ServerPlayer p : here) if (p != not && (best == null || p.distanceToSqr(boss) < best.distanceToSqr(boss))) best = p;
        return best;
    }

    /** Is there floor, and no lava, all along the first ten blocks of the pull? */
    public static boolean safePull(ServerLevel sl, Vec3 boss, Vec3 from) {
        Vec3 d = boss.subtract(from).multiply(1, 0, 1);
        double far = Math.min(10, d.length());
        for (double k = 1; k <= far; k++) {
            Vec3 p = from.add(d.normalize().scale(k));
            var m = net.minecraft.core.BlockPos.containing(p.x, p.y + 1, p.z).mutable();
            boolean floor = false;
            for (int i = 0; i < 12 && !floor; i++, m.move(0, -1, 0)) {
                if (sl.getFluidState(m).is(net.minecraft.tags.FluidTags.LAVA)) return false;
                floor = !sl.getBlockState(m).getCollisionShape(sl, m).isEmpty();
            }
            if (!floor) return false;
        }
        return true;
    }

    /** The gap-closer: the boss's cursed energy yanks its target off whatever it's perched on and toward it. */
    public static void gapClose(LivingEntity boss, ServerPlayer target) {
        Vec3 pull = boss.position().subtract(target.position());
        double flat = Math.sqrt(pull.x * pull.x + pull.z * pull.z);
        Vec3 v = flat < 0.01 ? new Vec3(0, 0.4, 0) : new Vec3(pull.x / flat * Math.min(2.5, flat * 0.25), 0.5, pull.z / flat * Math.min(2.5, flat * 0.25));
        target.setDeltaMovement(v);
        target.hurtMarked = true;
        if (boss.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, target.getX(), target.getY() + 1, target.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 1.5f, 0.6f);
        }
    }

    static void goHome(CurseEntity boss, Vec3 home) {
        if (boss.level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 1, boss.getZ(), 30, 0.5, 1, 0.5, 0.02);
        boss.stopRiding();
        boss.teleportTo(home.x, home.y, home.z);
        boss.resetFallDistance();
        boss.setDeltaMovement(Vec3.ZERO);
        boss.getNavigation().stop();
        boss.level().playSound(null, home.x, home.y, home.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5f, 0.5f);
    }

    // ---------------------------------------------------------------- events

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof CurseEntity c && !c.level().isClientSide && c.tickCount % 20 == 0 && c.curseType().isSpecial())
            tick(c, c.level().getGameTime(), ((ServerLevel) c.level()).players());
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !special(event.getEntity())) return;
        CurseEntity c = (CurseEntity) event.getEntity();
        AttributeInstance kb = c.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null) {
            kb.removeModifier(KNOCKBACK_ID);
            kb.addPermanentModifier(new AttributeModifier(KNOCKBACK_ID, ServerConfig.get(ServerConfig.BOSS_KNOCKBACK_RESISTANCE, 0.8), AttributeModifier.Operation.ADD_VALUE));
        }
        if (data(c) == null && c.level().dimension() != com.jacob.jjk.domain.Domains.DIM) setLeash(c, c.position());   // a seal overwrites this with its box
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        STATE.remove(event.getEntity().getUUID());
    }

    /** Hazards never wear a Special Grade down, and nobody hurts an arena boss from outside it. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity v = event.getEntity();
        if (!special(v)) return;
        DamageSource src = event.getSource();
        if (src.is(DamageTypes.IN_WALL) || src.is(DamageTypes.FALL) || src.is(DamageTypes.LAVA) || src.is(DamageTypes.DROWN)
                || src.is(DamageTypes.CACTUS) || src.is(DamageTypes.IN_FIRE) || src.is(DamageTypes.ON_FIRE)) {
            event.setCanceled(true);
            if (src.is(DamageTypes.LAVA) || src.is(DamageTypes.ON_FIRE)) v.clearFire();
            return;
        }
        if (!boss(v) || !active(v) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity e = src.getEntity() != null ? src.getEntity() : src.getDirectEntity();
        Player p = JoinProtection.ownerOf(e);
        if (p == null || inside(v, p.position())) return;
        event.setCanceled(true);
        if (v.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.ENCHANTED_HIT, v.getX(), v.getY() + v.getBbHeight() / 2, v.getZ(), 15, 0.4, 0.6, 0.4, 0.2);
            sl.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.2f, 0.7f);
        }
        if (p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.literal("Immune - fight it from inside its " + (natural(v) ? "territory" : "arena")).withStyle(ChatFormatting.RED), true);
    }

    /** "In combat": hits traded with a player, or a player's summon while its owner is nearby. Golems, villagers and stray pets don't count. */
    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        LivingEntity v = event.getEntity();
        Entity by = event.getSource().getEntity() != null ? event.getSource().getEntity() : event.getSource().getDirectEntity();
        long now = v.level().getGameTime();
        if (boss(v) && fighter(event.getSource(), v) != null) state(v).combat = now;
        if (boss(by)) {
            Player p = v instanceof Player pl ? pl : JoinProtection.ownerOf(v);
            double r = ServerConfig.get(ServerConfig.BOSS_SUMMON_OWNER_RANGE, 48);
            if (p != null && (p == v || p.distanceToSqr(by) <= r * r)) state(by).combat = now;
            if (by instanceof CurseEntity c && c.getTarget() == v) state(by).reach = now;
        }
    }

    @SubscribeEvent
    public static void onMount(EntityMountEvent event) {
        if (event.isMounting() && special(event.getEntityMounting())
                && (event.getEntityBeingMounted() instanceof Boat || event.getEntityBeingMounted() instanceof AbstractMinecart))
            event.setCanceled(true);
    }

    private BossArena() {}
}
