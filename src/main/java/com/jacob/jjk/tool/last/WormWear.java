package com.jacob.jjk.tool.last;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.network.FxPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Who has the Inventory Curse coiled around them. Carrying it anywhere in your inventory is enough (sneak + use tucks it
 * away out of sight); everyone nearby is told, and anyone who comes into view later is told when they start tracking you.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class WormWear {
    private static final Set<UUID> WEARING = new HashSet<>();

    public static boolean wears(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.getItem() instanceof InventoryCurseItem && !InventoryCurseItem.tucked(s)) return true;
        }
        return false;
    }

    static FxPayload payload(ServerPlayer p, boolean on) {
        return new FxPayload(FxType.WORM_WEAR.ordinal(), p.getX(), p.getY(), p.getZ(), 0, 0, 0, on ? 1 : 0, p.getId());
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        boolean now = wears(p) && !p.isSpectator();
        boolean was = WEARING.contains(p.getUUID());
        if (now == was) return;
        if (now) WEARING.add(p.getUUID()); else WEARING.remove(p.getUUID());
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload(p, now));
    }

    /** Someone new sees you: tell them about the worm. */
    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && WEARING.contains(target.getUUID()) && event.getEntity() instanceof ServerPlayer viewer)
            PacketDistributor.sendToPlayer(viewer, payload(target, true));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        WEARING.remove(event.getEntity().getUUID());
    }

    /** After a respawn or a dimension change the client forgets: resend on the next check. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        WEARING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        WEARING.remove(event.getEntity().getUUID());
    }

    private WormWear() {}
}
