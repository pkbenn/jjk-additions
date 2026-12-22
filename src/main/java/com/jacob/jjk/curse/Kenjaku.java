package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.protect.JoinProtection;
import com.jacob.jjk.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * JJK Additions: what Kenjaku does outside his own body. His stored copies (marked with his UUID) vanish when he isn't
 * there to hold them; now and then he takes over a cleared boss site a player is standing in; and Kenjaku's Stitch
 * (his trophy) hides its carrier from curses beyond a few blocks.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Kenjaku {
    public static final String STORED_TAG = "jjk_stored";
    /** Game time a player is held down by his Gravity until. */
    static final String PINNED = "jjk_kenjaku_pinned";

    /** One of Kenjaku's stored copies? */
    public static boolean stored(Entity e) {
        return e != null && e.getPersistentData().hasUUID(STORED_TAG);
    }

    /** A player who counts for him: alive, playing, past join protection. */
    public static boolean atRisk(Player p) {
        return p.isAlive() && !p.isSpectator() && !p.isCreative() && !JoinProtection.isProtected(p);
    }

    // ---------------------------------------------------------------- stored copies

    /** A copy whose Kenjaku is dead, disguised again or gone goes back in. */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        Entity e = event.getEntity();
        if (e.tickCount % 20 != 0 || !(e.level() instanceof ServerLevel sl) || !stored(e)) return;
        Entity owner = sl.getEntity(e.getPersistentData().getUUID(STORED_TAG));
        boolean held = owner instanceof KenjakuEntity k && k.isAlive() && !k.disguised();
        if (!held && (owner != null || e.tickCount > 40)) e.discard();   // (a moment's grace for him to load in beside it)
    }

    /** Gravity holds them: no jumping, no climbing back into the air, until it lets go. */
    @SubscribeEvent
    public static void onPinned(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Player p) || p.level().isClientSide) return;
        long until = p.getPersistentData().getLong(PINNED);
        if (until == 0) return;
        if (p.level().getGameTime() >= until) {
            p.getPersistentData().remove(PINNED);
            return;
        }
        Vec3 v = p.getDeltaMovement();
        if (v.y > -0.5) {
            p.setDeltaMovement(v.x * 0.5, -0.5, v.z * 0.5);
            p.hurtMarked = true;
        }
        p.stopFallFlying();
    }

    // ---------------------------------------------------------------- every Kenjaku alive, loaded or not

    static final class Alive extends SavedData {
        final Set<UUID> ids = new HashSet<>();

        static Alive load(CompoundTag tag, HolderLookup.Provider reg) {
            Alive a = new Alive();
            for (Tag t : tag.getList("ids", Tag.TAG_INT_ARRAY)) a.ids.add(NbtUtils.loadUUID(t));
            return a;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            ListTag l = new ListTag();
            for (UUID id : ids) l.add(NbtUtils.createUUID(id));
            tag.put("ids", l);
            return tag;
        }
    }

    static Alive alive(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Alive::new, Alive::load, null), "jjk_kenjaku");
    }

    public static int aliveCount(MinecraftServer server) {
        return alive(server).ids.size();
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof KenjakuEntity k && event.getLevel() instanceof ServerLevel sl && alive(sl.getServer()).ids.add(k.getUUID()))
            alive(sl.getServer()).setDirty();
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof KenjakuEntity k && event.getLevel() instanceof ServerLevel sl
                && k.getRemovalReason() != null && k.getRemovalReason().shouldDestroy() && alive(sl.getServer()).ids.remove(k.getUUID()))
            alive(sl.getServer()).setDirty();
    }

    // ---------------------------------------------------------------- taking over a cleared site

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int every = (int) Math.max(20, Math.round(ServerConfig.get(ServerConfig.KENJAKU_TAKEOVER_MINUTES, 10) * 1200));
        ServerLevel ow = server.overworld();
        boolean night = night(ow);
        if (night && !wasNight) hunt(ow, ow.players(), ow.random, ServerConfig.get(ServerConfig.KENJAKU_HUNT_CHANCE, 0.005));
        wasNight = night;
        if (server.getTickCount() % every != 0) return;
        for (ServerLevel sl : server.getAllLevels()) takeover(sl, sl.players(), sl.random, ServerConfig.get(ServerConfig.KENJAKU_TAKEOVER_CHANCE, 0.02));
    }

    static boolean wasNight = true;   // (no hunt on the server's first tick, even at night)

    public static boolean night(ServerLevel sl) {
        long t = sl.getDayTime() % 24000;
        return t >= 13000 && t < 23000;
    }

    /** Nightfall: every player at or above the hunt grade gets their own roll; at most one Kenjaku comes. Returns him, or null. */
    public static KenjakuEntity hunt(ServerLevel sl, List<? extends Player> players, RandomSource r, double chance) {
        if (sl.getDifficulty() == Difficulty.PEACEFUL || aliveCount(sl.getServer()) > 0) return null;
        int min = ServerConfig.get(ServerConfig.KENJAKU_HUNT_MIN_GRADE, 2);
        for (Player p : players) {
            if (!atRisk(p) || com.jacob.jjk.sorcery.Sorcery.data(p).grade() < min || r.nextDouble() >= chance) continue;
            Vec3 at = spot(sl, p, p.getBoundingBox().inflate(40, 12, 40), r, 18, 8);
            KenjakuEntity k = (KenjakuEntity) ModEntities.CURSES.get(CurseType.KENJAKU).get().create(sl);
            if (k == null) return null;
            k.moveTo(at.x, at.y, at.z, r.nextFloat() * 360, 0);
            k.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
            k.setPersistenceRequired();
            k.hunter = true;
            BossArena.setLeash(k, at);
            sl.addFreshEntity(k);
            if (sl.getEntity(k.getUUID()) != k) return null;
            k.reveal(p);
            for (ServerPlayer o : sl.getEntitiesOfClass(ServerPlayer.class, k.getBoundingBox().inflate(64)))
                o.sendSystemMessage(net.minecraft.network.chat.Component.literal("<Kenjaku> " + p.getGameProfile().getName()
                        + ". I've been watching you grow. Let's see what that body can do.").withStyle(net.minecraft.ChatFormatting.DARK_RED));
            return k;
        }
        return null;
    }

    /** One takeover roll for each player standing in a cleared boss site; at most one Kenjaku comes. Returns him, or null. */
    public static KenjakuEntity takeover(ServerLevel sl, List<? extends Player> players, RandomSource r, double chance) {
        if (sl.getDifficulty() == Difficulty.PEACEFUL || aliveCount(sl.getServer()) > 0) return null;
        for (Player p : players) {
            if (!atRisk(p)) continue;
            AABB box = com.jacob.jjk.world.Respawns.clearedBossSite(sl, p.blockPosition());
            if (box == null || r.nextDouble() >= chance) continue;
            Vec3 at = spot(sl, p, box, r, 10, 6);
            KenjakuEntity k = (KenjakuEntity) ModEntities.CURSES.get(CurseType.KENJAKU).get().create(sl);
            if (k == null) return null;
            k.moveTo(at.x, at.y, at.z, r.nextFloat() * 360, 0);
            k.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
            k.setPersistenceRequired();
            BossArena.setArena(k, box, at);   // the site is his now
            sl.addFreshEntity(k);
            return sl.getEntity(k.getUUID()) == k ? k : null;
        }
        return null;
    }

    /** Somewhere to stand 10-16 blocks from the player, inside the site; the player's own spot if nothing fits. */
    static Vec3 spot(ServerLevel sl, Player p, AABB box, RandomSource r, double near, double spread) {
        for (int i = 0; i < 16; i++) {
            double a = r.nextDouble() * Math.PI * 2, d = near + r.nextDouble() * spread;
            BlockPos b = BlockPos.containing(p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d);
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos f = b.above(dy);
                if (box.contains(Vec3.atBottomCenterOf(f)) && sl.getBlockState(f.below()).isFaceSturdy(sl, f.below(), net.minecraft.core.Direction.UP)
                        && sl.getBlockState(f).getCollisionShape(sl, f).isEmpty() && sl.getBlockState(f.above()).getCollisionShape(sl, f.above()).isEmpty()
                        && sl.getFluidState(f).isEmpty())
                    return Vec3.atBottomCenterOf(f);
            }
        }
        return p.position();
    }

    // ---------------------------------------------------------------- Kenjaku's Stitch

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof CurseEntity c) || c.isServant() || c instanceof KenjakuEntity ||   // (he is no curse: he knows exactly where you are)
                !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p)) return;
        if (!BossRewards.carrying(p, BossRewards.KENJAKUS_STITCH) || c.getLastHurtByMob() == p) return;
        double r = ServerConfig.get(ServerConfig.KENJAKU_STITCH_RANGE, 8);
        if (c.distanceToSqr(p) > r * r) event.setCanceled(true);
    }

    private Kenjaku() {}
}
