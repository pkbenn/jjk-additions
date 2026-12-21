package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.network.ToolPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A cursed weapon swung at nothing: tell the server so the combo cut still plays (hits it sees for itself). */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class SwingClient {
    @SubscribeEvent
    public static void onSwingAir(PlayerInteractEvent.LeftClickEmpty event) {
        if (com.jacob.jjk.tool.ToolSwings.isWeapon(event.getItemStack()))
            PacketDistributor.sendToServer(new ToolPayload(ToolPayload.SWING, 0, 0));
    }

    private SwingClient() {}
}
