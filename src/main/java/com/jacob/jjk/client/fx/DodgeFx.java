package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The dodge: a scuff of dust where you left, a fading afterimage, and a small cooldown arc under the crosshair. */
public final class DodgeFx {
    private DodgeFx() {}

    /** Local player's cooldown, as the client knows it (game time). */
    private static long readyAt, startedAt, perfectAt = -100;

    public static boolean ready() {
        var lvl = Minecraft.getInstance().level;
        return lvl == null || lvl.getGameTime() >= readyAt;
    }

    static void handle(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param, Entity e) {
        if (e == null) return;
        long now = level.getGameTime();
        boolean self = e == Minecraft.getInstance().player;
        Vec3 feet = e.position();
        if (type == FxType.DODGE) {
            if (self) { startedAt = now; readyAt = now + (long) param; }
            // dust kicked back the way you came from
            for (int i = 0; i < 10; i++) {
                double a = level.random.nextDouble() * Math.PI * 2, r = 0.2 + level.random.nextDouble() * 0.35;
                level.addParticle(ParticleTypes.POOF, feet.x + Math.cos(a) * r, feet.y + 0.05, feet.z + Math.sin(a) * r,
                        -dir.x * 0.06 + Math.cos(a) * 0.02, 0.02 + level.random.nextDouble() * 0.03, -dir.z * 0.06 + Math.sin(a) * 0.02);
            }
            if (e instanceof AbstractClientPlayer p) {
                float yaw = p.yBodyRot;
                Ghosts.spawn(p, feet, yaw, Ghosts.Pose.CURRENT, 0, 0xDCE6F0, 0.22f, 5);
            }
        } else {
            if (self) { readyAt = Math.min(readyAt, now + (long) param); perfectAt = now; }
            if (e instanceof AbstractClientPlayer p) {
                // the attack went through where you were a moment ago: a bright afterimage left behind
                Vec3 back = feet.subtract(p.getDeltaMovement().multiply(3, 0, 3));
                Ghosts.spawn(p, back, p.yBodyRot, Ghosts.Pose.CURRENT, 0, 0x9FE6FF, 0.6f, 12);
            }
            var c = new DustParticleOptions(new Vector3f(0.65f, 0.92f, 1f), 0.9f);
            for (int i = 0; i < 18; i++) {
                double a = i / 18.0 * Math.PI * 2;
                level.addParticle(c, feet.x + Math.cos(a) * 0.9, feet.y + 1.0, feet.z + Math.sin(a) * 0.9,
                        Math.cos(a) * 0.05, 0, Math.sin(a) * 0.05);
            }
        }
    }

    /** A thin arc under the crosshair while the dodge recharges; it flashes pale blue on a perfect dodge. */
    public static void renderHud(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator()) return;
        long now = mc.level.getGameTime();
        float pt = delta.getGameTimeDeltaPartialTick(false);
        boolean flashing = now - perfectAt < 8;
        if (now >= readyAt && !flashing) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 + 9;
        int w = 18;
        float total = Math.max(1, readyAt - startedAt);
        float left = Mth.clamp((readyAt - now - pt) / total, 0, 1);
        int fill = Math.round(w * (1 - left));
        g.fill(cx - w / 2, cy, cx + w / 2, cy + 2, 0x60000000);
        int col = flashing ? 0xE09FE6FF : 0xC0E8E8E8;
        g.fill(cx - w / 2, cy, cx - w / 2 + (flashing ? w : fill), cy + 2, col);
    }
}
