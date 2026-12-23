package com.jacob.jjk.domain;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.prison.PrisonRealm;
import com.jacob.jjk.registry.ModBlocks;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

import java.util.*;

/**
 * Domain Expansion. A last resort: only below half health (or to fight back from inside someone else's domain),
 * Grade 1 and up, 70% of your cursed energy, a two-second hand sign that a solid hit breaks, and five minutes to
 * recover afterwards. When it lands, a barrier closes over everyone within 13 blocks; they're pulled into the
 * domain's own space (a pocket dimension) for 20 seconds of its sure-hit effect, while the dome stands in the world
 * where it was cast. Breaking that dome from outside, the caster going down, or time running out collapses it and
 * puts everyone back where they stood. The caster's technique is burnt out for a minute after.
 */
public final class Domains {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, JJKMod.id("domain"));

    public static final double RADIUS = 13;
    public static final int SHELL = 15;
    public static final int CAST = 40, CLOSE = 20, DURATION = 400, LANDING = 20;
    public static final float COST = 0.7f, LOW_HP = 0.5f, BREAK_HIT = 4f;
    public static final int COOLDOWN = 6000, BURNOUT = 1200, FAIL_COOLDOWN = 1200;
    public static final int MIN_GRADE = 3;
    /** How far from the arena centre anyone may get before being pulled back in. */
    static final double LEASH = 21;
    static final String RETURN_TAG = "jjk_domain_return";

    static boolean transferring;

    static final class Casting {
        LivingEntity p;
        DomainType type;
        /** A Perfected domain opened without a barrier. */
        boolean open;
        int ticks;
        float hurt;
    }

    static final class Captured {
        UUID id;
        boolean player;
        Vec3 pos;
        float yaw, pitch;
    }

    public static final class Active {
        public final DomainType type;
        public final UUID owner;
        public final String ownerName;
        /** The caster: a player, or a curse (a curse is re-made when it's moved into the domain's space, so this follows it). */
        LivingEntity ownerRef;
        public final ServerLevel origin;
        public final Vec3 center;
        public final int slot;
        public int ticks;
        public float barrier, barrierMax;
        public boolean inside;
        /** A Perfected domain with no barrier: it stays in the real world, wider and shorter (see tickOpen). */
        public boolean open;
        /** How long it stands (mastery lengthens a player's) and how far its sure-hit reaches. */
        public int duration;
        public double radius = RADIUS;
        /** Seconds of enemies under its sure-hit so far, for its caster's mastery (capped per domain). */
        int pressure;
        public final List<BlockPos> shell = new ArrayList<>();
        int placed;
        final Map<UUID, Captured> captured = new LinkedHashMap<>();
        /** Per-victim bookkeeping for the sure-hits (last position, next hit). */
        final Map<UUID, Vec3> lastPos = new HashMap<>();
        final Map<UUID, Integer> nextHit = new HashMap<>();
        /** Who has been shown this dome (late arrivals are told about it when they come near). */
        final Set<UUID> seen = new HashSet<>();

        Active(DomainType type, LivingEntity owner, Vec3 center, int slot) {
            this.type = type;
            this.owner = owner.getUUID();
            this.ownerName = name(owner);
            this.ownerRef = owner;
            this.origin = (ServerLevel) owner.level();
            this.center = center;
            this.slot = slot;
            this.duration = type.duration;
        }

        public Vec3 arenaCenter() {
            return DomainArena.spawn(type, slot);
        }

        /** Ticks of the domain proper (after the barrier has closed). */
        public int age() {
            return open ? ticks : inside ? ticks - CLOSE : 0;
        }

        public int left() {
            return Math.max(0, duration - age());
        }

        public boolean holds(Entity e) {
            return captured.containsKey(e.getUUID());
        }
    }

    static final Map<UUID, Casting> CASTING = new HashMap<>();
    public static final List<Active> ACTIVE = new ArrayList<>();

    // ================================================================ queries

    public static Active owned(Entity e) {
        for (Active a : ACTIVE) if (a.owner.equals(e.getUUID())) return a;
        return null;
    }

    /** The domain this entity is caught inside (not its own), if any. */
    public static Active holding(Entity e) {
        for (Active a : ACTIVE) if (a.inside && a.holds(e) && !a.owner.equals(e.getUUID())) return a;
        return null;
    }

    /** The domain this entity is inside at all, its own included. */
    public static Active inside(Entity e) {
        for (Active a : ACTIVE) if (a.inside && a.holds(e)) return a;
        return null;
    }

    /** JJK Additions: ticks after the barrier closes before the sure-hit starts (server config, 5 s by default). */
    public static int sureHitTicks() {
        return (int) Math.round(com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.SURE_HIT_DELAY, 5) * 20);
    }

    /** Is the sure-hit on for this victim yet? Not before the delay, and never on a player still under join protection. */
    public static boolean sureHitOn(int age, Entity victim) {
        return age >= sureHitTicks() && !com.jacob.jjk.protect.JoinProtection.isProtected(victim);
    }

    /** The sure-hit countdown, once a second: on the action bar, with a rising chime. */
    static void countdown(Active a, java.util.Collection<ServerPlayer> to) {
        int age = a.age(), delay = sureHitTicks();
        if (age > delay || (delay - age) % 20 != 0) return;
        int left = (delay - age) / 20;
        for (ServerPlayer sp : to) {
            sp.displayClientMessage(left > 0
                    ? Component.literal("Sure-hit in " + left).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
                    : Component.literal("Sure-hit!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
            sp.playNotifySound(left > 0 ? net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value() : net.minecraft.sounds.SoundEvents.BELL_BLOCK,
                    net.minecraft.sounds.SoundSource.HOSTILE, 1f, left > 0 ? 0.6f + 0.1f * (5 - Math.min(5, left)) : 0.5f);
        }
    }

    /** Is this an attack from the caster of a domain that has the victim under its sure-hit (caught inside it, or in reach of an open one)? */
    public static boolean sureHit(LivingEntity victim, Entity attacker) {
        if (attacker == null) return false;
        Active held = holding(victim);
        if (held != null && held.owner.equals(attacker.getUUID())) return sureHitOn(held.age(), victim);
        Active o = owned(attacker);
        return o != null && o.open && victim.level() == o.origin && victim.position().distanceTo(o.center) <= o.radius && sureHitOn(o.age(), victim);
    }

    public static boolean casting(Entity e) {
        return CASTING.containsKey(e.getUUID());
    }

    /** The active domain whose barrier this block is part of. */
    public static Active barrierAt(Level level, BlockPos pos) {
        for (Active a : ACTIVE) {
            if (a.origin != level || a.open) continue;
            double d = Math.sqrt(pos.distToCenterSqr(a.center));
            if (Math.abs(d - SHELL) < 1.3) return a;
        }
        return null;
    }

    public static boolean burntOut(ServerPlayer p, SorcererData d) {
        long now = p.serverLevel().getGameTime();
        if (d.burnoutUntil <= now) return false;
        Sorcery.bar(p, String.format("Your technique is burnt out (%ds)", (d.burnoutUntil - now + 19) / 20), ChatFormatting.DARK_GRAY);
        return true;
    }

    static String name(LivingEntity e) {
        return e instanceof ServerPlayer sp ? sp.getGameProfile().getName() : e.getName().getString();
    }

    /** Dead, removed, or (a player) logged off. */
    static boolean gone(LivingEntity e) {
        if (e instanceof ServerPlayer sp) return sp.hasDisconnected() || !sp.isAlive();
        return e.isRemoved() || !e.isAlive();
    }

    /** The caster as it is now (a curse moved between dimensions is a new entity with the same id), or null if it's gone. */
    static LivingEntity liveOwner(Active a, MinecraftServer server) {
        if (a.ownerRef instanceof ServerPlayer sp) return gone(sp) ? null : sp;
        if (!gone(a.ownerRef)) return a.ownerRef;
        for (ServerLevel l : new ServerLevel[]{server.getLevel(DIM), a.origin}) {
            if (l != null && l.getEntity(a.owner) instanceof LivingEntity e && e.isAlive()) {
                a.ownerRef = e;
                return e;
            }
        }
        return null;
    }

    static long now(Entity e) {
        return e.level().getServer().overworld().getGameTime();
    }

    // ================================================================ the key

    public static void key(ServerPlayer p) {
        SorcererData d = Sorcery.data(p);
        if (p.level().dimension() == PrisonRealm.DIM) return;
        if (d.restriction == Restriction.PHYSICAL) {
            Sorcery.bar(p, "No cursed energy - no domain. (Sure-hits can't find you either.)", ChatFormatting.GRAY);
            return;
        }
        if (Stun.isStunned(p) && !DomainEffects.voidFrozen(p)) {
            Sorcery.bar(p, "You're stunned", ChatFormatting.YELLOW);
            return;
        }
        DomainType type = DomainType.of(d);
        if (type == null) {
            SimpleDomain.toggle(p, d);
            return;
        }
        boolean open = p.isShiftKeyDown() && DomainMastery.level(d) == DomainMastery.PERFECTED && type != DomainType.IDLE_DEATH_GAMBLE && holding(p) == null;
        tryCast(p, d, type, open);
    }

    static void tryCast(ServerPlayer p, SorcererData d, DomainType type) {
        tryCast(p, d, type, false);
    }

    static void tryCast(ServerPlayer p, SorcererData d, DomainType type, boolean open) {
        if (casting(p)) return;
        if (owned(p) != null) {
            Sorcery.bar(p, "Your domain is already open", ChatFormatting.GRAY);
            return;
        }
        if (d.grade() < MIN_GRADE) {
            Sorcery.bar(p, "Domain Expansion needs " + Grades.NAMES[MIN_GRADE], ChatFormatting.GRAY);
            return;
        }
        long now = now(p);
        if (d.burnoutUntil > now) {
            burntOut(p, d);
            return;
        }
        if (d.domainReadyAt > now) {
            long s = (d.domainReadyAt - now + 19) / 20;
            Sorcery.bar(p, String.format("Your domain is still recovering (%d:%02d)", s / 60, s % 60), ChatFormatting.GRAY);
            return;
        }
        Active host = holding(p);
        if (type.lastResort && host == null && p.getHealth() > p.getMaxHealth() * LOW_HP) {
            Sorcery.bar(p, "Domain Expansion is a last resort - only below half health", ChatFormatting.GRAY);
            return;
        }
        float costShare = DomainMastery.cost(type, DomainMastery.level(d), open);
        if (d.energy < d.maxEnergy() * costShare) {
            Sorcery.bar(p, (open ? "An open domain needs " : "Domain Expansion needs ") + Math.round(costShare * 100) + "% of your cursed energy", ChatFormatting.BLUE);
            return;
        }
        Casting c = new Casting();
        c.p = p;
        c.type = type;
        c.open = open;
        CASTING.put(p.getUUID(), c);
        if (p.isUsingItem()) p.stopUsingItem();
        Fx.on(p, FxType.CAST_ANIM, AnimIds.DOMAIN_SIGN);
        Fx.onDir(p, FxType.DOMAIN_CAST, new Vec3(type.ordinal(), 0, 0), CAST);
        sound(p.serverLevel(), p.position(), ModSounds.DOMAIN_CAST.get(), 2f, 1f);
        Sorcery.bar(p, open ? "Domain Expansion... without a barrier" : "Domain Expansion...", ChatFormatting.WHITE);
        for (ServerPlayer o : p.serverLevel().getPlayers(o -> o != p && o.distanceTo(p) < 24))
            Sorcery.bar(o, p.getGameProfile().getName() + " is forming a hand sign - hit them to break it!", ChatFormatting.RED);
    }

    /** Damage taken while making the hand sign. Enough of it breaks the sign. */
    public static boolean onHurt(LivingEntity e, float amount) {
        Casting c = CASTING.get(e.getUUID());
        if (c == null) return false;
        c.hurt += amount;
        float breakAt = c.p instanceof ServerPlayer ? BREAK_HIT : Math.max(BREAK_HIT, c.p.getMaxHealth() * CurseDomains.BREAK_SHARE);
        if (c.hurt < breakAt) return false;
        fail(c, "Your hand sign was broken!");
        return true;
    }

    static void fail(Casting c, String why) {
        CASTING.remove(c.p.getUUID());
        org.slf4j.LoggerFactory.getLogger("JJK-Domain").info("{}'s hand sign for {} failed after {} ticks: {}", name(c.p), c.type.displayName, c.ticks, why);
        Fx.onDir(c.p, FxType.DOMAIN_CAST, new Vec3(c.type.ordinal(), 0, 0), -1);
        sound((ServerLevel) c.p.level(), c.p.position(), ModSounds.BARRIER_HIT.get(), 1.4f, 0.7f);
        if (!(c.p instanceof ServerPlayer sp)) {
            CurseDomains.failed(c.p);
            return;
        }
        SorcererData d = Sorcery.data(sp);
        d.energy = Math.max(0, d.energy - d.maxEnergy() * 0.3f);
        d.domainReadyAt = now(sp) + FAIL_COOLDOWN;
        Fx.on(sp, FxType.CAST_ANIM, -1);
        Sorcery.bar(sp, why, ChatFormatting.RED);
        Sorcery.sync(sp);
    }

    /** A curse begins its hand sign. Returns false if it's already casting or has a domain open. */
    public static boolean castCurse(LivingEntity curse, DomainType type) {
        if (casting(curse) || owned(curse) != null) return false;
        if (curse.level().dimension() == DIM || curse.level().dimension() == PrisonRealm.DIM) return false;
        Casting c = new Casting();
        c.p = curse;
        c.type = type;
        CASTING.put(curse.getUUID(), c);
        Fx.onDir(curse, FxType.DOMAIN_CAST, new Vec3(type.ordinal(), 0, 0), CAST);
        sound((ServerLevel) curse.level(), curse.position(), ModSounds.DOMAIN_CAST.get(), 2.5f, 0.85f);
        for (ServerPlayer o : ((ServerLevel) curse.level()).getPlayers(o -> o.distanceTo(curse) < 32))
            Sorcery.bar(o, name(curse) + " is forming a hand sign - break it before the domain closes!", ChatFormatting.RED);
        return true;
    }

    static void tickCasting() {
        for (Casting c : new ArrayList<>(CASTING.values())) {
            if (gone(c.p)) {
                CASTING.remove(c.p.getUUID());
                continue;
            }
            if (Stun.isStunned(c.p) && !DomainEffects.voidFrozen(c.p)) {
                fail(c, "Stunned - your hand sign was broken!");
                continue;
            }
            if (++c.ticks >= CAST) {
                CASTING.remove(c.p.getUUID());
                complete(c);
            }
        }
    }

    /** Domain refinement, for clashes: grade, how much energy is left, desperation, and a little luck. */
    public static float refinement(LivingEntity e) {
        float hp = e.getHealth() / e.getMaxHealth();
        if (!(e instanceof ServerPlayer p)) return CurseDomains.REFINEMENT + (1 - hp) * 15 + e.getRandom().nextFloat() * 15;
        SorcererData d = Sorcery.data(p);
        return d.grade() * 10 + 20 * d.energy / Math.max(1, d.maxEnergy()) + (1 - hp) * 15 + p.getRandom().nextFloat() * 15
                + DomainMastery.refinement(DomainMastery.level(d));
    }

    static void complete(Casting c) {
        LivingEntity p = c.p;
        ServerPlayer sp = p instanceof ServerPlayer x ? x : null;
        SorcererData d = sp == null ? null : Sorcery.data(sp);
        // Refinement is taken before the domain is paid for: "energy left" means what you brought to the clash. (Measured
        // after paying, every player came in nearly empty while curses, which pay nothing, didn't: players lost most clashes.)
        float mine = refinement(p);
        if (d != null) {
            float cost = d.maxEnergy() * DomainMastery.cost(c.type, DomainMastery.level(d), c.open);
            if (d.energy < cost) {
                org.slf4j.LoggerFactory.getLogger("JJK-Domain").info("{}'s domain didn't form: {} energy, needs {}", sp.getGameProfile().getName(), d.energy, cost);
                Sorcery.bar(sp, "Your cursed energy ran dry before the domain formed", ChatFormatting.BLUE);
                Fx.on(sp, FxType.CAST_ANIM, -1);
                return;
            }
            d.energy -= cost;
            d.domainReadyAt = now(sp) + DomainMastery.cooldown(c.type, DomainMastery.level(d));
        }
        Active host = holding(p);
        if (host != null) {
            LivingEntity other = liveOwner(host, p.getServer());
            float theirs = other == null ? 0 : refinement(other);
            org.slf4j.LoggerFactory.getLogger("JJK-Domain").info("Domain clash: {}'s {} ({}) against {}'s {} ({})", name(p), c.type.displayName, mine,
                    host.ownerName, host.type.displayName, theirs);
            ServerLevel arena = (ServerLevel) p.level();
            Fx.at(arena, FxType.DOMAIN_CLASH, p.position().add(0, 1, 0), new Vec3(c.type.ordinal(), host.type.ordinal(), 0), 1);
            sound(arena, p.position(), ModSounds.DOMAIN_SHATTER.get(), 2.5f, 0.8f);
            if (mine > theirs) {
                if (sp != null) com.jacob.jjk.quest.Milestones.grant(sp, com.jacob.jjk.quest.Milestones.DOMAIN_CLASH);
                boolean pays = clashPays(p, other);
                if (sp != null && pays) DomainMastery.gain(sp, DomainMastery.CLASH_WIN);
                if (other instanceof ServerPlayer op && pays) DomainMastery.gain(op, DomainMastery.CLASH_LOSS);
                if (other instanceof ServerPlayer op) Sorcery.title(op, Component.literal("DOMAIN CRUSHED").withStyle(ChatFormatting.DARK_RED),
                        Component.literal(name(p) + "'s domain overpowered yours").withStyle(ChatFormatting.GRAY));
                collapse(host, true);
                expand(p, c.type);
            } else {
                if (d != null) {
                    d.burnoutUntil = now(sp) + c.type.burnout;
                    Fx.on(sp, FxType.CAST_ANIM, -1);
                    Sorcery.title(sp, Component.literal("DOMAIN CRUSHED").withStyle(ChatFormatting.DARK_RED),
                            Component.literal(host.ownerName + "'s domain is stronger").withStyle(ChatFormatting.GRAY));
                } else CurseDomains.failed(p);
                if (other instanceof ServerPlayer op) com.jacob.jjk.quest.Milestones.grant(op, com.jacob.jjk.quest.Milestones.DOMAIN_CLASH);
                boolean pays = clashPays(p, other);
                if (other instanceof ServerPlayer op && pays) DomainMastery.gain(op, DomainMastery.CLASH_WIN);
                if (sp != null && pays) DomainMastery.gain(sp, DomainMastery.CLASH_LOSS);
                if (other instanceof ServerPlayer op) Sorcery.bar(op, "Your domain held against " + name(p) + "'s", ChatFormatting.GOLD);
            }
            if (sp != null) Sorcery.sync(sp);
            return;
        }
        expand(p, c.type, c.open);
        if (sp != null) Sorcery.sync(sp);
    }

    // ================================================================ opening

    /** When each pair of players last clashed for mastery (server ticks). */
    static final Map<String, Integer> CLASHED = new HashMap<>();

    /** Two players trading clashes only earn mastery for it every so often; a clash with a curse always counts. */
    static boolean clashPays(LivingEntity a, LivingEntity b) {
        if (!(a instanceof ServerPlayer pa) || !(b instanceof ServerPlayer pb)) return true;
        String pair = pa.getUUID().compareTo(pb.getUUID()) < 0 ? pa.getUUID() + "+" + pb.getUUID() : pb.getUUID() + "+" + pa.getUUID();
        int now = pa.server.getTickCount();
        Integer last = CLASHED.get(pair);
        if (last != null && now - last < com.jacob.jjk.config.CurseNumbers.get("xp.clashGapSeconds") * 20) return false;
        CLASHED.put(pair, now);
        return true;
    }

    static int freeSlot(DomainType type) {
        for (int s = 0; ; s++) {
            boolean used = false;
            for (Active a : ACTIVE) if (a.type == type && a.slot == s) used = true;
            if (!used) return s;
        }
    }

    static void expand(LivingEntity p, DomainType type) {
        expand(p, type, false);
    }

    public static void expand(LivingEntity p, DomainType type, boolean open) {
        ServerLevel level = (ServerLevel) p.level();
        if (level.dimension() == DIM || level.dimension() == PrisonRealm.DIM) return;
        Active a = new Active(type, p, p.position(), freeSlot(type));
        int mastery = p instanceof ServerPlayer sp ? DomainMastery.level(Sorcery.data(sp)) : 0;
        a.barrierMax = a.barrier = p instanceof ServerPlayer sp ? (60 + 25 * Sorcery.data(sp).grade()) * DomainMastery.barrier(mastery) : CurseDomains.BARRIER;
        a.duration = p instanceof ServerPlayer ? DomainMastery.duration(type, mastery, open) : type.duration;
        a.duration += (int) Math.round(com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.DOMAIN_EXTRA, 5) * 20);   // JJK Additions: pays back the sure-hit delay
        if (open) {
            openField(a, p);
            return;
        }
        BlockPos c = BlockPos.containing(a.center);
        for (int dx = -SHELL - 1; dx <= SHELL + 1; dx++)
            for (int dy = -SHELL - 1; dy <= SHELL + 1; dy++)
                for (int dz = -SHELL - 1; dz <= SHELL + 1; dz++) {
                    BlockPos b = c.offset(dx, dy, dz);
                    double dist = Math.sqrt(b.distToCenterSqr(a.center));
                    if (dist < SHELL - 0.5 || dist >= SHELL + 0.5 || !level.isLoaded(b) || level.isOutsideBuildHeight(b)) continue;
                    BlockState s = level.getBlockState(b);
                    if (s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty())) a.shell.add(b);
                }
        a.shell.sort(Comparator.comparingInt(BlockPos::getY));
        ACTIVE.add(a);
        if (p instanceof ServerPlayer) Fx.on(p, FxType.CAST_ANIM, AnimIds.DOMAIN_OPEN);
        com.jacob.jjk.quest.Milestones.grant(p instanceof ServerPlayer sp0 ? sp0 : null, com.jacob.jjk.quest.Milestones.DOMAIN_EXPANSION);
        Fx.at(level, FxType.DOMAIN_CLOSE, a.center, new Vec3(type.ordinal(), 0, 0), SHELL);
        for (ServerPlayer o : level.players()) if (o.position().distanceTo(a.center) < 64) a.seen.add(o.getUUID());
        sound(level, a.center, ModSounds.DOMAIN_EXPAND.get(), 4f, 1f);
        java.util.List<ServerPlayer> viewers = new ArrayList<>(level.getEntitiesOfClass(ServerPlayer.class, new AABB(a.center, a.center).inflate(RADIUS + 1),
                o -> o.position().distanceTo(a.center) <= RADIUS + 1 && !o.isSpectator()));
        if (p instanceof ServerPlayer sp && !viewers.contains(sp)) viewers.add(0, sp);
        com.jacob.jjk.cine.Cinematics.domainOpening(p, viewers, type.ordinal(), false);
        // nobody slips out while it closes
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a.center, a.center).inflate(RADIUS), e -> e != p && e.position().distanceTo(a.center) <= RADIUS))
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CLOSE + 5, 3, false, false));
    }

    static void placeShell(Active a) {
        int want = a.inside ? a.shell.size() : (int) Math.ceil(a.shell.size() * Math.min(1f, (a.ticks + 1) / (float) CLOSE));
        BlockState wall = ModBlocks.DOMAIN_BARRIER.get().defaultBlockState().setValue(DomainBarrierBlock.TYPE, a.type.ordinal());
        for (; a.placed < want; a.placed++) {
            BlockPos b = a.shell.get(a.placed);
            BlockState s = a.origin.getBlockState(b);
            if (s.isAir() || (s.canBeReplaced() && s.getFluidState().isEmpty())) a.origin.setBlock(b, wall, 2);
        }
    }

    static boolean capturable(Active a, LivingEntity owner, LivingEntity e) {
        if (!e.isAlive() || e instanceof EnderDragon || e.isMultipartEntity()) return false;
        if (e instanceof Player pl && (pl.isSpectator() || (pl.isCreative() && pl != owner))) return false;
        if (e instanceof net.neoforged.neoforge.common.util.FakePlayer && e != owner) return false;   // other mods' machines
        for (Active o : ACTIVE) if (o != a && o.holds(e)) return false;
        return e == owner || e.position().distanceTo(a.center) <= RADIUS;
    }

    /** The barrier has closed: everyone inside goes into the domain. */
    static void enter(Active a, LivingEntity owner) {
        MinecraftServer server = a.origin.getServer();
        ServerLevel arena = server.getLevel(DIM);
        if (arena == null) {
            collapse(a, false);
            return;
        }
        DomainArena.ensure(arena, a.type, a.slot);
        DomainArena.keepLoaded(arena, a.type, a.slot, true);
        Vec3 ac = a.arenaCenter();
        List<LivingEntity> in = new ArrayList<>(a.origin.getEntitiesOfClass(LivingEntity.class, new AABB(a.center, a.center).inflate(RADIUS + 1), e -> capturable(a, owner, e)));
        if (!in.contains(owner)) in.add(0, owner);
        a.inside = true;
        for (LivingEntity e : in) {
            Captured r = new Captured();
            r.id = e.getUUID();
            r.player = e instanceof ServerPlayer;
            r.pos = e.position();
            r.yaw = e.getYRot();
            r.pitch = e.getXRot();
            a.captured.put(r.id, r);
            Vec3 rel = e == owner ? Vec3.ZERO : e.position().subtract(a.center).multiply(1, 0, 1);
            if (rel.length() > 12) rel = rel.normalize().scale(12);
            if (e != owner && rel.length() < 3) rel = rel.lengthSqr() < 1e-4 ? new Vec3(0, 0, 4) : rel.normalize().scale(4);
            Vec3 to = ac.add(rel);
            for (int k = 0; k < 4 && !arena.getBlockState(BlockPos.containing(to)).getCollisionShape(arena, BlockPos.containing(to)).isEmpty(); k++)
                to = to.add(0, 1, 0);   // landed in a table or a rock: stand on it instead
            if (e instanceof ServerPlayer sp) {
                CompoundTag t = new CompoundTag();
                t.putString("dim", a.origin.dimension().location().toString());
                t.putDouble("x", r.pos.x);
                t.putDouble("y", r.pos.y);
                t.putDouble("z", r.pos.z);
                sp.getPersistentData().put(RETURN_TAG, t);
            }
            try {
                Entity moved = move(e, arena, to, e.getYRot(), e.getXRot());
                if (e == owner && moved instanceof LivingEntity ml) a.ownerRef = ml;   // a curse is re-made on the far side
            } catch (RuntimeException ex) {
                org.slf4j.LoggerFactory.getLogger("JJK-Domain").error("Domain: couldn't move {} in", e, ex);
                a.captured.remove(r.id);
                continue;
            }
            if (e instanceof ServerPlayer sp) {
                Fx.only(sp, FxType.DOMAIN_ENTER, to, new Vec3(a.type.ordinal(), 0, 0), 0);
                // (the client draws its own title card on DOMAIN_ENTER)
            }
        }
        sound(arena, ac, ModSounds.DOMAIN_EXPAND.get(), 4f, 0.8f);
    }

    /** Move anything across dimensions. Players keep their entity; mobs are re-made on the far side (same UUID). */
    static Entity move(Entity e, ServerLevel to, Vec3 pos, float yaw, float pitch) {
        if (e instanceof net.neoforged.neoforge.common.util.FakePlayer) return e;   // can't change dimension (the self-test's caster)
        transferring = true;
        try {
            e.stopRiding();
            e.ejectPassengers();
            if (e instanceof ServerPlayer sp) {
                sp.teleportTo(to, pos.x, pos.y, pos.z, yaw, pitch);
                sp.setDeltaMovement(Vec3.ZERO);
                sp.fallDistance = 0;
                return sp;
            }
            if (e.level() == to) {
                e.teleportTo(pos.x, pos.y, pos.z);
                return e;
            }
            Entity n = e.changeDimension(new DimensionTransition(to, pos, Vec3.ZERO, yaw, pitch, DimensionTransition.DO_NOTHING));
            if (n != null) n.fallDistance = 0;
            return n;
        } finally {
            transferring = false;
        }
    }

    // ================================================================ while it stands

    public static void tick(MinecraftServer server) {
        tickCasting();
        for (Active a : new ArrayList<>(ACTIVE)) tickDomain(server, a);
        SimpleDomain.tick(server);
        DomainEffects.tickFrozen();
    }

    static void tickDomain(MinecraftServer server, Active a) {
        a.ticks++;
        if (a.open) {
            tickOpen(server, a);
            return;
        }
        LivingEntity owner = liveOwner(a, server);
        if (!a.inside) {
            if (owner == null || !owner.isAlive()) {
                collapse(a, false);
                return;
            }
            placeShell(a);
            if (a.ticks >= CLOSE) enter(a, owner);
            return;
        }
        ServerLevel arena = server.getLevel(DIM);
        if (owner == null || !owner.isAlive() || (owner.level() != arena && !(owner instanceof net.neoforged.neoforge.common.util.FakePlayer))) {
            collapse(a, false);
            return;
        }
        if (a.barrier <= 0) {
            collapse(a, true);
            return;
        }
        if (a.age() >= a.duration) {
            collapse(a, false);
            return;
        }
        Vec3 ac = a.arenaCenter();
        if (a.age() >= LANDING) {
            if (owner instanceof ServerPlayer osp) DomainEffects.caster(a, osp, Sorcery.data(osp));
            else DomainEffects.curseCaster(a, owner);
        }
        if (a.type == DomainType.IDLE_DEATH_GAMBLE && a.age() >= LANDING && owner instanceof ServerPlayer owner2) {
            List<ServerPlayer> watchers = new ArrayList<>();
            for (Captured r : a.captured.values()) if (r.player && arena.getEntity(r.id) instanceof ServerPlayer sp) watchers.add(sp);
            if (owner2 instanceof net.neoforged.neoforge.common.util.FakePlayer && !watchers.contains(owner2)) watchers.add(owner2);
            if (com.jacob.jjk.innate.IdleDeathGamble.domainTick(a, owner2, watchers, a.arenaCenter())) {
                collapse(a, false);
                return;
            }
        }
        List<ServerPlayer> inDomain = new ArrayList<>();
        for (Captured r : a.captured.values()) if (r.player && arena.getEntity(r.id) instanceof ServerPlayer sp) inDomain.add(sp);
        if (owner instanceof ServerPlayer osp && !inDomain.contains(osp)) inDomain.add(osp);
        countdown(a, inDomain);
        boolean pressing = false;
        for (Captured r : a.captured.values()) {
            Entity e = arena.getEntity(r.id);
            if (!(e instanceof LivingEntity l) || !l.isAlive() || e == owner) continue;
            if (l.position().distanceTo(ac) > LEASH) l.teleportTo(ac.x, ac.y, ac.z);
            if (sureHitOn(a.age(), l)) DomainEffects.apply(a, owner, l);
            pressing |= pressed(owner, l);
        }
        press(a, owner, pressing);
        if (a.ticks % 10 == 0) for (Captured r : a.captured.values())
            if (r.player && arena.getEntity(r.id) instanceof ServerPlayer sp) DomainSync.send(sp);
        if (a.ticks % 20 == 0) for (ServerPlayer o : a.origin.players())
            if (o.position().distanceTo(a.center) < 64 && a.seen.add(o.getUUID()))
                Fx.only(o, FxType.DOMAIN_STANDING, a.center, new Vec3(a.type.ordinal(), a.ticks, 0), SHELL);
    }

    /** An enemy worth mastering against: a curse, a monster or another player, under the sure-hit right now. */
    static boolean pressed(LivingEntity owner, LivingEntity v) {
        if (DomainEffects.ally(owner, v) || DomainEffects.immune(v)) return false;
        return v instanceof net.minecraft.world.entity.player.Player || v instanceof com.jacob.jjk.curse.CurseEntity || v instanceof net.minecraft.world.entity.monster.Enemy;
    }

    /** Once a second with an enemy under the sure-hit: a point of mastery for the caster, up to PRESSURE_CAP a domain. */
    static void press(Active a, LivingEntity owner, boolean pressing) {
        if (!pressing || a.age() < LANDING || a.ticks % 20 != 0 || a.pressure >= DomainMastery.PRESSURE_CAP) return;
        if (!(owner instanceof ServerPlayer sp)) return;
        DomainMastery.gain(sp, a.pressure++ == 0 ? 1 + DomainMastery.OPENED : 1);   // the points for opening it land with the first enemy caught
    }

    // ================================================================ a Perfected domain, without a barrier

    /** Opens it: no shell, no moving anyone. The domain spills over the real world around where it was cast. */
    static void openField(Active a, LivingEntity p) {
        a.open = true;
        a.radius = DomainMastery.OPEN_RADIUS;
        ACTIVE.add(a);
        ServerLevel level = a.origin;
        if (p instanceof ServerPlayer sp) {
            Fx.on(sp, FxType.CAST_ANIM, AnimIds.DOMAIN_OPEN);
            com.jacob.jjk.quest.Milestones.grant(sp, com.jacob.jjk.quest.Milestones.DOMAIN_EXPANSION);
            com.jacob.jjk.quest.Milestones.grant(sp, com.jacob.jjk.quest.Milestones.OPEN_DOMAIN);
        }
        Fx.at(level, FxType.DOMAIN_FIELD, a.center, new Vec3(a.radius, a.type.ordinal(), 0), a.duration, a.radius + 64);
        sound(level, a.center, ModSounds.DOMAIN_EXPAND.get(), 5f, 0.7f);
        java.util.List<ServerPlayer> viewers = new ArrayList<>(level.getEntitiesOfClass(ServerPlayer.class, new AABB(a.center, a.center).inflate(a.radius),
                o -> o.position().distanceTo(a.center) <= a.radius && !o.isSpectator()));
        if (p instanceof ServerPlayer sp && !viewers.contains(sp)) viewers.add(0, sp);
        com.jacob.jjk.cine.Cinematics.domainOpening(p, viewers, a.type.ordinal(), true);
        for (ServerPlayer o : level.getPlayers(o -> o.position().distanceTo(a.center) < a.radius + 24)) {
            if (o == p) continue;
            Sorcery.title(o, Component.literal("Domain Expansion").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                    Component.literal(a.ownerName + "'s " + a.type.displayName + " - with no barrier").withStyle(ChatFormatting.WHITE));
        }
        org.slf4j.LoggerFactory.getLogger("JJK-Domain").info("{} opened {} without a barrier (radius {}, {} ticks)", a.ownerName, a.type.displayName, a.radius, a.duration);
    }

    /** No barrier to break and nothing to escape into: it ends when its time runs out or its caster goes down. */
    static void tickOpen(MinecraftServer server, Active a) {
        LivingEntity owner = liveOwner(a, server);
        if (owner == null || owner.level() != a.origin || a.age() >= a.duration) {
            collapse(a, false);
            return;
        }
        if (a.age() >= LANDING) {
            if (owner instanceof ServerPlayer osp) DomainEffects.caster(a, osp, Sorcery.data(osp));
            else DomainEffects.curseCaster(a, owner);
        }
        countdown(a, a.origin.getPlayers(o -> o.position().distanceTo(a.center) <= a.radius));
        boolean pressing = false;
        for (LivingEntity l : a.origin.getEntitiesOfClass(LivingEntity.class, new AABB(a.center, a.center).inflate(a.radius),
                e -> e != owner && e.isAlive() && e.position().distanceTo(a.center) <= a.radius)) {
            if (l instanceof Player pl && (pl.isSpectator() || pl.isCreative())) continue;
            if (holding(l) != null) continue;
            if (sureHitOn(a.age(), l)) DomainEffects.apply(a, owner, l);
            pressing |= pressed(owner, l);
        }
        press(a, owner, pressing);
        if (a.ticks % 40 == 0) Fx.at(a.origin, FxType.DOMAIN_FIELD, a.center, new Vec3(a.radius, a.type.ordinal(), 0), a.left(), a.radius + 64);
    }

    // ================================================================ hitting it from outside

    static final Map<UUID, Long> HIT_CD = new HashMap<>();

    /** Damage the barrier from outside. by may be null (an explosion, a stray arrow). */
    public static void hitBarrier(Active a, ServerPlayer by, BlockPos at, float dmg) {
        hitBarrier(a, by, at, dmg, true);
    }

    /**
     * A technique landing on or near a barrier from outside. at = where it hit, reach = how far its force spreads.
     * Every domain whose wall that touches takes dmg. Returns whether anything was hit.
     */
    public static boolean impact(ServerLevel level, Vec3 at, double reach, float dmg, ServerPlayer by) {
        boolean any = false;
        for (Active a : new ArrayList<>(ACTIVE)) {
            if (a.origin != level || !a.inside) continue;
            double d = at.distanceTo(a.center);
            if (d < SHELL - 1.5 || d > SHELL + reach + 1) continue;   // from inside its own space nothing reaches it; too far misses
            Vec3 n = d < 1e-3 ? new Vec3(0, 1, 0) : at.subtract(a.center).normalize();
            hitBarrier(a, by, BlockPos.containing(a.center.add(n.scale(SHELL))), dmg, false);
            any = true;
        }
        return any;
    }

    /** Cracks spreading over the barrier as it weakens: around the hit, and here and there across the whole dome. */
    static void crack(Active a, BlockPos at, float dmg) {
        int stage = Mth.clamp((int) ((1 - a.barrier / a.barrierMax) * 10), 0, 9);
        int r = Mth.clamp((int) (1 + dmg / 15), 1, 5);
        for (BlockPos b : a.shell)
            if (b.distManhattan(at) <= r * 2 && b.distSqr(at) <= r * r) a.origin.destroyBlockProgress(crackId(b), b, Math.max(0, stage - (int) Math.sqrt(b.distSqr(at))));
        for (int i = 0; i < 4 + stage * 2 && !a.shell.isEmpty(); i++) {
            BlockPos b = a.shell.get(a.origin.random.nextInt(a.shell.size()));
            a.origin.destroyBlockProgress(crackId(b), b, Math.max(0, stage - 2 - a.origin.random.nextInt(3)));
        }
    }

    static int crackId(BlockPos b) {
        return -1 - (int) (Math.abs(b.asLong() * 2654435761L) % 1_000_000_000L);
    }

    static void hitBarrier(Active a, ServerPlayer by, BlockPos at, float dmg, boolean punch) {
        if (!a.inside || a.barrier <= 0) return;
        if (by != null && punch) {
            long now = now(by);
            Long next = HIT_CD.get(by.getUUID());
            if (next != null && now < next) return;
            HIT_CD.put(by.getUUID(), now + 8);
        }
        a.barrier = Math.max(0, a.barrier - dmg);
        Vec3 p = Vec3.atCenterOf(at);
        Fx.at(a.origin, FxType.BARRIER_HIT, p, p.subtract(a.center).normalize(), a.barrier / a.barrierMax);
        sound(a.origin, p, ModSounds.BARRIER_HIT.get(), 1.4f, 0.8f + 0.4f * (a.barrier / a.barrierMax));
        if (by != null) Sorcery.bar(by, String.format("Barrier %d%%", Math.round(100 * a.barrier / a.barrierMax)), ChatFormatting.GOLD);
        crack(a, at, dmg);
        ServerLevel arena = a.origin.getServer().getLevel(DIM);   // the people inside feel it
        if (arena != null) for (Captured r : a.captured.values())
            if (r.player && arena.getEntity(r.id) instanceof ServerPlayer sp) {
                Fx.only(sp, FxType.DOMAIN_TREMOR, sp.position(), Vec3.ZERO, a.barrier / a.barrierMax);
                DomainSync.send(sp);
            }
    }

    // ================================================================ closing

    static void collapse(Active a, boolean shattered) {
        if (!ACTIVE.remove(a)) return;
        org.slf4j.LoggerFactory.getLogger("JJK-Domain").info("{}'s {} collapsed at tick {} (barrier {}/{}, shattered {}, caster alive {}, caster in {})", a.ownerName, a.type.displayName,
                a.ticks, a.barrier, a.barrierMax, shattered, a.ownerRef.isAlive(), a.ownerRef.level().dimension().location());
        MinecraftServer server = a.origin.getServer();
        if (a.open) {
            Fx.at(a.origin, FxType.DOMAIN_FIELD, a.center, new Vec3(a.radius, a.type.ordinal(), 0), -1, a.radius + 64);
            sound(a.origin, a.center, ModSounds.DOMAIN_SHATTER.get(), 3f, 0.6f);
            for (LivingEntity l : a.origin.getEntitiesOfClass(LivingEntity.class, new AABB(a.center, a.center).inflate(a.radius + 2))) DomainEffects.release(l);
            if (a.ownerRef instanceof ServerPlayer sp) {
                SorcererData d = Sorcery.data(sp);
                d.burnoutUntil = now(sp) + a.type.burnout;
                Fx.on(sp, FxType.CAST_ANIM, -1);
                Sorcery.title(sp, Component.empty(), Component.literal("Your domain fades - your technique is burnt out").withStyle(ChatFormatting.GRAY));
                Sorcery.sync(sp);
            }
            return;
        }
        BlockState wall = ModBlocks.DOMAIN_BARRIER.get().defaultBlockState();
        for (int i = 0; i < a.placed; i++) {
            BlockPos b = a.shell.get(i);
            if (a.origin.getBlockState(b).is(wall.getBlock())) a.origin.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        Fx.at(a.origin, FxType.DOMAIN_SHATTER, a.center, new Vec3(a.type.ordinal(), 0, 0), SHELL);
        sound(a.origin, a.center, ModSounds.DOMAIN_SHATTER.get(), 4f, shattered ? 1f : 0.8f);
        ServerLevel arena = server.getLevel(DIM);
        if (a.inside && arena != null) DomainArena.keepLoaded(arena, a.type, a.slot, false);
        if (a.inside && arena != null) {
            for (Captured r : a.captured.values()) {
                Entity e = arena.getEntity(r.id);
                if (e == null) {
                    Entity elsewhere = r.player ? server.getPlayerList().getPlayer(r.id) : null;
                    if (elsewhere instanceof ServerPlayer sp && sp.level() != arena) sp.getPersistentData().remove(RETURN_TAG);
                    continue;   // dead, or offline (they come back out when they log in)
                }
                if (e instanceof LivingEntity l) DomainEffects.release(l);
                Vec3 to = safe(a.origin, r.pos);
                try {
                    move(e, a.origin, to, r.yaw, r.pitch);
                } catch (RuntimeException ex) {
                    org.slf4j.LoggerFactory.getLogger("JJK-Domain").error("Domain: couldn't move {} out", e, ex);
                }
                if (e instanceof ServerPlayer sp) {
                    if (!(a.ownerRef instanceof ServerPlayer) && sp.isAlive())
                        com.jacob.jjk.quest.Milestones.grant(sp, com.jacob.jjk.quest.Milestones.SURVIVED_CURSE_DOMAIN);
                    sp.getPersistentData().remove(RETURN_TAG);
                    sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 4, false, false));
                    Fx.only(sp, FxType.DOMAIN_ENTER, to, new Vec3(-1, 0, 0), 0);
                }
            }
        }
        if (!(a.ownerRef instanceof ServerPlayer)) {
            LivingEntity curse = liveOwner(a, server);
            if (curse != null) CurseDomains.closed(curse);
        }
        ServerPlayer owner = !(a.ownerRef instanceof ServerPlayer osp) ? null : osp.hasDisconnected() ? server.getPlayerList().getPlayer(a.owner) : osp;
        if (owner != null) {
            SorcererData d = Sorcery.data(owner);
            boolean paid = a.type == DomainType.IDLE_DEATH_GAMBLE && com.jacob.jjk.innate.IdleDeathGamble.paying(a.owner);
            if (!paid) d.burnoutUntil = now(owner) + a.type.burnout;   // a jackpot doesn't burn anything out
            Fx.on(owner, FxType.CAST_ANIM, -1);
            if (!paid) Sorcery.title(owner, Component.empty(), Component.literal(shattered ? "Your barrier was shattered - your technique is burnt out"
                    : "Your domain closes - your technique is burnt out").withStyle(ChatFormatting.GRAY));
            if (a.type == DomainType.IDLE_DEATH_GAMBLE) com.jacob.jjk.innate.IdleDeathGamble.domainEnd(a.owner, owner);
            Sorcery.sync(owner);
            DomainSync.send(owner);
        } else if (a.type == DomainType.IDLE_DEATH_GAMBLE) com.jacob.jjk.innate.IdleDeathGamble.domainEnd(a.owner, null);
        for (Captured r : a.captured.values())
            if (r.player && !r.id.equals(a.owner) && server.getPlayerList().getPlayer(r.id) instanceof ServerPlayer sp) {
                Sorcery.title(sp, Component.empty(), Component.literal(shattered ? "The barrier shatters!" : "The domain collapses").withStyle(ChatFormatting.GRAY));
                DomainSync.send(sp);
            }
    }

    static Vec3 safe(ServerLevel level, Vec3 pos) {
        BlockPos b = BlockPos.containing(pos);
        for (int dy = 0; dy < 8; dy++) {
            BlockPos at = b.above(dy);
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty())
                return new Vec3(pos.x, at.getY(), pos.z);
        }
        return pos;
    }

    // ================================================================ logins, restarts

    /** Logged in inside a domain's space that isn't holding them (it closed, or the server restarted): send them home. */
    public static void onLogin(ServerPlayer sp) {
        CompoundTag t = sp.getPersistentData().getCompound(RETURN_TAG);
        if (sp.level().dimension() != DIM) {
            sp.getPersistentData().remove(RETURN_TAG);
            return;
        }
        if (inside(sp) != null) return;
        ServerLevel to = null;
        Vec3 pos = null;
        if (!t.isEmpty()) {
            ResourceLocation id = ResourceLocation.tryParse(t.getString("dim"));
            if (id != null) to = sp.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
            pos = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
        }
        if (to == null) {
            to = sp.server.overworld();
            pos = Vec3.atBottomCenterOf(to.getSharedSpawnPos());
        }
        move(sp, to, safe(to, pos), sp.getYRot(), sp.getXRot());
        sp.getPersistentData().remove(RETURN_TAG);
    }

    public static void prune(long now) {
        HIT_CD.values().removeIf(t -> t < now);
    }

    public static void clear() {
        CASTING.clear();
        ACTIVE.clear();
        HIT_CD.clear();
        CLASHED.clear();
        SimpleDomain.clear();
        DomainEffects.clear();
        CurseDomains.clear();
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent s, float vol, float pitch) {
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    /** Test hook: open a domain right now, skipping the conditions and the sign. */
    /** Test hook: open this player's domain without a barrier, as a Perfected sorcerer sneaking would. */
    public static void forceOpen(ServerPlayer p) {
        DomainType t = DomainType.of(Sorcery.data(p));
        if (t != null) expand(p, t, true);
    }

    public static void forceExpand(ServerPlayer p) {
        DomainType t = DomainType.of(Sorcery.data(p));
        if (t != null) expand(p, t);
    }

    private Domains() {}
}
