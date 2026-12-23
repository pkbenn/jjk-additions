package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

import java.util.Map;

/**
 * JJK Additions: when an ordinary mob spawns naturally, a share of them turn up as their cursed version instead. One
 * for one, so the mob cap doesn't move, and where the ordinary mob can't spawn the cursed one can't either.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class CursedSwaps {
    static final Map<EntityType<?>, CurseType> SWAPS = Map.of(EntityType.CREEPER, CurseType.WAILER);

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onSpawn(FinalizeSpawnEvent event) {
        MobSpawnType why = event.getSpawnType();
        if (event.isSpawnCancelled() || event.isCanceled() || why != MobSpawnType.NATURAL && why != MobSpawnType.CHUNK_GENERATION) return;   // (never spawners, breeding or eggs)
        CurseType t = SWAPS.get(event.getEntity().getType());
        var level = event.getLevel();
        if (t == null || level.getRandom().nextFloat() >= CurseNumbers.get("cursedMobs.swapChance") || !allowed(t, level.getLevel(), event.getX(), event.getY(), event.getZ())) return;
        CurseEntity c = ModEntities.<CurseEntity>type(t).create(level.getLevel());
        if (c == null) return;
        c.moveTo(event.getX(), event.getY(), event.getZ(), event.getEntity().getYRot(), 0);
        c.finalizeSpawn(level, event.getDifficulty(), why, null);
        event.setSpawnCancelled(true);
        level.addFreshEntity(c);
    }

    /** Grade 2 and up only near a sorcerer who can take it, or far from where everyone starts. */
    public static boolean allowed(CurseType t, ServerLevel level, double x, double y, double z) {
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
