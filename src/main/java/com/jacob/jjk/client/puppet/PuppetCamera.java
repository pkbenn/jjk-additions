package com.jacob.jjk.client.puppet;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.ClothWraithEntity;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.puppet.MechEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

/** Third person on a mount: the mech's camera pulls well back, so you see the machine and not just its shoulders; a curse's stays out of its body. */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class PuppetCamera {
    @SubscribeEvent
    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        var p = Minecraft.getInstance().player;
        if (p != null && p.getVehicle() instanceof MechEntity) event.setDistance(Math.max(event.getDistance(), 11f));
        // Looking up from a curse's back swings the camera down behind you, into its body: it comes closer instead, and stays above.
        double up = Math.sin(Math.toRadians(-event.getCamera().getXRot()));
        if (p != null && up > 0 && p.getVehicle() instanceof CurseEntity c && !(c instanceof ClothWraithEntity))
            event.setDistance((float) Math.min(event.getDistance(), Math.max(0.5, (p.getEyeY() - c.getBoundingBox().maxY - 0.15) / up)));
    }

    private PuppetCamera() {}
}
