package com.jacob.jjk.shadows;

import com.jacob.jjk.JJKMod;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Upkeep every tick; and whenever the summoner leaves, dies or changes dimension, the shadows close. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class ShadowEvents {
    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        TenShadows.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) TenShadows.clear(p, null, true);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) TenShadows.clear(p, "You left the ritual. It's over.", true);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) TenShadows.clear(p, "The ritual failed.", true);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        TenShadows.clearAll();
    }

    private ShadowEvents() {}

    /** Right-click someone hanging from their Nue (empty hand) to grab on too. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void grabNue(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || !event.getEntity().getMainHandItem().isEmpty()) return;
        if (event.getTarget() instanceof net.minecraft.world.entity.player.Player held && held.getVehicle() instanceof NueEntity nue) {
            if (nue.grabOn(event.getEntity())) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            }
        }
    }
}
