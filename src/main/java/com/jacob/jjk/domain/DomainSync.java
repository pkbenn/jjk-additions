package com.jacob.jjk.domain;

import com.jacob.jjk.network.DomainPayload;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Tells a player's HUD about domains: the one they're in, and their own domain / Simple Domain timers. */
public final class DomainSync {
    public static void send(ServerPlayer p) {
        if (p.connection == null) return;
        SorcererData d = Sorcery.data(p);
        long now = Domains.now(p);
        Domains.Active a = Domains.inside(p);
        PacketDistributor.sendToPlayer(p, new DomainPayload(
                a == null ? -1 : a.type.ordinal(),
                a == null ? 0 : a.left(),
                a == null ? 0f : a.barrier / a.barrierMax,
                a == null ? "" : a.ownerName,
                (int) Math.max(0, d.burnoutUntil - now),
                (int) Math.max(0, d.domainReadyAt - now),
                (int) Math.max(0, d.simpleReadyAt - now),
                SimpleDomain.active(p),
                // RCT: 0 not yet, 1 ready, 2 healing, 3 putting it out
                !d.rctAwakened ? 0 : com.jacob.jjk.sorcery.Rct.outputting(p) ? 3 : com.jacob.jjk.sorcery.Rct.active(p) ? 2 : 1));
    }

    private DomainSync() {}
}
