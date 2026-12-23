package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JJK Additions: Special Grades that live out in the world and never need an arena, so they turn up in worlds that are
 * already explored. Two of them belong to the Nether and two to the End, where they find players who spend time there;
 * now and then one walks up on someone at night in the Overworld. The Gashadokuro also rises where too much died.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class WildBosses {
    static final String VISITOR = "jjk_visitor";
    /** Each roaming boss and the dimension it belongs to (where its talisman works). */
    private static final Map<CurseType, ResourceKey<Level>> HOMES = Map.of(
            CurseType.POX_MOTHER, Level.NETHER, CurseType.GASHADOKURO, Level.NETHER,
            CurseType.NINE_TAILED_COURTESAN, Level.END, CurseType.QUAKE_CATFISH, Level.END,
            CurseType.CANNONEER, Level.OVERWORLD);

    /** Its home dimension, or null for a boss that has a site of its own instead. */
    public static ResourceKey<Level> home(CurseType t) {
        return HOMES.get(t);
    }

    public static List<CurseType> of(ResourceKey<Level> dim) {
        List<CurseType> out = new ArrayList<>();
        for (CurseType t : CurseType.values()) if (HOMES.containsKey(t) && (dim == Level.OVERWORLD || HOMES.get(t) == dim)) out.add(t);
        return out;
    }

    static boolean anyNear(ServerLevel sl, Player p) {
        return !sl.getEntitiesOfClass(CurseEntity.class, p.getBoundingBox().inflate(96), c -> c.isAlive() && BossArena.boss(c)).isEmpty();
    }

    /** One roll for each eligible player; at most one boss comes. Returns it, or null. */
    public static CurseEntity roll(ServerLevel sl, List<? extends Player> players, RandomSource r, double chance) {
        List<CurseType> pool = of(sl.dimension());
        if (sl.getDifficulty() == Difficulty.PEACEFUL || pool.isEmpty()) return null;
        for (Player p : players) {
            if (!Kenjaku.atRisk(p) || Sorcery.data(p).grade() < CurseNumbers.get("wild.minGrade") || r.nextDouble() >= chance || anyNear(sl, p)) continue;
            CurseEntity e = appear(sl, p, pool.get(r.nextInt(pool.size())), 24);
            if (e == null) continue;
            Surprise.came(p);
            return e;
        }
        return null;
    }

    /** Puts a curse on solid ground with room for its body, near blocks or a little further from a player. Null if there's no such place. */
    public static CurseEntity appear(ServerLevel sl, Player p, CurseType t, double near) {
        CurseEntity e = ModEntities.CURSES.get(t).get().create(sl);
        if (e == null) return null;
        AABB box = p.getBoundingBox().inflate(near + 14, 12, near + 14);
        for (int i = 0; i < 12; i++) {
            Vec3 at = Kenjaku.spot(sl, p, box, sl.random, near, 10);
            if (at.equals(p.position())) continue;
            e.moveTo(at.x, at.y, at.z, sl.random.nextFloat() * 360, 0);
            if (!sl.noCollision(e)) continue;
            e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null);
            e.getPersistentData().putBoolean(VISITOR, true);
            sl.addFreshEntity(e);
            if (sl.getEntity(e.getUUID()) != e) return null;
            e.setTarget(p);
            if (t.isBoss()) announce(sl, e);
            return e;
        }
        return null;
    }

    static void announce(ServerLevel sl, CurseEntity e) {
        sl.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.CURSE_AMBIENT.get(), SoundSource.HOSTILE, 4f, 0.5f);
        for (ServerPlayer o : sl.getEntitiesOfClass(ServerPlayer.class, e.getBoundingBox().inflate(64)))
            Sorcery.title(o, Component.literal(e.curseType().displayName).withStyle(ChatFormatting.DARK_RED),
                    Component.literal("A Special Grade is close").withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- the clock

    static boolean wasNight = true;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        ServerLevel ow = server.overworld();
        boolean night = Kenjaku.night(ow);
        if (night && !wasNight) {
            roll(ow, Surprise.due(ow.players()), ow.random, CurseNumbers.get("wild.nightVisitChance"));
            CalamityBeastEntity.nightfall(ow, ow.random);
            for (ServerPlayer p : Surprise.due(ow.players())) HasshakuSamaEntity.nightfall(ow, p);
        }
        wasNight = night;
        int now = server.getTickCount();
        if (now % 1200 == 0) OvertimeSalarymanEntity.haunt(ow);
        if (now % 100 == 0) for (ServerLevel sl : server.getAllLevels()) rise(sl, Surprise.due(sl.players()));
        if (now % (int) Math.max(20, CurseNumbers.get("wild.dimensionRollMinutes") * 1200) != 0) return;
        for (ServerLevel sl : server.getAllLevels())
            if (sl.dimension() == Level.NETHER || sl.dimension() == Level.END) roll(sl, Surprise.due(sl.players()), sl.random, CurseNumbers.get("wild.dimensionChance"));
    }

    /** A night visitor goes with the dark once nobody has fought it for a while. */
    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (event.getEntity().tickCount % 100 != 0 || !(event.getEntity() instanceof CurseEntity c) || !(c.level() instanceof ServerLevel sl)) return;
        if (!c.curseType().isBoss() || !c.getPersistentData().getBoolean(VISITOR) || !sl.dimensionType().hasSkyLight() || !sl.isDay()) return;
        if (sl.getGameTime() - BossArena.state(c).combat > CurseNumbers.get("wild.leaveMinutes") * 1200) c.discard();
    }

    /** It came for someone and got them: it goes, so it isn't standing on their grave when they get back. Whoever else is fighting it keeps it here. */
    static void won(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Player) || !(event.getSource().getEntity() instanceof CurseEntity c) || !(c.level() instanceof ServerLevel sl) || c.isServant()) return;
        if (!c.getPersistentData().getBoolean(VISITOR) && !(c instanceof KenjakuEntity k && k.hunter)) return;
        CurseTasks.later(sl, (int) (CurseNumbers.get("fairness.visitorLeavesSeconds") * 20), () -> {
            for (ServerPlayer p : sl.players()) if (Kenjaku.atRisk(p) && p.distanceToSqr(c) < 48 * 48) return;
            if (!c.isAlive()) return;
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, c.getX(), c.getY() + 1, c.getZ(), 40, 0.6, 1, 0.6, 0.02);
            c.discard();
        });
    }

    // ---------------------------------------------------------------- the Gashadokuro: too many dead in one place

    private static final Map<String, Integer> DEAD = new HashMap<>();
    private static long deadDay = -1;

    static String key(ServerLevel sl, ChunkPos c) {
        return sl.dimension().location() + "|" + c.x + "|" + c.z;
    }

    /** Counts deaths in a chunk today; returns the new total. */
    public static int died(ServerLevel sl, ChunkPos c, int n) {
        long day = sl.getServer().overworld().getGameTime() / 24000;
        if (day != deadDay) {
            DEAD.clear();
            deadDay = day;
        }
        return DEAD.merge(key(sl, c), n, Integer::sum);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        won(event);
        if (event.getEntity().level() instanceof ServerLevel sl && !(event.getEntity() instanceof Player) && !(event.getEntity() instanceof CurseEntity))
            died(sl, event.getEntity().chunkPosition(), 1);
    }

    /** At night (always, where there is no day) it rises near a player beside a chunk where enough died. */
    public static CurseEntity rise(ServerLevel sl, List<? extends Player> players) {
        double need = CurseNumbers.get("gashadokuro.risingDeaths");
        if (need <= 0 || DEAD.isEmpty() || sl.getDifficulty() == Difficulty.PEACEFUL || sl.dimensionType().hasSkyLight() && !sl.dimensionType().hasFixedTime() && !Kenjaku.night(sl)) return null;
        for (Player p : players) {
            if (!Kenjaku.atRisk(p) || Sorcery.data(p).grade() < CurseNumbers.get("wild.minGrade") || anyNear(sl, p)) continue;
            ChunkPos c = p.chunkPosition();
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                String k = key(sl, new ChunkPos(c.x + dx, c.z + dz));
                if (DEAD.getOrDefault(k, 0) < need) continue;
                CurseEntity e = appear(sl, p, CurseType.GASHADOKURO, 14);
                if (e == null) continue;
                DEAD.remove(k);
                Surprise.came(p);
                com.jacob.jjk.world.Respawns.markCalled(e);   // a mob farm raised it: it pays like a rematch
                return e;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        DEAD.clear();
        wasNight = true;
    }

    private WildBosses() {}
}
