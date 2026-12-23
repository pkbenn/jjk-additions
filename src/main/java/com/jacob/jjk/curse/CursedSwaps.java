package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * JJK Additions: when an ordinary mob spawns naturally, a share of them turn up as their cursed version instead. One
 * for one, so the mob cap doesn't move, and where the ordinary mob can't spawn the cursed one can't either.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class CursedSwaps {
    static final Map<EntityType<?>, CurseType> SWAPS = Map.of(EntityType.CREEPER, CurseType.WAILER, EntityType.SKELETON, CurseType.MARROW_ARCHER,
            EntityType.ENDERMAN, CurseType.WATCHER, EntityType.DROWNED, CurseType.UNDERTOW,
            EntityType.SHEEP, CurseType.BLACK_SHEEP, EntityType.SLIME, CurseType.GORGER, EntityType.SPIDER, CurseType.BROOD_MOTHER, EntityType.PHANTOM, CurseType.SLEEPLESS, EntityType.GHAST, CurseType.MOURNER);

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSpawn(FinalizeSpawnEvent event) {
        MobSpawnType why = event.getSpawnType();
        if (why == MobSpawnType.STRUCTURE && event.getEntity().getType() == EntityType.VILLAGER) event.getEntity().getPersistentData().putBoolean(ROLLED, true);
        if (why == MobSpawnType.STRUCTURE && event.getEntity().getType() == EntityType.VILLAGER && event.getLevel().getRandom().nextFloat() < CurseNumbers.get("hollow_villager.chance"))
            event.getEntity().getPersistentData().putBoolean(HOLLOW, true);   // (world generation has its own threads: the rest waits until it's in the world)
        if (why == MobSpawnType.STRUCTURE && event.getEntity().getType() == EntityType.ZOMBIE_VILLAGER) event.getEntity().getPersistentData().putBoolean(ABANDONED, true);
        if (event.isSpawnCancelled() || event.isCanceled() || why != MobSpawnType.NATURAL && why != MobSpawnType.CHUNK_GENERATION) return;   // (never spawners, breeding or eggs)
        CurseType t = SWAPS.get(event.getEntity().getType());
        var level = event.getLevel();
        if (t == null || level.getRandom().nextFloat() >= CurseNumbers.get("cursedMobs.swapChance") || !allowed(t, level.getLevel(), event.getX(), event.getY(), event.getZ())) return;
        if (t == CurseType.BLACK_SHEEP && event.getSpawnData() != null) return;   // only the first of a flock can be one: never two together
        if (t == CurseType.BROOD_MOTHER && level.getBrightness(LightLayer.SKY, BlockPos.containing(event.getX(), event.getY(), event.getZ())) > 0) return;   // underground only
        CurseEntity c = ModEntities.<CurseEntity>type(t).create(level.getLevel());
        if (c == null) return;
        c.moveTo(event.getX(), event.getY(), event.getZ(), event.getEntity().getYRot(), 0);
        if (t == CurseType.GORGER && !level.noCollision(c)) return;   // bigger than most slimes
        c.finalizeSpawn(level, event.getDifficulty(), why, null);
        event.setSpawnCancelled(true);
        level.addFreshEntity(c);
    }

    private static final String HOLLOW = "jjk_hollow", ROLLED = "jjk_hollow_rolled", ABANDONED = "jjk_abandoned";

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel there && event.getEntity() instanceof ZombieVillager z && z.getPersistentData().getBoolean(ABANDONED)) {
            z.getPersistentData().remove(ABANDONED);
            CurseTasks.later(there, 1, () -> idol(there, z.blockPosition()));
        }
        if (!(event.getLevel() instanceof ServerLevel sl) || !(event.getEntity() instanceof Villager v) ) return;
        CompoundTag tag = v.getPersistentData();
        boolean fresh = tag.getBoolean(HOLLOW);
        // a villager from before the mod rolls once too, the first time it's loaded; one that's born, cured or hatched never does
        boolean old = !tag.getBoolean(ROLLED) && event.loadedFromDisk() && !v.isBaby() && v.getRandom().nextFloat() < CurseNumbers.get("hollow_villager.chance");
        tag.remove(HOLLOW);
        tag.putBoolean(ROLLED, true);
        if (!fresh && !old) return;
        CurseTasks.later(sl, 1, () -> {
            if (!v.isAlive() || v.isRemoved()) return;
            StructureStart village = sl.structureManager().getStructureWithPieceAt(v.blockPosition(), StructureTags.VILLAGE);
            if (village.isValid() && Villages.of(sl).take(village.getChunkPos().toLong())) hollow(sl, v, fresh);
        });
    }

    /** One of the villagers was never a villager. In a village someone may already live in, it's one more instead: nobody's librarian goes missing. */
    public static HollowVillagerEntity hollow(ServerLevel sl, Villager v, boolean replace) {
        HollowVillagerEntity h = ModEntities.<HollowVillagerEntity>type(CurseType.HOLLOW_VILLAGER).create(sl);
        h.moveTo(v.getX(), v.getY(), v.getZ(), v.getYRot(), 0);
        h.settle(v.getVillagerData(), v.blockPosition());
        if (replace) v.discard();
        sl.addFreshEntity(h);
        return h;
    }

    /** A village that came with zombies in it is an abandoned one: a Fallen Idol stands there. Null if it has one, or there's no room by this zombie. */
    public static FallenIdolEntity idol(ServerLevel sl, BlockPos zombie) {
        StructureStart village = sl.structureManager().getStructureWithPieceAt(zombie, StructureTags.VILLAGE);
        if (!village.isValid() || sl.getRandom().nextFloat() >= CurseNumbers.get("fallen_idol.chance")) return null;
        FallenIdolEntity f = ModEntities.<FallenIdolEntity>type(CurseType.FALLEN_IDOL).create(sl);
        if (f == null || !settle(sl, f, zombie, 10) || !Villages.of(sl).take(village.getChunkPos().toLong())) return null;
        f.setPersistenceRequired();
        sl.addFreshEntity(f);
        return f;
    }

    /** Stands a mob on open ground near a spot: the lowest place it fits, so not on a roof. False if it fits nowhere. */
    public static boolean settle(ServerLevel sl, Mob m, BlockPos near, int blocks) {
        BlockPos best = null;
        for (int i = 0; i < 24; i++) {
            BlockPos p = near.offset(sl.getRandom().nextInt(blocks * 2 + 1) - blocks, 0, sl.getRandom().nextInt(blocks * 2 + 1) - blocks);
            if (!sl.isLoaded(p)) continue;
            p = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
            if (best != null && p.getY() >= best.getY() || !sl.getBlockState(p.below()).isFaceSturdy(sl, p.below(), Direction.UP) || !sl.getFluidState(p).isEmpty()) continue;
            m.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
            if (sl.noCollision(m)) best = p;
        }
        if (best != null) m.moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, sl.getRandom().nextFloat() * 360, 0);
        return best != null;
    }

    /** Villages that have had their Hollow Villager or Fallen Idol: one each, ever. */
    public static final class Villages extends SavedData {
        private final Set<Long> done = new HashSet<>();

        public static Villages of(ServerLevel sl) {
            return sl.getDataStorage().computeIfAbsent(new Factory<>(Villages::new, (tag, r) -> {
                Villages v = new Villages();
                for (long l : tag.getLongArray("done")) v.done.add(l);
                return v;
            }, null), "jjk_hollow_villages");
        }

        public boolean take(long village) {
            boolean first = done.add(village);
            if (first) setDirty();
            return first;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLongArray("done", done.stream().mapToLong(l -> l).toArray());
            return tag;
        }
    }

    /** Grade 2 and up only near a sorcerer who can take it, or far from where everyone starts. */
    public static boolean allowed(CurseType t, ServerLevel level, double x, double y, double z) {
        if (t == CurseType.WATCHER && level.dimension() != Level.END && (level.dimension() != Level.OVERWORLD || level.isDay())) return false;   // the End, or the Overworld from dusk to dawn
        if (t.grade < 2) return true;
        var p = level.getNearestPlayer(x, y, z, -1, false);
        return p != null && Sorcery.data(p).grade() >= CurseNumbers.get("cursedMobs.gatePlayerGrade") || farOut(level, x, z);
    }

    /** Measured in Overworld blocks, so in the Nether it's an eighth of that. */
    static boolean farOut(ServerLevel level, double x, double z) {
        BlockPos spawn = level.getSharedSpawnPos();
        double k = level.dimensionType().coordinateScale(), far = CurseNumbers.get("cursedMobs.gateBlocks");
        double dx = x * k - spawn.getX(), dz = z * k - spawn.getZ();
        return dx * dx + dz * dz >= far * far;
    }

    /** To an ordinary mob it's just another ordinary mob. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof CursedMob c && !c.isServant()
                && EntityType.getKey(event.getEntity().getType()).getNamespace().equals("minecraft")) event.setCanceled(true);
    }

    private CursedSwaps() {}
}
