package com.jacob.jjk.client.last;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.ClientData;
import com.jacob.jjk.tool.last.BroomEntity;
import com.jacob.jjk.tool.last.GojoBlindfoldItem;
import com.jacob.jjk.tool.last.VeilEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Client side of the last five: the blindfold's sight (or blindness), being inside a veil, and broom flight. */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class LastClient {
    static boolean blindfolded() {
        var p = Minecraft.getInstance().player;
        return p != null && GojoBlindfoldItem.wearing(p);
    }

    /** The veil the camera is inside, if any. */
    static VeilEntity veilAround() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        for (VeilEntity v : mc.level.getEntitiesOfClass(VeilEntity.class, mc.player.getBoundingBox().inflate(VeilEntity.RADIUS + 2))) {
            if (v.age() >= VeilEntity.FALL && mc.gameRenderer.getMainCamera().getPosition().distanceTo(v.position()) < v.radius()) return v;
        }
        return null;
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (blindfolded() && !ClientData.sixEyes) {   // an ordinary person in a blindfold sees almost nothing
            event.setNearPlaneDistance(0f);
            event.setFarPlaneDistance(3.5f);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (blindfolded() && !ClientData.sixEyes) {
            event.setRed(0.02f);
            event.setGreen(0.02f);
            event.setBlue(0.03f);
            return;
        }
        if (veilAround() != null) {   // under the veil the sky goes dark
            event.setRed(event.getRed() * 0.25f);
            event.setGreen(event.getGreen() * 0.22f);
            event.setBlue(event.getBlue() * 0.35f);
        }
    }

    public static void init() {
        BroomEntity.clientHasEnergy = () -> ClientData.energy > 0.5f;
    }

    private LastClient() {}
}
