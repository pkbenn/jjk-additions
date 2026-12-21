package com.jacob.jjk.client.qte;

import com.jacob.jjk.client.fx.ClientFx;
import com.jacob.jjk.network.ToolPayload;
import com.jacob.jjk.tool.NanamiBladeItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Nanami's Ratio technique as a quick-time event. The target is divided into ten; a marker sweeps along it and you
 * strike (click or Space) when it crosses the 7:3 point. Dead on = 3x damage, close = 1.8x, otherwise a plain hit.
 */
public class RatioScreen extends Screen {
    public static final float POINT = 0.7f, PERFECT = 0.035f, GOOD = 0.10f;
    private static final long DURATION_MS = 2600, SWEEP_MS = 850;

    private final Entity target;
    private final long start = System.currentTimeMillis();
    private int result = -1;
    private long resultAt;

    public RatioScreen(Entity target) {
        super(Component.literal("Ratio"));
        this.target = target;
    }

    /** Opened from the blade's right-click: finds what you're looking at within reach. */
    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 end = eye.add(mc.player.getLookAngle().scale(NanamiBladeItem.REACH));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(mc.player, eye, end, mc.player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator(), NanamiBladeItem.REACH * NanamiBladeItem.REACH);
        if (hit == null) {
            mc.player.displayClientMessage(Component.literal("Ratio: no target in reach."), true);
            return;
        }
        mc.setScreen(new RatioScreen(hit.getEntity()));
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.RATIO_AIM, hit.getEntity().getId(), 0));
    }

    @Override
    public void onClose() {
        if (result < 0) PacketDistributor.sendToServer(new ToolPayload(ToolPayload.RATIO_AIM, -1, 0));   // backed out: lower the blade
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // no blur: keep the target in view
    }

    private float marker() {
        long t = System.currentTimeMillis() - start;
        double phase = (t % (SWEEP_MS * 2)) / (double) SWEEP_MS;
        return (float) (phase < 1 ? phase : 2 - phase);
    }

    @Override
    public void tick() {
        if (result < 0) {
            if (target.isAlive()) ClientFx.ratioMarks(target);
            if (!target.isAlive() || System.currentTimeMillis() - start > DURATION_MS) strike(0);
        } else if (System.currentTimeMillis() - resultAt > 350) {
            onClose();
        }
    }

    /** quality: 0 = missed, 1 = close, 2 = exactly on the 7:3 point. */
    private void strike(int quality) {
        if (result >= 0) return;
        result = quality;
        resultAt = System.currentTimeMillis();
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.RATIO, target.getId(), quality));
        if (minecraft != null && minecraft.player != null) {
            minecraft.player.playSound(quality == 2 ? com.jacob.jjk.registry.ModSounds.QTE_PERFECT.get() : quality == 1 ? com.jacob.jjk.registry.ModSounds.QTE_GOOD.get() : com.jacob.jjk.registry.ModSounds.QTE_MISS.get(), 0.7f, 1f);
        }
    }

    private void strikeNow() {
        float d = Math.abs(marker() - POINT);
        strike(d <= PERFECT ? 2 : d <= GOOD ? 1 : 0);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            strikeNow();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        strikeNow();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        int w = 240, h = 16;
        int x0 = (width - w) / 2, y0 = (int) (height * 0.70);
        g.fill(x0 - 6, y0 - 22, x0 + w + 6, y0 + h + 18, 0x99000000);
        g.drawCenteredString(font, result < 0 ? "RATIO  -  strike the 7:3 point  (click / Space)" : "", width / 2, y0 - 16, 0xFFE8D8B0);
        g.fill(x0, y0, x0 + w, y0 + h, 0xFF2A2A30);
        int gz0 = x0 + (int) (w * (POINT - GOOD)), gz1 = x0 + (int) (w * (POINT + GOOD));
        g.fill(gz0, y0, gz1, y0 + h, 0xFF6B5418);
        int pz0 = x0 + (int) (w * (POINT - PERFECT)), pz1 = x0 + (int) (w * (POINT + PERFECT));
        g.fill(pz0, y0, pz1, y0 + h, 0xFFFFC94D);
        for (int k = 1; k < 10; k++) {  // tenths
            int x = x0 + w * k / 10;
            g.fill(x, y0 - (k == 7 ? 4 : 2), x + 1, y0 + h + (k == 7 ? 4 : 2), k == 7 ? 0xFFFFE9A0 : 0xFF8A8A96);
        }
        g.drawCenteredString(font, "7:3", x0 + (int) (w * POINT), y0 + h + 5, 0xFFFFC94D);
        float m = marker();
        int mx = x0 + (int) (w * Mth.clamp(m, 0, 1));
        if (result < 0) g.fill(mx - 1, y0 - 5, mx + 2, y0 + h + 5, 0xFFFFFFFF);
        if (result >= 0) {
            String txt = result == 2 ? "7 : 3" : result == 1 ? "CLOSE" : "MISSED";
            int col = result == 2 ? 0xFFFFC94D : result == 1 ? 0xFFFFFFFF : 0xFF888888;
            g.pose().pushPose();
            g.pose().translate(width / 2f, y0 - 40, 0);
            g.pose().scale(2.5f, 2.5f, 1);
            g.drawCenteredString(font, txt, 0, 0, col);
            g.pose().popPose();
        }
    }
}
