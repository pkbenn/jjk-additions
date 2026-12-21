package com.jacob.jjk.client.qte;

import com.jacob.jjk.client.fx.CameraKick;
import com.jacob.jjk.network.ToolPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Dragon-Bone's perfect parry. When your guard takes a hit, a gold ring closes on the crosshair; left-click (while
 * still guarding) as it meets the inner ring. Drawn on the HUD rather than a screen so your guard never drops.
 * On a hit the ring shatters into shards, the verdict slams in, and a perfect parry glows gold at the screen edges.
 */
public final class ParryQte {
    public static final long CLOSE_MS = 380, PERFECT_MS = 60, GOOD_MS = 140, EXPIRE_MS = CLOSE_MS + GOOD_MS + 40, SHOW_MS = 700;
    private static final int SHARDS = 14;

    private static long openedAt = -1, resultAt = -1;
    private static int attackerId = -1, result = -1;
    private static float ringAtHit;
    private static final float[] shardAng = new float[SHARDS], shardSpd = new float[SHARDS];

    public static void open(int attacker) {
        long now = System.currentTimeMillis();
        if (openedAt >= 0 && result < 0 && now - openedAt < EXPIRE_MS) return;
        openedAt = now;
        attackerId = attacker;
        result = -1;
        resultAt = -1;
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(com.jacob.jjk.registry.ModSounds.QTE_CUE.get(), 0.8f, 1f);
        if (Boolean.getBoolean("jjk.qtelog")) System.out.println("JJKQTE parry-open " + now);  // dev only, for the automated test
    }

    public static boolean active() {
        return openedAt >= 0 && result < 0 && System.currentTimeMillis() - openedAt < EXPIRE_MS;
    }

    private static float ringRadius(long now) {
        float t = (now - openedAt) / (float) CLOSE_MS;
        return 10 + 46 * Math.max(0, 1 - t);
    }

    /** Left-click. Returns true if it answered a prompt (the click is then swallowed). */
    public static boolean onClick() {
        if (!active()) return false;
        long now = System.currentTimeMillis();
        long dt = Math.abs(now - (openedAt + CLOSE_MS));
        int q = dt <= PERFECT_MS ? 2 : dt <= GOOD_MS ? 1 : 0;
        result = q;
        resultAt = now;
        ringAtHit = ringRadius(now);
        for (int i = 0; i < SHARDS; i++) {
            shardAng[i] = (float) (Math.PI * 2 * i / SHARDS + Math.random() * 0.35);
            shardSpd[i] = (float) (0.7 + Math.random() * 0.6);
        }
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.PARRY, attackerId, q));
        var p = Minecraft.getInstance().player;
        if (p != null && q == 2) p.playSound(com.jacob.jjk.registry.ModSounds.QTE_PERFECT.get(), 0.9f, 1.1f);
        if (q == 2) CameraKick.kick(0.06f, 240);   // instant, before the server echoes back
        return true;
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        if (openedAt >= 0 && result < 0 && now - openedAt >= EXPIRE_MS) openedAt = -1;   // let it pass: a plain block
        if (resultAt >= 0 && now - resultAt > SHOW_MS) {
            openedAt = -1;
            resultAt = -1;
            result = -1;
        }
    }

    public static void render(GuiGraphics g, int cx, int cy) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (active()) {
            float r = ringRadius(now);
            boolean inWindow = Math.abs(now - (openedAt + CLOSE_MS)) <= GOOD_MS;
            ring(g, cx, cy, 10, inWindow ? 0xFFFFF0B0 : 0xFFFFB040, 2);
            if (r > 10.5f || inWindow) ring(g, cx, cy, r, inWindow ? 0xFFFFFFFF : 0xDDFFC860, 1);
            if (inWindow) g.drawCenteredString(mc.font, "PARRY", cx, cy - 26, 0xFFFFD070);
            return;
        }
        if (resultAt < 0) return;
        float t = (now - resultAt) / (float) SHOW_MS;      // 0..1 over the whole result
        float fade = 1 - t;
        int alpha = Math.max(16, (int) (255 * fade));

        if (result == 2) edgeGlow(g, Math.max(0, 1 - t * 2.6f));

        if (result > 0) {
            // the ring shatters: gold shards fly outward and fall away
            float ts = Math.min(1, t * 1.6f);
            int col = result == 2 ? 0xFFD060 : 0xF0E0B0;
            for (int i = 0; i < SHARDS; i++) {
                float d = ringAtHit + 70 * ts * shardSpd[i] * (result == 2 ? 1 : 0.6f);
                float x = cx + Mth.cos(shardAng[i]) * d, y = cy + Mth.sin(shardAng[i]) * d + 30 * ts * ts;
                int len = result == 2 ? 4 : 3;
                int a = Math.max(0, (int) (255 * (1 - ts))) << 24;
                float dx = Mth.cos(shardAng[i]) * len, dy = Mth.sin(shardAng[i]) * len;
                for (int k = 0; k <= len; k++) g.fill((int) (x + dx * k / len), (int) (y + dy * k / len), (int) (x + dx * k / len) + 2, (int) (y + dy * k / len) + 2, a | col);
            }
            // an expanding shock ring
            if (t < 0.4f) ring(g, cx, cy, ringAtHit + 90 * (t / 0.4f), ((int) (200 * (1 - t / 0.4f)) << 24) | 0xFFE6A0, 1);
        } else {
            // mistimed: the ring drops and dims
            ring(g, cx, cy + 20 * t, ringAtHit, (alpha / 2 << 24) | 0x808080, 1);
        }

        // the verdict slams in big, then settles
        String txt = result == 2 ? "PERFECT PARRY" : result == 1 ? "PARRY" : "MISTIMED";
        int col = result == 2 ? 0xFFD060 : result == 1 ? 0xFFF0D0 : 0x909090;
        float slam = Math.min(1, (now - resultAt) / 110f);
        float settle = result == 2 ? 1.9f : result == 1 ? 1.4f : 1.1f;
        float scale = settle + (result == 2 ? 1.6f : 0.8f) * (1 - slam) * (1 - slam);
        float jitter = result == 2 && slam >= 1 && t < 0.35f ? (float) Math.sin(now * 0.12) * 1.5f * (1 - t / 0.35f) : 0;
        g.pose().pushPose();
        g.pose().translate(cx + jitter, cy - 36, 0);
        g.pose().scale(scale, scale, 1);
        if (result == 2) g.drawCenteredString(mc.font, txt, 1, 1, (alpha / 2 << 24) | 0x7A3A00);   // drop shadow in amber
        g.drawCenteredString(mc.font, txt, 0, 0, (alpha << 24) | col);
        g.pose().popPose();
    }

    /** A gold glow creeping in from the screen edges: impact without covering the middle of the view. */
    private static void edgeGlow(GuiGraphics g, float k) {
        if (k <= 0) return;
        int w = g.guiWidth(), h = g.guiHeight();
        int band = 46, a = (int) (150 * k);
        g.fillGradient(0, 0, w, band, (a << 24) | 0xFFB030, 0x00FFB030);
        g.fillGradient(0, h - band, w, h, 0x00FFB030, (a << 24) | 0xFFB030);
        for (int x = 0; x < band; x += 2) {
            int ca = (int) (a * (1 - x / (float) band));
            if (ca <= 0) continue;
            g.fill(x, 0, x + 2, h, (ca << 24) | 0xFFB030);
            g.fill(w - x - 2, 0, w - x, h, (ca << 24) | 0xFFB030);
        }
    }

    private static void ring(GuiGraphics g, float cx, float cy, float r, int color, int thick) {
        int segs = Math.max(48, (int) (r * 1.6f));
        for (int i = 0; i < segs; i++) {
            double ang = Math.PI * 2 * i / segs;
            int x = Math.round(cx + (float) Math.cos(ang) * r), y = Math.round(cy + (float) Math.sin(ang) * r);
            g.fill(x, y, x + thick, y + thick, color);
        }
    }

    public static void clear() {
        openedAt = resultAt = -1;
        result = -1;
    }

    private ParryQte() {}
}
