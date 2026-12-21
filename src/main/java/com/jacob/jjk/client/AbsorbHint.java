package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.fx.Orbs;
import com.jacob.jjk.innate.SpiritManipulation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.awt.Color;

/**
 * Cursed Spirit Manipulation: which curses can be absorbed right now. The server decides (weak enough, not too strong
 * for your grade, room to hold it) and marks them in what you sense; they get a gold outline, a slowly turning gold
 * ring over their heads, and, when you look at one in range, "[G] Absorb" under the crosshair.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class AbsorbHint {
    static final Color GOLD = new Color(255, 214, 80), GOLD_HOT = new Color(255, 244, 190);

    /** Called from the level render (after particles). */
    public static void render(PoseStack ps, Camera camera, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        var ids = SenseClient.absorbable();
        if (ids.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        float time = (mc.level.getGameTime() + pt) / 20f;
        for (int id : ids) {
            Entity e = mc.level.getEntity(id);
            if (e == null || !e.isAlive()) continue;
            Vec3 at = e.getPosition(pt).add(0, e.getBbHeight() + 0.45, 0);
            float pulse = 0.75f + 0.25f * (float) Math.sin(time * 6);
            float r = 0.32f + e.getBbWidth() * 0.15f;
            Orbs.ring(ps, cam, at, new Vec3(0, 1, 0), r, 0.035f, GOLD, 0.9f * pulse, time * 2.5f, 0);
            Orbs.ring(ps, cam, at.add(0, 0.12, 0), new Vec3(0, 1, 0), r * 0.6f, 0.025f, GOLD_HOT, 0.8f * pulse, -time * 4f, 0);
        }
    }

    /** The curse you're looking at, if it's one you could absorb and it's in range. */
    static Entity aimed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        Vec3 eye = mc.player.getEyePosition(), look = mc.player.getLookAngle();
        Entity best = null;
        double bestDot = Math.cos(Math.toRadians(7));
        for (int id : SenseClient.absorbable()) {
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye);
            double dist = to.length();
            if (dist > SpiritManipulation.ABSORB_RANGE + 0.5) continue;
            double dot = to.normalize().dot(look);
            if (dot > bestDot) {
                bestDot = dot;
                best = e;
            }
        }
        return best;
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.hideGui) return;
        Entity e = aimed();
        if (e == null) return;
        var g = event.getGuiGraphics();
        String key = ClientSetup.TECHNIQUE_KEYS[1].getTranslatedKeyMessage().getString().toUpperCase();
        g.drawCenteredString(mc.font, "[" + key + "] Absorb " + e.getDisplayName().getString(), g.guiWidth() / 2, g.guiHeight() / 2 + 36, 0xFFFFE45C);   // (below the target's health readout)
    }

    private AbsorbHint() {}
}
