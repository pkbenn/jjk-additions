package com.jacob.jjk.world;

import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Concealment Barriers: which ones exist (loaded), whose they are, and which are active.
 *
 * A barrier is active only while its owner is within RADIUS of it, and a player has at most one active barrier (the
 * nearest of theirs). An active barrier hides every source of cursed energy within RADIUS from anyone sensing from
 * outside RADIUS, and costs its owner 20% of their max cursed energy. Dormant or active, a barrier always hides the
 * Sukuna Fingers stored in containers within RADIUS. Anyone inside RADIUS senses normally.
 */
public final class Concealment {
    public static final double RADIUS = 24;
    public static final float CE_PENALTY = 0.2f;

    /** Every loaded barrier and its owner (null owner: placed by something that isn't a player). */
    static final Map<GlobalPos, UUID> LOADED = new HashMap<>();
    /** Players that aren't on the player list but should count as online (the self-test's stand-ins). */
    public static final Map<UUID, ServerPlayer> EXTRA_PLAYERS = new HashMap<>();
    /** The active barrier of each owner who has one. */
    static final Map<UUID, GlobalPos> ACTIVE = new HashMap<>();

    static void loaded(Level level, BlockPos pos, UUID owner) {
        if (level.isClientSide) return;
        LOADED.put(GlobalPos.of(level.dimension(), pos.immutable()), owner);
    }

    static void unloaded(Level level, BlockPos pos) {
        if (level.isClientSide) return;
        LOADED.remove(GlobalPos.of(level.dimension(), pos));
    }

    /** Is this the owner's active barrier right now? */
    public static boolean isActive(ResourceKey<Level> dim, BlockPos pos) {
        return ACTIVE.containsValue(GlobalPos.of(dim, pos));
    }

    /**
     * Should a source of cursed energy at `at` be hidden from someone sensing from `from`? `storedFinger` marks a Sukuna
     * Finger sitting in a container, which any barrier hides, dormant or not.
     */
    public static boolean hides(ResourceKey<Level> dim, Vec3 at, Vec3 from, boolean storedFinger) {
        double r2 = RADIUS * RADIUS;
        if (storedFinger) {
            for (GlobalPos g : LOADED.keySet()) if (covers(g, dim, at, from, r2)) return true;
            return false;
        }
        for (GlobalPos g : ACTIVE.values()) if (covers(g, dim, at, from, r2)) return true;
        return false;
    }

    private static boolean covers(GlobalPos g, ResourceKey<Level> dim, Vec3 at, Vec3 from, double r2) {
        if (!g.dimension().equals(dim)) return false;
        Vec3 c = Vec3.atCenterOf(g.pos());
        return c.distanceToSqr(at) <= r2 && c.distanceToSqr(from) > r2;
    }

    /** Work out which barriers are active, light or dim them, and apply or lift the owners' cursed energy penalty. */
    public static void refresh(MinecraftServer server) {
        // forget barriers that are gone (broken by something that skipped the block's own removal)
        LOADED.keySet().removeIf(g -> {
            ServerLevel l = server.getLevel(g.dimension());
            return l == null || (l.isLoaded(g.pos()) && !(l.getBlockEntity(g.pos()) instanceof ConcealmentBarrierBlockEntity));
        });
        Map<UUID, GlobalPos> next = new HashMap<>();
        Map<UUID, Double> best = new HashMap<>();
        for (var e : LOADED.entrySet()) {
            UUID owner = e.getValue();
            if (owner == null) continue;
            ServerPlayer p = player(server, owner);
            if (p == null || !p.isAlive() || !p.level().dimension().equals(e.getKey().dimension())) continue;
            double d2 = p.position().distanceToSqr(Vec3.atCenterOf(e.getKey().pos()));
            if (d2 > RADIUS * RADIUS) continue;
            if (!best.containsKey(owner) || d2 < best.get(owner)) {
                best.put(owner, d2);
                next.put(owner, e.getKey());
            }
        }
        Set<UUID> changed = new HashSet<>(ACTIVE.keySet());
        changed.addAll(next.keySet());
        Set<GlobalPos> wasActive = new HashSet<>(ACTIVE.values());
        ACTIVE.clear();
        ACTIVE.putAll(next);
        // block states follow
        for (GlobalPos g : LOADED.keySet()) {
            boolean on = next.containsValue(g);
            if (on != wasActive.contains(g)) ConcealmentBarrierBlock.setLit(server.getLevel(g.dimension()), g.pos(), on);
        }
        for (GlobalPos g : wasActive) if (!LOADED.containsKey(g)) ConcealmentBarrierBlock.setLit(server.getLevel(g.dimension()), g.pos(), false);
        // the owners' cursed energy
        for (UUID u : changed) {
            ServerPlayer p = player(server, u);
            if (p == null) continue;
            SorcererData d = Sorcery.data(p);
            boolean on = next.containsKey(u);
            if (d.concealing != on) {
                d.concealing = on;
                Sorcery.applyAttributes(p, d);
                Sorcery.bar(p, on ? "Your barrier hides this place. (max cursed energy -20%)" : "Your barrier goes dormant.",
                        on ? net.minecraft.ChatFormatting.DARK_AQUA : net.minecraft.ChatFormatting.GRAY);
                Sorcery.sync(p);
            }
        }
    }

    static ServerPlayer player(MinecraftServer server, UUID id) {
        ServerPlayer p = server.getPlayerList().getPlayer(id);
        return p != null ? p : EXTRA_PLAYERS.get(id);
    }

    public static void clear() {
        EXTRA_PLAYERS.clear();
        LOADED.clear();
        ACTIVE.clear();
    }

    private Concealment() {}
}
