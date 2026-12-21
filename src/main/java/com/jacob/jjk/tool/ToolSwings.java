package com.jacob.jjk.tool;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Melee combos for the cursed weapons. Each swing (a hit, or a swing at the air the client reports) plays the next
 * cut in that weapon's three-hit chain; pause for a second and the chain starts over.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class ToolSwings {
    /** Ticks a chain stays open between swings, and the fewest ticks between two swing animations. */
    public static final int COMBO_WINDOW = 24, MIN_GAP = 5;

    private record State(long time, int step) {}

    private static final Map<UUID, State> LAST = new HashMap<>();

    /** The first animation of the held weapon's combo and how many cuts it has, or null for anything else. */
    static int[] family(ItemStack held) {
        if (held.is(ModItems.SPLIT_SOUL_KATANA.get()) || held.is(ModItems.YUTA_KATANA.get()) || held.is(ModItems.NANAMI_BLADE.get())
                || held.is(ModItems.MIWA_KATANA.get()) || held.is(ModItems.KUSAKABE_KATANA.get())) return new int[]{AnimIds.BLADE, 3};
        if (held.is(ModItems.SLAUGHTER_DEMON.get())) return new int[]{AnimIds.DAGGER, 3};
        if (held.is(ModItems.PLAYFUL_CLOUD.get()) || held.is(ModItems.KASHIMO_STAFF.get())) return new int[]{AnimIds.STAFF, 3};
        if (held.is(ModItems.DRAGON_BONE.get()) || held.is(ModItems.MEIMEI_AXE.get()) || held.is(ModItems.EXECUTIONER_SWORD.get())) return new int[]{AnimIds.HEAVY, 3};
        if (held.is(ModItems.INVERTED_SPEAR.get())) return new int[]{AnimIds.SPEAR, 3};
        if (held.is(ModItems.NOBARA_HAMMER.get())) return new int[]{AnimIds.HAMMER, 2};
        if (held.is(ModItems.BLACK_ROPE.get())) return new int[]{AnimIds.ROPE, 1};
        return null;
    }

    public static boolean isWeapon(ItemStack held) {
        return family(held) != null;
    }

    /** Play the next cut. Returns the animation played, or -1. */
    public static int swing(ServerPlayer p) {
        return swingAt(p, p.level().getGameTime());
    }

    public static int swingAt(ServerPlayer p, long now) {
        int[] fam = family(p.getMainHandItem());
        if (fam == null || p.isUsingItem()) return -1;
        State s = LAST.get(p.getUUID());
        if (s != null && now - s.time < MIN_GAP) return -1;
        int step = s != null && now - s.time <= COMBO_WINDOW ? (s.step + 1) % fam[1] : 0;
        LAST.put(p.getUUID(), new State(now, step));
        Fx.on(p, FxType.CAST_ANIM, fam[0] + step);
        boolean heavy = fam[0] == AnimIds.STAFF || fam[0] == AnimIds.HEAVY || fam[0] == AnimIds.HAMMER;
        p.level().playSound(null, p.getX(), p.getY() + 1, p.getZ(),
                (heavy ? com.jacob.jjk.registry.ModSounds.SWING_HEAVY : com.jacob.jjk.registry.ModSounds.SWING_LIGHT).get(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, (heavy ? 0.9f : 1.0f) + step * 0.06f + p.getRandom().nextFloat() * 0.08f);
        return fam[0] + step;
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) swing(p);
    }

    public static void prune(long now) {
        LAST.values().removeIf(s -> s.time() < now - 1200);
    }

    public static void clear() {
        LAST.clear();
    }

    private ToolSwings() {}
}
