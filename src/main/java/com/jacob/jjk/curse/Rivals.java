package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** JJK Additions: when a rival sorcerer comes. Each player has a clock of their own that only runs while they play; it survives death and logging out. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Rivals {
    static final String LEFT = "jjk_rival_ticks";

    /** Play time until the next one, in ticks. */
    public static int interval(RandomSource r) {
        double lo = CurseNumbers.get("rival.minMinutes"), hi = Math.max(lo, CurseNumbers.get("rival.maxMinutes"));
        return (int) Math.max(20, (lo + (hi - lo) * r.nextDouble()) * 1200);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) return;
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) clock(p, 20);
    }

    /** Some play time goes by for a player. Returns the rival it brought, or null. */
    public static RivalSorcererEntity clock(ServerPlayer p, int ticks) {
        if (CurseNumbers.get("rival.maxMinutes") <= 0 || !Kenjaku.atRisk(p)) return null;
        CompoundTag all = p.getPersistentData(), kept = all.getCompound(Player.PERSISTED_NBT_TAG);
        int left = (kept.contains(LEFT) ? kept.getInt(LEFT) : interval(p.getRandom())) - ticks;
        RivalSorcererEntity came = null;
        if (left <= 0) {
            came = come(p);
            left = came == null ? 1200 : interval(p.getRandom());   // no room, or a boss about: try again in a minute
        }
        kept.putInt(LEFT, left);
        all.put(Player.PERSISTED_NBT_TAG, kept);
        return came;
    }

    public static RivalSorcererEntity come(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        if (sl.getDifficulty() == Difficulty.PEACEFUL || sl.dimension().location().getNamespace().equals(JJKMod.MODID) || WildBosses.anyNear(sl, p)) return null;
        if (!(WildBosses.appear(sl, p, CurseType.RIVAL_SORCERER, 16) instanceof RivalSorcererEntity r)) return null;
        r.setPersistenceRequired();
        r.greet(p);
        return r;
    }

    private Rivals() {}
}
