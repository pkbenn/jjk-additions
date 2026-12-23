package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** JJK Additions: when a rival sorcerer comes. Never promised: a small chance each minute for whoever is outdoors in the Overworld. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Rivals {
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 1200 != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers())
            if (Kenjaku.atRisk(p) && Surprise.due(p) && p.getRandom().nextDouble() < CurseNumbers.get("rival.chancePerMinute")) come(p);
    }

    /** Out in the open in the Overworld (under a tree counts, a cave or a house doesn't). */
    public static boolean outdoors(Entity e) {
        return e.level().dimension() == Level.OVERWORLD && e.level().getBrightness(LightLayer.SKY, BlockPos.containing(e.getEyePosition())) >= 10;
    }

    public static RivalSorcererEntity come(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        if (sl.getDifficulty() == Difficulty.PEACEFUL || !outdoors(p) || WildBosses.anyNear(sl, p)) return null;
        if (!(WildBosses.appear(sl, p, CurseType.RIVAL_SORCERER, 16) instanceof RivalSorcererEntity r)) return null;
        if (!outdoors(r)) {   // (it found a cave below)
            r.discard();
            return null;
        }
        r.setPersistenceRequired();
        r.greet(p);
        Surprise.came(p);
        return r;
    }

    private Rivals() {}
}
