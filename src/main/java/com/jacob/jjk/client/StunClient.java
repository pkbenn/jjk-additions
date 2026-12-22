package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** The stunned player's side: no movement or clicks, a dazed sway, and stars swimming round the crosshair. */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class StunClient {
    public static boolean stunned() {
        var p = Minecraft.getInstance().player;
        return p != null && p.hasEffect(ModEffects.STUNNED);
    }

    /** JJK Additions: controls turned around by the Kunekune. */
    @SubscribeEvent
    public static void onReversed(MovementInputUpdateEvent event) {
        if (!event.getEntity().hasEffect(ModEffects.REVERSED)) return;
        event.getInput().forwardImpulse *= -1;
        event.getInput().leftImpulse *= -1;
    }

    @SubscribeEvent
    public static void onMove(MovementInputUpdateEvent event) {
        if (!event.getEntity().hasEffect(ModEffects.STUNNED)) return;
        var in = event.getInput();
        in.forwardImpulse = 0;
        in.leftImpulse = 0;
        in.up = in.down = in.left = in.right = false;
        in.jumping = false;
        in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (!stunned()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    /** A slow woozy roll while dazed. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        MobEffectInstance fx = p.getEffect(ModEffects.STUNNED);
        if (fx == null) return;
        float t = (float) (p.tickCount + event.getPartialTick());
        float fade = Mth.clamp(fx.getDuration() / 10f, 0, 1);
        event.setRoll(event.getRoll() + Mth.sin(t * 0.21f) * 3.5f * fade);
        event.setPitch(event.getPitch() + Mth.sin(t * 0.13f) * 1.2f * fade);
    }

    public static void render(GuiGraphics g, int cx, int cy, float pt) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null) return;
        MobEffectInstance fx = p.getEffect(ModEffects.STUNNED);
        if (fx == null) return;
        float t = p.tickCount + pt;
        int w = g.guiWidth(), h = g.guiHeight();
        int a = (int) (70 + 30 * Mth.sin(t * 0.3f));
        g.fillGradient(0, 0, w, 50, (a << 24) | 0x302810, 0x00302810);
        g.fillGradient(0, h - 50, w, h, 0x00302810, (a << 24) | 0x302810);
        for (int k = 0; k < 3; k++) {   // three stars orbiting the crosshair
            double ang = t * 0.18 + k * Math.PI * 2 / 3;
            int x = cx + (int) (Math.cos(ang) * 22), y = cy - 6 + (int) (Math.sin(ang) * 9);
            star(g, x, y, k == 0 ? 0xFFFFF0A0 : 0xFFFFD050);
        }
        g.drawCenteredString(mc.font, String.format("STUNNED  %.1fs", fx.getDuration() / 20f), cx, cy + 24, 0xFFFFE070);
    }

    private static void star(GuiGraphics g, int x, int y, int c) {
        g.fill(x - 1, y - 3, x + 1, y + 3, c);
        g.fill(x - 3, y - 1, x + 3, y + 1, c);
        g.fill(x - 2, y - 2, x + 2, y + 2, c);
    }

    private StunClient() {}
}
