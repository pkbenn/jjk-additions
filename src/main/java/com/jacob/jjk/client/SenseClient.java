package com.jacob.jjk.client;

import com.jacob.jjk.network.SensePayload;
import com.jacob.jjk.sorcery.CeSense;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Client side of cursed energy sensing: what the server says this player feels. Sensed entities are outlined through
 * walls in the colour of what they are; a container holding a Sukuna Finger gets a finger hovering over it, outlined too.
 */
public final class SenseClient {
    static final Map<Integer, Integer> KINDS = new HashMap<>();
    static long[] blocks = new long[0];

    public static final int[] COLOURS = {
            0xC23CFF,   // a curse
            0x4FA8FF,   // a sorcerer
            0xFFD24A,   // a cursed object
            0xE0182E,   // a Sukuna Finger
            0x3CF0A0,   // a player's summon (released curse, shikigami, puppet)
            0xFFE45C,   // a curse you could absorb right now (Cursed Spirit Manipulation)
    };

    /** Ids of the curses this player could absorb right now (the server decides). */
    public static java.util.Set<Integer> absorbable() {
        java.util.Set<Integer> out = new java.util.HashSet<>();
        KINDS.forEach((id, k) -> {
            if (k == com.jacob.jjk.sorcery.CeSense.ABSORBABLE) out.add(id);
        });
        return out;
    }

    public static void update(SensePayload p) {
        KINDS.clear();
        for (int i = 0; i < p.ids().length; i++) KINDS.put(p.ids()[i], p.kinds()[i]);
        
        blocks = p.blocks();
        syncMarkers();
    }

    public static void clear() {
        KINDS.clear();
        blocks = new long[0];
        MARKERS.clear();
        markerLevel = null;
    }

    /** Is this entity outlined because it's sensed? */
    public static boolean sees(Entity e) {
        var mc = Minecraft.getInstance();
        return e != mc.player && (KINDS.containsKey(e.getId()) || isMarker(e));
    }

    /** Outline colour for a sensed entity, or -1. */
    public static int colour(Entity e) {
        if (isMarker(e)) return COLOURS[CeSense.FINGER];
        Integer k = KINDS.get(e.getId());
        return k == null ? -1 : COLOURS[Math.max(0, Math.min(COLOURS.length - 1, k))];
    }

    /**
     * A container holding a Sukuna Finger: a finger hovering over it, client-side only, outlined through walls like
     * everything else that's sensed.
     */
    static final Map<Long, Entity> MARKERS = new HashMap<>();
    static net.minecraft.client.multiplayer.ClientLevel markerLevel;
    static int nextMarkerId = -7_000_000;

    static void syncMarkers() {
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level != markerLevel) {   // a new world or dimension: the old markers went with the old level
            MARKERS.clear();
            markerLevel = level;
        }
        if (level == null) return;
        java.util.Set<Long> want = new java.util.HashSet<>();
        for (long l : blocks) want.add(l);
        MARKERS.entrySet().removeIf(en -> {
            if (want.contains(en.getKey())) return false;
            level.removeEntity(en.getValue().getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
        for (long l : want) {
            if (MARKERS.containsKey(l)) continue;
            var d = new net.minecraft.world.entity.Display.ItemDisplay(net.minecraft.world.entity.EntityType.ITEM_DISPLAY, level);
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("item", new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.SUKUNA_FINGER.get())
                    .save(level.registryAccess()));
            tag.putString("billboard", "vertical");
            d.load(tag);
            d.setId(nextMarkerId--);
            BlockPos bp = BlockPos.of(l);
            d.setPos(bp.getX() + 0.5, bp.getY() + 1.15, bp.getZ() + 0.5);
            level.addEntity(d);
            MARKERS.put(l, d);
        }
    }

    static boolean isMarker(Entity e) {
        return e.getId() <= -7_000_000 && MARKERS.containsValue(e);
    }

    private SenseClient() {}
}
