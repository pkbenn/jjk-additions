package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * JJK Additions: one limit on whatever comes looking for a player by surprise, shared with our other mods (company
 * incidents, faction scouts). Each of them reads and writes the same number on the player: the Overworld game time of
 * the last one. Curses that spawn like any other mob don't count, and neither does anything a player calls.
 */
public final class Surprise {
    static final String LAST = "slap_last_surprise";

    /** Long enough since the last one? (A time in the future is from another world: ignored.) */
    public static boolean due(Player p) {
        long ago = now(p) - p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(LAST);
        return !p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).contains(LAST) || ago < 0 || ago >= CurseNumbers.get("wild.surpriseMinutes") * 1200;
    }

    public static <T extends Player> List<T> due(List<T> players) {
        return players.stream().filter(Surprise::due).toList();
    }

    /** One has just turned up for them. */
    public static void came(Player p) {
        CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putLong(LAST, now(p));
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);   // (it survives death)
    }

    private static long now(Player p) {
        return p.getServer().overworld().getGameTime();
    }

    private Surprise() {}
}
