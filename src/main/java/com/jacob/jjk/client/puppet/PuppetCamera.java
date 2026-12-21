package com.jacob.jjk.client.puppet;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.puppet.MechEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

/** Piloting the mech in third person: the camera pulls well back, so you see the machine and not just its shoulders. */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class PuppetCamera {
    @SubscribeEvent
    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        var p = Minecraft.getInstance().player;
        if (p != null && p.getVehicle() instanceof MechEntity) event.setDistance(Math.max(event.getDistance(), 11f));
    }

    private PuppetCamera() {}
}
