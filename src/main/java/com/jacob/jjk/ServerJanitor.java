package com.jacob.jjk;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Long-running servers: every five minutes, drop the short-lived bookkeeping that has expired (who was swapped or
 * struck when, combo timers...), so it can't build up over days of uptime.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class ServerJanitor {
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        if (now % 6000 != 0) return;
        com.jacob.jjk.innate.BoogieWoogie.prune(now);
        com.jacob.jjk.domain.Domains.prune(now);
        com.jacob.jjk.domain.DomainEffects.prune(now);
        com.jacob.jjk.tool.ToolSwings.prune(now);
        com.jacob.jjk.sorcery.HitReactions.prune(now);
    }

    private ServerJanitor() {}
}
