package com.jacob.jjk.innate;

import com.jacob.jjk.JJKMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** World-level upkeep for the innate techniques (mobs told to run keep running). */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class InnateEvents {
    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        CursedSpeech.tickWorld(event.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        CursedSpeech.clear();
        BoogieWoogie.clear();
        SpiritManipulation.clear();
        ProjectionSorcery.clear();
        com.jacob.jjk.tool.BatchFour.clear();
        com.jacob.jjk.sorcery.Dodge.clear();
    }

    /** Logging out, dying or changing dimension: every released curse sinks back into its master. */
    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        com.jacob.jjk.sorcery.CeSense.forget(event.getEntity().getUUID());
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) SpiritManipulation.recallAll(p, false);
    }

    @SubscribeEvent
    public static void onDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) SpiritManipulation.recallAll(p, false);
    }

    @SubscribeEvent
    public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) SpiritManipulation.recallAll(p, true);
    }

    /** Projection Sorcery's frame-touch rides on an ordinary hit. */
    @SubscribeEvent
    public static void onHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof net.minecraft.server.level.ServerPlayer p && event.getSource().getEntity() == p
                && Sorcery_innate(p) == com.jacob.jjk.sorcery.Innate.PROJECTION_SORCERY)
            ProjectionSorcery.onMelee(p, event.getEntity());
    }

    static com.jacob.jjk.sorcery.Innate Sorcery_innate(net.minecraft.server.level.ServerPlayer p) {
        return com.jacob.jjk.sorcery.Sorcery.data(p).innate;
    }

    private InnateEvents() {}
}
