package com.jacob.jjk.prison;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Qte;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import com.jacob.jjk.fx.AnimIds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.Predicate;

/**
 * The Prison Realm. Open the gate on someone within 4 blocks and keep them close; the seal only takes while they're
 * distracted (stunned, caught in a QTE, their technique sealed...), and it needs 3 seconds of that inside an 8 second
 * window. Then it folds shut around them.
 *
 * Sealed players go to a cell of their own in a pocket dimension; sealed mobs are kept in the cube. Anyone below
 * Special Grade is let out after 5 minutes. Special Grades are held until the holder opens the cube, or until they
 * Break the Seal: three rhythm phases, each harder than the last, that the holder can undo by reinforcing it.
 */
public final class PrisonRealm {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, JJKMod.id("prison_realm"));

    public static final double GATE_REACH = 6, GATE_RANGE = 4.5;
    public static final int GATE_WINDOW = 160, SEAL_NEEDED = 60, FAIL_COOLDOWN = 600, OPEN_COOLDOWN = 100;
    /** Anyone below Special Grade: 5 minutes. */
    public static final int LOWER_GRADE_HOLD = 6000;
    public static final int PHASES = 3, LOCKOUT_FAIL = 900, PHASE_GAP = 200, REINFORCE_COOLDOWN = 300, DRAINED = 6000;
    /** A sealed Special Grade curse wins a phase on its own this often. */
    public static final int CURSE_BREAK_INTERVAL = 2400;
    static final int[] BEATS = {3, 4, 5}, INTERVAL = {14, 12, 10};

    /** More ways to count as distracted. Domain expansions add themselves here. */
    public static final List<Predicate<LivingEntity>> DISTRACTIONS = new ArrayList<>();

    /** Set while we move someone across dimensions ourselves, so the travel guard lets it through. */
    static boolean transferring;

    // ================================================================ cube data

    static CompoundTag data(ItemStack s) {
        return s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    static void setData(ItemStack s, CompoundTag t) {
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(t));
    }

    public static UUID cubeId(ItemStack s) {
        CompoundTag t = data(s);
        if (!t.hasUUID("cube")) {
            t.putUUID("cube", UUID.randomUUID());
            setData(s, t);
        }
        return t.getUUID("cube");
    }

    public static boolean occupied(ItemStack s) {
        return data(s).contains("kind");
    }

    static void clearOccupant(ItemStack s) {
        CompoundTag t = data(s);
        for (String k : new String[]{"kind", "who", "name", "special", "sealedAt", "releaseAt", "entity", "progress", "nextBreakAt"}) t.remove(k);
        setData(s, t);
    }

    /** Is this the cube with that id? */
    static boolean isCube(ItemStack s, UUID id) {
        if (!s.is(ModItems.PRISON_REALM.get())) return false;
        CompoundTag t = data(s);
        return t.hasUUID("cube") && t.getUUID("cube").equals(id);
    }

    /** Who's holding this cube right now, if anyone online is. */
    static ServerPlayer findHolder(MinecraftServer server, UUID cube) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            for (ItemStack s : p.getInventory().items) if (isCube(s, cube)) return p;
            for (ItemStack s : p.getInventory().offhand) if (isCube(s, cube)) return p;
        }
        return null;
    }

    static ItemStack findStack(ServerPlayer p, UUID cube) {
        for (ItemStack s : p.getInventory().items) if (isCube(s, cube)) return s;
        for (ItemStack s : p.getInventory().offhand) if (isCube(s, cube)) return s;
        return ItemStack.EMPTY;
    }

    static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    // ================================================================ who can be sealed, and how strong they are

    public static boolean special(LivingEntity e) {
        if (e instanceof ServerPlayer sp) return Sorcery.data(sp).grade() >= Grades.SPECIAL;
        if (e instanceof CurseEntity c) return c.curseType().isSpecial();
        EntityType<?> t = e.getType();
        return t == EntityType.WITHER || t == EntityType.WARDEN || t == EntityType.ELDER_GUARDIAN;
    }

    static boolean sealable(ServerPlayer holder, LivingEntity e) {
        if (e == holder || !e.isAlive() || e instanceof EnderDragon || e.isMultipartEntity()) return false;
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
        if (e.level().dimension() == DIM) return false;
        for (Gate g : GATES.values()) if (g.target == e) return false;
        return true;
    }

    /** The seal only takes while the target's attention is elsewhere. */
    public static boolean distracted(LivingEntity t) {
        if (Stun.isStunned(t)) return true;
        if (t instanceof CurseEntity c && c.techniqueSealed()) return true;
        if (t instanceof ServerPlayer sp) {
            SorcererData d = Sorcery.data(sp);
            if (d.qteTechnique >= 0 || d.parryOpen || com.jacob.jjk.tool.ToolEvents.aimingRatio(sp.getUUID())) return true;
            if (sp.isUsingItem()) {   // committed to a wind-up
                ItemStack u = sp.getUseItem();
                if (u.is(ModItems.KAMUTOKE.get()) || u.is(ModItems.SPLIT_SOUL_KATANA.get()) || u.is(ModItems.YUTA_KATANA.get()) || u.is(ModItems.MEIMEI_AXE.get())) return true;
            }
        }
        for (Predicate<LivingEntity> p : DISTRACTIONS) if (p.test(t)) return true;
        return false;
    }

    // ================================================================ the gate

    static final class Gate {
        ServerPlayer holder;
        UUID cube;
        LivingEntity target;
        int ticks, meter;
        boolean distracted;
    }

    static final Map<UUID, Gate> GATES = new HashMap<>();

    public static boolean gateOpen(ServerPlayer holder) {
        return GATES.containsKey(holder.getUUID());
    }

    /** Right-click with an empty cube: open the gate on whoever is in front of you. */
    public static void tryOpenGate(ServerPlayer holder, ItemStack cube) {
        if (gateOpen(holder)) return;
        long now = now(holder.server);
        CompoundTag t = data(cube);
        if (t.getLong("drainedUntil") > now) {
            Sorcery.bar(holder, String.format("The cube is still knitting itself back together (%ds)", (t.getLong("drainedUntil") - now) / 20), ChatFormatting.GRAY);
            return;
        }
        if (holder.level().dimension() == DIM) return;
        LivingEntity target = aimed(holder);
        if (target == null) {
            Sorcery.bar(holder, "No one to seal", ChatFormatting.GRAY);
            return;
        }
        if (target.distanceTo(holder) > GATE_RANGE) {
            Sorcery.bar(holder, "Too far - the gate only reaches 4 blocks", ChatFormatting.GRAY);
            return;
        }
        Gate g = new Gate();
        g.holder = holder;
        g.cube = cubeId(cube);
        g.target = target;
        GATES.put(holder.getUUID(), g);
        Fx.on(target, FxType.GATE_OPEN, holder.getId());
        Fx.on(holder, FxType.CAST_ANIM, AnimIds.GATE_OPEN);
        sound(holder.serverLevel(), target.position(), ModSounds.GATE_OPEN.get(), 1.5f, 1f);
        Sorcery.bar(holder, "Gate open - keep them close and distracted", ChatFormatting.DARK_RED);
        if (target instanceof ServerPlayer tp) Sorcery.bar(tp, "The Prison Realm has opened around you...", ChatFormatting.DARK_RED);
    }

    static LivingEntity aimed(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Vec3 end = eye.add(look.scale(GATE_REACH));
        AABB box = p.getBoundingBox().expandTowards(look.scale(GATE_REACH)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p, eye, end, box, e -> e instanceof LivingEntity l && sealable(p, l), GATE_REACH * GATE_REACH);
        if (hit != null && hit.getEntity() instanceof LivingEntity l) return l;
        LivingEntity best = null;   // nobody under the crosshair: the closest one in front
        double bd = GATE_RANGE * GATE_RANGE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(GATE_RANGE), e -> sealable(p, e))) {
            Vec3 to = e.position().subtract(p.position());
            if (to.lengthSqr() > 1e-4 && to.normalize().dot(look) < 0.6) continue;
            double d = to.lengthSqr();
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    static void tickGates(MinecraftServer server) {
        for (Iterator<Gate> it = GATES.values().iterator(); it.hasNext(); ) {
            Gate g = it.next();
            ServerPlayer holder = g.holder.isRemoved() || g.holder.hasDisconnected() ? null : g.holder;
            LivingEntity t = g.target;
            String why = null;
            ItemStack cube = holder == null ? ItemStack.EMPTY
                    : isCube(holder.getMainHandItem(), g.cube) ? holder.getMainHandItem() : isCube(holder.getOffhandItem(), g.cube) ? holder.getOffhandItem() : ItemStack.EMPTY;
            if (holder == null || !holder.isAlive()) why = "";
            else if (cube.isEmpty()) why = "You let go of the cube - the gate closed.";
            else if (!t.isAlive() || t.isRemoved()) why = "";
            else if (t.level() != holder.level() || t.distanceTo(holder) > GATE_RANGE) why = "They slipped out of the gate's reach.";
            else if (Stun.isStunned(holder)) why = "You lost hold of the gate.";
            else if (++g.ticks > GATE_WINDOW) why = "The gate closed - they were never distracted long enough.";
            if (why != null) {
                it.remove();
                closeGate(holder, g, why);
                continue;
            }
            boolean d = distracted(t);
            if (d) g.meter++;
            if (d != g.distracted || g.ticks % 4 == 0) {
                g.distracted = d;
                if (d && g.ticks % 8 == 0) sound(holder.serverLevel(), t.position(), ModSounds.GATE_TICK.get(), 0.9f, 0.9f + g.meter / 100f);
                progress(holder, g);
            }
            if (g.ticks % 20 == 10) Fx.on(holder, FxType.STANCE_SYNC, AnimIds.GATE_OPEN);
            if (g.meter >= SEAL_NEEDED) {
                it.remove();
                seal(holder, cube, g);
            }
        }
    }

    private static void progress(ServerPlayer holder, Gate g) {
        float param = Math.min(100, g.meter * 100f / SEAL_NEEDED) + (g.distracted ? 1000 : 0);
        Entity t = g.target;
        if (!(t.level() instanceof ServerLevel sl)) return;
        Vec3 pos = t.position();
        var payload = new com.jacob.jjk.network.FxPayload(FxType.GATE_PROGRESS.ordinal(), pos.x, pos.y, pos.z,
                GATE_WINDOW - g.ticks, holder.getId(), 0, param, t.getId());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(sl, null, pos.x, pos.y, pos.z, 128, payload);
    }

    private static void closeGate(ServerPlayer holder, Gate g, String why) {
        if (g.target.isAlive()) Fx.on(g.target, FxType.GATE_CLOSE, 0);
        if (holder == null) return;
        Fx.on(holder, FxType.CAST_ANIM, -1);
        if (why.isEmpty()) return;
        sound(holder.serverLevel(), g.target.position(), ModSounds.GATE_FAIL.get(), 1.2f, 1f);
        holder.getCooldowns().addCooldown(ModItems.PRISON_REALM.get(), FAIL_COOLDOWN);
        Sorcery.bar(holder, why, ChatFormatting.GRAY);
    }

    // ================================================================ sealing

    private static void seal(ServerPlayer holder, ItemStack cube, Gate g) {
        LivingEntity t = g.target;
        ServerLevel sl = holder.serverLevel();
        Vec3 c = t.position().add(0, t.getBbHeight() / 2, 0);
        Fx.on(t, FxType.GATE_CLOSE, 1);
        Fx.at(sl, FxType.SEAL, c, Vec3.ZERO, t.getBbHeight());
        Fx.on(holder, FxType.CAST_ANIM, AnimIds.GATE_SEAL);
        sound(sl, c, ModSounds.SEAL.get(), 2f, 1f);
        long now = now(holder.server);
        boolean sp = special(t);
        CompoundTag d = data(cube);
        d.putString("name", t.getDisplayName().getString());
        d.putBoolean("special", sp);
        d.putLong("sealedAt", now);
        d.putLong("releaseAt", sp ? -1 : now + LOWER_GRADE_HOLD);
        d.putInt("progress", 0);
        if (t instanceof ServerPlayer target) {
            d.putString("kind", "player");
            d.putUUID("who", target.getUUID());
            setData(cube, d);
            imprison(holder, target, g.cube, sp, now);
        } else {
            t.ejectPassengers();
            t.stopRiding();
            CompoundTag nbt = new CompoundTag();
            if (!t.saveAsPassenger(nbt)) return;
            d.putString("kind", "mob");
            d.put("entity", nbt);
            if (sp) d.putLong("nextBreakAt", now + CURSE_BREAK_INTERVAL);
            setData(cube, d);
            t.remove(Entity.RemovalReason.DISCARDED);
        }
        Sorcery.title(holder, Component.empty(), Component.literal("Sealed: " + d.getString("name")).withStyle(ChatFormatting.DARK_RED));
        if (sp) Sorcery.bar(holder, "A Special Grade - it will try to break out", ChatFormatting.RED);
    }

    private static void imprison(ServerPlayer holder, ServerPlayer target, UUID cube, boolean special, long now) {
        PrisonData data = PrisonData.get(target.server);
        PrisonData.Prisoner p = new PrisonData.Prisoner();
        p.uuid = target.getUUID();
        p.name = target.getGameProfile().getName();
        p.cube = cube;
        p.special = special;
        p.sealedAt = now;
        p.releaseAt = special ? -1 : now + LOWER_GRADE_HOLD;
        p.cell = data.freeCell();
        p.originDim = target.level().dimension().location().toString();
        p.origin = target.position();
        p.cubeDim = holder.level().dimension().location().toString();
        p.cubePos = holder.position();
        p.cubeSeen = now;
        data.prisoners.put(p.uuid, p);
        data.setDirty();
        Qte.interrupt(target);
        if (target.isUsingItem()) target.stopUsingItem();
        sendToCell(target, p, data);
        Sorcery.title(target, Component.literal("PRISON REALM").withStyle(ChatFormatting.DARK_RED),
                Component.literal(special ? "Sealed. Use a technique key to fight the seal." : "Sealed for 5 minutes.").withStyle(ChatFormatting.GRAY));
    }

    static void sendToCell(ServerPlayer target, PrisonData.Prisoner p, PrisonData data) {
        ServerLevel prison = target.server.getLevel(DIM);
        if (prison == null) return;
        if (!data.built.contains(p.cell)) {
            PrisonCell.build(prison, p.cell);
            data.built.add(p.cell);
            data.setDirty();
        }
        Vec3 at = PrisonCell.spawn(p.cell);
        transferring = true;
        try {
            target.teleportTo(prison, at.x, at.y, at.z, target.getYRot(), 0);
        } finally {
            transferring = false;
        }
        target.setDeltaMovement(Vec3.ZERO);
        target.fallDistance = 0;
    }

    public static boolean isPrisoner(ServerPlayer p) {
        PrisonData.Prisoner r = PrisonData.get(p.server).prisoners.get(p.getUUID());
        return r != null && !r.pending;
    }

    // ================================================================ letting them out

    record Dest(ServerLevel level, Vec3 pos) {}

    static Dest dest(MinecraftServer server, PrisonData.Prisoner p) {
        long now = now(server);
        if (p.cubeSeen >= 0 && now - p.cubeSeen <= 100) {
            ServerLevel l = level(server, p.cubeDim);
            if (l != null) return new Dest(l, p.cubePos);
        }
        ServerLevel l = level(server, p.originDim);
        return l != null ? new Dest(l, p.origin) : new Dest(server.overworld(), Vec3.atBottomCenterOf(server.overworld().getSharedSpawnPos()));
    }

    static ServerLevel level(MinecraftServer server, String dim) {
        ResourceLocation id = ResourceLocation.tryParse(dim);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** Somewhere a body fits, near pos. */
    static Vec3 safe(ServerLevel level, Vec3 pos) {
        BlockPos b = BlockPos.containing(pos);
        for (int dy = 0; dy < 8; dy++) {
            BlockPos at = b.above(dy);
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty())
                return new Vec3(pos.x, at.getY(), pos.z);
        }
        return pos;
    }

    /** Release a player. If they're offline they come out when they next log in. */
    static void release(MinecraftServer server, PrisonData.Prisoner p, Dest to, boolean burst) {
        PrisonData data = PrisonData.get(server);
        ACTIVE_PHASES.remove(p.uuid);
        ServerPlayer sp = server.getPlayerList().getPlayer(p.uuid);
        Vec3 at = safe(to.level, to.pos);
        if (sp == null) {
            p.pending = true;
            p.pendingDim = to.level.dimension().location().toString();
            p.pendingPos = at;
            data.setDirty();
            return;
        }
        data.prisoners.remove(p.uuid);
        data.setDirty();
        transferring = true;
        try {
            sp.teleportTo(to.level, at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
        } finally {
            transferring = false;
        }
        sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 4, false, false));
        Fx.at(to.level, FxType.PRISON_RELEASE, at.add(0, 1, 0), Vec3.ZERO, burst ? 1 : 0);
        sound(to.level, at, burst ? ModSounds.PRISON_BREAKOUT.get() : ModSounds.PRISON_RELEASE.get(), 2f, 1f);
        Sorcery.title(sp, Component.empty(), Component.literal(burst ? "You broke out of the Prison Realm!" : "The Prison Realm lets you go.").withStyle(burst ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }

    /** Holder opens the cube (sneak + right-click). */
    public static void open(ServerPlayer holder, ItemStack cube) {
        CompoundTag d = data(cube);
        Vec3 at = holder.position().add(holder.getLookAngle().multiply(1, 0, 1).normalize().scale(2));
        if ("player".equals(d.getString("kind"))) {
            PrisonData.Prisoner p = PrisonData.get(holder.server).byCube(cubeId(cube));
            clearOccupant(cube);
            if (p != null) release(holder.server, p, new Dest(holder.serverLevel(), at), false);
        } else if ("mob".equals(d.getString("kind"))) {
            releaseMob(holder.serverLevel(), cube, at, false, null);
        }
        Fx.on(holder, FxType.CAST_ANIM, AnimIds.GATE_SEAL);
        holder.getCooldowns().addCooldown(ModItems.PRISON_REALM.get(), OPEN_COOLDOWN);
    }

    static Entity releaseMob(ServerLevel level, ItemStack cube, Vec3 at, boolean burst, LivingEntity angryAt) {
        CompoundTag d = data(cube);
        CompoundTag nbt = d.getCompound("entity");
        clearOccupant(cube);
        Vec3 pos = safe(level, at);
        Entity e = EntityType.loadEntityRecursive(nbt, level, en -> {
            en.moveTo(pos.x, pos.y, pos.z, en.getYRot(), en.getXRot());
            return en;
        });
        if (e == null) return null;
        if (level.getEntity(e.getUUID()) != null) e.setUUID(UUID.randomUUID());
        level.tryAddFreshEntityWithPassengers(e);
        if (angryAt != null && e instanceof Mob m) m.setTarget(angryAt);
        Fx.at(level, FxType.PRISON_RELEASE, pos.add(0, e.getBbHeight() / 2, 0), Vec3.ZERO, burst ? 1 : 0);
        sound(level, pos, burst ? ModSounds.PRISON_BREAKOUT.get() : ModSounds.PRISON_RELEASE.get(), 2f, 1f);
        if (burst) blast(level, pos, e);
        return e;
    }

    /** Breaking out throws everyone nearby back. */
    static void blast(ServerLevel level, Vec3 at, Entity except) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(4), e -> e != except)) {
            Vec3 push = e.position().subtract(at).multiply(1, 0, 1);
            push = push.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : push.normalize();
            e.setDeltaMovement(push.scale(1.3).add(0, 0.5, 0));
            e.hurtMarked = true;
            e.hurt(level.damageSources().magic(), 4);
        }
    }

    // ================================================================ the cube, wherever it is

    /** Every tick for a cube in an inventory (carrier set) or on the ground (carrier null). */
    public static void cubeTick(ServerLevel level, ItemStack cube, Entity carrier, Vec3 pos) {
        CompoundTag d = data(cube);
        String kind = d.getString("kind");
        if (kind.isEmpty()) return;
        MinecraftServer server = level.getServer();
        long now = now(server);
        if (kind.equals("player")) {
            PrisonData data = PrisonData.get(server);
            PrisonData.Prisoner p = data.byCube(d.hasUUID("cube") ? d.getUUID("cube") : null);
            if (p == null) {   // let out some other way (timer, death, admin): the cube empties
                clearOccupant(cube);
                return;
            }
            if (level.getGameTime() % 10 == 0) {
                p.cubeDim = level.dimension().location().toString();
                p.cubePos = pos;
                p.cubeSeen = now;
                if (d.getInt("progress") != p.progress) {   // mirror escape progress onto the item (for its cracks)
                    d.putInt("progress", p.progress);
                    setData(cube, d);
                }
            }
            return;
        }
        // a mob in the cube
        boolean special = d.getBoolean("special");
        LivingEntity angry = carrier instanceof LivingEntity l ? l : null;
        if (!special && d.getLong("releaseAt") >= 0 && now >= d.getLong("releaseAt")) {
            releaseMob(level, cube, pos.add(carrier != null ? carrier.getLookAngle().multiply(1, 0, 1).scale(2) : Vec3.ZERO), false, null);
            if (carrier instanceof ServerPlayer sp) Sorcery.bar(sp, "The Prison Realm lets its prisoner go.", ChatFormatting.GRAY);
            return;
        }
        if (special && now >= d.getLong("nextBreakAt")) {
            int prog = d.getInt("progress") + 1;
            d.putInt("progress", prog);
            d.putLong("nextBreakAt", now + CURSE_BREAK_INTERVAL);
            setData(cube, d);
            crackFx(level, carrier, pos, prog);
            if (carrier instanceof ServerPlayer sp)
                Sorcery.bar(sp, "The cube cracks (" + prog + "/3) - right-click it to reinforce the seal!", ChatFormatting.RED);
            if (prog >= PHASES) {
                releaseMob(level, cube, pos.add(0, 0.5, 0), true, angry);
                drain(cube, now);
            }
        }
    }

    static void drain(ItemStack cube, long now) {
        CompoundTag d = data(cube);
        d.putLong("drainedUntil", now + DRAINED);
        setData(cube, d);
    }

    static void crackFx(ServerLevel level, Entity carrier, Vec3 pos, int prog) {
        if (carrier != null) Fx.on(carrier, FxType.CUBE_SHAKE, prog);
        else Fx.at(level, FxType.CUBE_SHAKE, pos, Vec3.ZERO, prog);
        sound(level, pos, ModSounds.CUBE_CRACK.get(), 1.4f, 1.1f - prog * 0.1f);
    }

    // ================================================================ Break the Seal (Special Grade prisoners)

    record Phase(int phase, int beats, int interval, long start, int[] hits) {}

    static final Map<UUID, Phase> ACTIVE_PHASES = new HashMap<>();

    /** A technique key pressed in the Prison Realm. Returns true if it was handled here. */
    public static boolean onTechniqueKey(ServerPlayer sp) {
        if (sp.level().dimension() != DIM) return false;
        PrisonData.Prisoner p = PrisonData.get(sp.server).prisoners.get(sp.getUUID());
        if (p == null || p.pending) return false;
        long now = now(sp.server);
        if (!p.special) {
            long left = Math.max(0, p.releaseAt - now) / 20;
            Sorcery.bar(sp, String.format("Your cursed energy can't reach past these walls. Released in %d:%02d", left / 60, left % 60), ChatFormatting.DARK_RED);
            return true;
        }
        if (ACTIVE_PHASES.containsKey(sp.getUUID())) return true;
        if (now < p.lockoutUntil) {
            Sorcery.bar(sp, String.format("The seal is too strong right now (%ds)", (p.lockoutUntil - now + 19) / 20), ChatFormatting.DARK_RED);
            return true;
        }
        SorcererData d = Sorcery.data(sp);
        float cost = d.maxEnergy() * 0.4f;
        if (cost > 0 && d.energy < cost) {
            Sorcery.bar(sp, "Not enough cursed energy to fight the seal", ChatFormatting.BLUE);
            return true;
        }
        d.energy -= cost;
        Sorcery.sync(sp);
        int n = Math.min(p.progress, PHASES - 1);
        int seed = sp.getRandom().nextInt(1 << 20);
        ACTIVE_PHASES.put(sp.getUUID(), new Phase(n + 1, BEATS[n], INTERVAL[n], now, new int[]{0}));
        Fx.only(sp, FxType.SEAL_PROMPT, sp.position(), new Vec3(BEATS[n], INTERVAL[n], seed), n + 1);
        Fx.on(sp, FxType.CAST_ANIM, AnimIds.BREAK_SEAL);
        ServerPlayer holder = findHolder(sp.server, p.cube);
        if (holder != null) {
            Sorcery.bar(holder, p.name + " is fighting the seal!", ChatFormatting.RED);
            Fx.on(holder, FxType.CUBE_SHAKE, 0);
        }
        return true;
    }

    /** One beat of the Break the Seal rhythm, judged on the prisoner's client. */
    public static void breakBeat(ServerPlayer sp, int index, int quality) {
        Phase ph = ACTIVE_PHASES.get(sp.getUUID());
        if (ph == null) return;
        PrisonData data = PrisonData.get(sp.server);
        PrisonData.Prisoner p = data.prisoners.get(sp.getUUID());
        if (p == null) {
            ACTIVE_PHASES.remove(sp.getUUID());
            return;
        }
        long now = now(sp.server);
        if (quality <= 0 || index != ph.hits[0]) {
            failPhase(sp, p, now);
            return;
        }
        ph.hits[0]++;
        if (ph.hits[0] < ph.beats) return;
        ACTIVE_PHASES.remove(sp.getUUID());
        p.progress++;
        p.lockoutUntil = now + PHASE_GAP;
        data.setDirty();
        Fx.only(sp, FxType.CELL_QUAKE, sp.position(), Vec3.ZERO, p.progress);
        sound(sp.serverLevel(), sp.position(), ModSounds.CUBE_CRACK.get(), 1.5f, 0.8f);
        ServerPlayer holder = findHolder(sp.server, p.cube);
        if (holder != null) {
            crackFx(holder.serverLevel(), holder, holder.position(), p.progress);
            if (p.progress < PHASES) Sorcery.bar(holder, "The cube cracks (" + p.progress + "/3) - right-click it to reinforce the seal!", ChatFormatting.RED);
        }
        if (p.progress >= PHASES) {
            breakout(sp.server, p, holder);
            return;
        }
        Sorcery.bar(sp, "The seal cracks (" + p.progress + "/3)", ChatFormatting.GOLD);
    }

    static void failPhase(ServerPlayer sp, PrisonData.Prisoner p, long now) {
        ACTIVE_PHASES.remove(sp.getUUID());
        p.lockoutUntil = now + LOCKOUT_FAIL;
        PrisonData.get(sp.server).setDirty();
        Sorcery.playSound(sp, ModSounds.FIZZLE.get(), 1f, 0.7f);
        Sorcery.bar(sp, "The seal holds. It'll be 45 seconds before you can try again.", ChatFormatting.DARK_RED);
    }

    static void breakout(MinecraftServer server, PrisonData.Prisoner p, ServerPlayer holder) {
        Dest to = dest(server, p);
        if (holder != null) {
            ItemStack cube = findStack(holder, p.cube);
            if (!cube.isEmpty()) {
                clearOccupant(cube);
                drain(cube, now(server));
            }
            to = new Dest(holder.serverLevel(), holder.position().add(holder.getLookAngle().multiply(1, 0, 1).normalize().scale(1.5)));
            Sorcery.title(holder, Component.empty(), Component.literal(p.name + " broke out of the Prison Realm!").withStyle(ChatFormatting.RED));
        }
        release(server, p, to, true);
        ServerPlayer sp = server.getPlayerList().getPlayer(p.uuid);
        blast(to.level, to.pos, sp);
    }

    // ================================================================ reinforcing (the holder)

    record PendingReinforce(UUID cube, long expires) {}

    static final Map<UUID, PendingReinforce> REINFORCING = new HashMap<>();

    /** Right-click with an occupied cube: if they're breaking out, tighten the seal (a timing prompt). */
    public static void tryReinforce(ServerPlayer holder, ItemStack cube) {
        CompoundTag d = data(cube);
        long now = now(holder.server);
        int progress = progressOf(holder.server, cube);
        if (progress <= 0) {
            Sorcery.bar(holder, "Holding: " + d.getString("name") + " - the seal holds firm. Sneak + right-click to open.", ChatFormatting.GRAY);
            return;
        }
        if (now < d.getLong("reinforceAt")) {
            Sorcery.bar(holder, String.format("Catch your breath (%ds)", (d.getLong("reinforceAt") - now + 19) / 20), ChatFormatting.GRAY);
            return;
        }
        if (REINFORCING.containsKey(holder.getUUID())) return;
        REINFORCING.put(holder.getUUID(), new PendingReinforce(cubeId(cube), now + 60));
        Fx.only(holder, FxType.REINFORCE_PROMPT, holder.position(), Vec3.ZERO, 24);
        Fx.on(holder, FxType.CAST_ANIM, AnimIds.REINFORCE);
    }

    static int progressOf(MinecraftServer server, ItemStack cube) {
        CompoundTag d = data(cube);
        if ("player".equals(d.getString("kind"))) {
            PrisonData.Prisoner p = PrisonData.get(server).byCube(cubeId(cube));
            return p == null ? 0 : p.progress;
        }
        return d.getInt("progress");
    }

    public static void reinforce(ServerPlayer holder, int quality) {
        PendingReinforce pr = REINFORCING.remove(holder.getUUID());
        if (pr == null) return;
        long now = now(holder.server);
        ItemStack cube = findStack(holder, pr.cube);
        if (cube.isEmpty() || now > pr.expires) return;
        CompoundTag d = data(cube);
        if (quality <= 0) {
            d.putLong("reinforceAt", now + 100);
            setData(cube, d);
            Sorcery.playSound(holder, ModSounds.FIZZLE.get(), 0.8f, 0.8f);
            Sorcery.bar(holder, "Your grip slipped.", ChatFormatting.GRAY);
            return;
        }
        d.putLong("reinforceAt", now + REINFORCE_COOLDOWN);
        if ("player".equals(d.getString("kind"))) {
            PrisonData data = PrisonData.get(holder.server);
            PrisonData.Prisoner p = data.byCube(pr.cube);
            if (p != null) {
                p.progress = Math.max(0, p.progress - 1);
                if (quality >= 2) p.lockoutUntil = Math.max(p.lockoutUntil, now) + 200;
                d.putInt("progress", p.progress);
                data.setDirty();
                ServerPlayer sp = holder.server.getPlayerList().getPlayer(p.uuid);
                if (sp != null) {
                    Fx.only(sp, FxType.CELL_QUAKE, sp.position(), Vec3.ZERO, -1);
                    Sorcery.bar(sp, "The walls tighten around you.", ChatFormatting.DARK_RED);
                }
            }
        } else {
            d.putInt("progress", Math.max(0, d.getInt("progress") - 1));
            d.putLong("nextBreakAt", now + CURSE_BREAK_INTERVAL + (quality >= 2 ? 1200 : 0));
        }
        setData(cube, d);
        Fx.on(holder, FxType.REINFORCE, quality);
        sound(holder.serverLevel(), holder.position(), ModSounds.REINFORCE.get(), 1.3f, 1f);
        Sorcery.bar(holder, quality >= 2 ? "The seal clamps down hard." : "The seal tightens.", ChatFormatting.DARK_RED);
    }

    // ================================================================ every tick

    public static void tick(MinecraftServer server) {
        tickGates(server);
        long now = now(server);
        REINFORCING.values().removeIf(r -> now > r.expires + 20);
        List<UUID> expired = new ArrayList<>();
        for (var en : ACTIVE_PHASES.entrySet()) {
            Phase ph = en.getValue();
            if (now > ph.start + 40 + (long) ph.beats * ph.interval + 40) expired.add(en.getKey());   // ran out of time: a miss
        }
        for (UUID id : expired) {
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            PrisonData.Prisoner p = PrisonData.get(server).prisoners.get(id);
            if (sp != null && p != null) failPhase(sp, p, now);
            else ACTIVE_PHASES.remove(id);
        }
        PrisonData data = PrisonData.get(server);
        boolean slow = now % 10 == 0;
        for (PrisonData.Prisoner p : new ArrayList<>(data.prisoners.values())) {
            if (p.pending) continue;
            if (slow && p.releaseAt >= 0 && now >= p.releaseAt) {
                release(server, p, dest(server, p), false);
                continue;
            }
            ServerPlayer sp = server.getPlayerList().getPlayer(p.uuid);
            if (sp == null) continue;
            contain(sp, p, data);
            if (!slow) continue;
            sp.getFoodData().setExhaustion(0);
            int flags = (p.special ? 1 : 0) + (ACTIVE_PHASES.containsKey(p.uuid) ? 2 : 0);
            Fx.only(sp, FxType.PRISON_STATUS, sp.position(),
                    new Vec3(p.releaseAt < 0 ? -1 : (p.releaseAt - now) / 20.0, p.progress, Math.max(0, p.lockoutUntil - now) / 20.0), flags);
        }
    }

    /**
     * The backstop, every tick: however a prisoner got out of their cell (a portal, another mod's warp, a teleport
     * item, a broken wall, a vehicle), they're put straight back. The event guards in PrisonEvents stop the usual
     * ways before they happen; this catches anything that slips past them.
     */
    static void contain(ServerPlayer sp, PrisonData.Prisoner p, PrisonData data) {
        if (sp.isPassenger()) sp.stopRiding();
        if (sp.level().dimension() != DIM) {
            sendToCell(sp, p, data);
            return;
        }
        if (sp.position().distanceTo(Vec3.atCenterOf(PrisonCell.center(p.cell))) > PrisonCell.LEASH) {
            Vec3 at = PrisonCell.spawn(p.cell);
            transferring = true;
            try {
                sp.teleportTo(at.x, at.y, at.z);
            } finally {
                transferring = false;
            }
            sp.setDeltaMovement(Vec3.ZERO);
            sp.fallDistance = 0;
        }
    }

    /** Logging in: finish a release that happened while they were away, or put a prisoner back in their cell. */
    public static void onLogin(ServerPlayer sp) {
        PrisonData data = PrisonData.get(sp.server);
        PrisonData.Prisoner p = data.prisoners.get(sp.getUUID());
        if (p != null && p.pending) {
            data.prisoners.remove(p.uuid);
            data.setDirty();
            ServerLevel l = level(sp.server, p.pendingDim);
            if (l == null) l = sp.server.overworld();
            transferring = true;
            try {
                sp.teleportTo(l, p.pendingPos.x, p.pendingPos.y, p.pendingPos.z, sp.getYRot(), sp.getXRot());
            } finally {
                transferring = false;
            }
            Sorcery.title(sp, Component.empty(), Component.literal("The Prison Realm let you go while you were away.").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (p != null) {
            if (sp.level().dimension() != DIM) sendToCell(sp, p, data);
            return;
        }
        if (sp.level().dimension() == DIM) {   // in the realm with no record (released some other way): out to spawn
            ServerLevel ow = sp.server.overworld();
            Vec3 at = safe(ow, Vec3.atBottomCenterOf(ow.getSharedSpawnPos()));
            transferring = true;
            try {
                sp.teleportTo(ow, at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
            } finally {
                transferring = false;
            }
        }
    }

    /** A prisoner died (e.g. /kill): death is no way out. Any escape attempt in progress is lost. */
    public static void onDeath(ServerPlayer sp) {
        ACTIVE_PHASES.remove(sp.getUUID());
    }

    /** ...and they wake up back in their cell, with their sentence still running. */
    public static void onRespawn(ServerPlayer sp) {
        PrisonData data = PrisonData.get(sp.server);
        PrisonData.Prisoner p = data.prisoners.get(sp.getUUID());
        if (p == null || p.pending) return;
        sendToCell(sp, p, data);
        Sorcery.title(sp, Component.literal("PRISON REALM").withStyle(ChatFormatting.DARK_RED),
                Component.literal("Death is no escape.").withStyle(ChatFormatting.GRAY));
    }

    /** Admin escape hatch: /jjk prison free <player>. */
    public static boolean free(MinecraftServer server, UUID who) {
        PrisonData.Prisoner p = PrisonData.get(server).prisoners.get(who);
        if (p == null) return false;
        release(server, p, dest(server, p), false);
        return true;
    }

    /** The dropped cube was destroyed (lava, void, despawned): whatever's inside gets out. */
    public static void cubeDestroyed(ServerLevel level, ItemStack cube, Vec3 at) {
        CompoundTag d = data(cube);
        if ("mob".equals(d.getString("kind"))) releaseMob(level, cube, at, true, null);
        else if ("player".equals(d.getString("kind"))) {
            PrisonData.Prisoner p = PrisonData.get(level.getServer()).byCube(cubeId(cube));
            if (p != null) release(level.getServer(), p, new Dest(level, at), true);
        }
    }

    public static void clear() {
        GATES.clear();
        ACTIVE_PHASES.clear();
        REINFORCING.clear();
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent s, float vol, float pitch) {
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    private PrisonRealm() {}
}
