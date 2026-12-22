package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** JJK Additions: scenery that isn't there. Coffin boards, gravestones and falling bones are block displays, never blocks. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Props {
    static final String TAG = "jjk_prop";

    /** Shows a block-shaped piece of the given size, its base centred on at, for a while. */
    public static Entity show(ServerLevel sl, BlockState state, Vec3 at, float w, float h, float d, int ticks) {
        CompoundTag t = new CompoundTag(), tr = new CompoundTag();
        t.putString("id", "minecraft:block_display");
        t.put("block_state", NbtUtils.writeBlockState(state));
        tr.put("translation", floats(-w / 2, 0, -d / 2));
        tr.put("scale", floats(w, h, d));
        tr.put("left_rotation", floats(0, 0, 0, 1));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        t.put("transformation", tr);
        t.putInt("teleport_duration", 2);
        Entity e = EntityType.loadEntityRecursive(t, sl, x -> {
            x.moveTo(at.x, at.y, at.z, 0, 0);
            return x;
        });
        if (e == null) return null;
        e.addTag(TAG);
        sl.addFreshEntity(e);
        CurseTasks.later(sl, ticks, e::discard);
        return e;
    }

    /** Drops a piece onto a spot over some ticks, then runs land. */
    public static void drop(ServerLevel sl, BlockState state, Vec3 at, double from, float w, float h, float d, int ticks, Runnable land) {
        Entity e = show(sl, state, at.add(0, from, 0), w, h, d, ticks + 30);
        for (int i = 1; i <= ticks; i++) {
            double k = i / (double) ticks, y = at.y + from * (1 - k * k);
            CurseTasks.later(sl, i, () -> {
                if (e != null && !e.isRemoved()) e.teleportTo(at.x, y, at.z);
            });
        }
        CurseTasks.later(sl, ticks, land);
    }

    static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) l.add(FloatTag.valueOf(f));
        return l;
    }

    /** One left over from a server that stopped mid-fight. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().getTags().contains(TAG)) event.setCanceled(true);
    }

    private Props() {}
}
