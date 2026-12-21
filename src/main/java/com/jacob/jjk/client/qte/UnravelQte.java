package com.jacob.jjk.client.qte;

import com.jacob.jjk.client.fx.CameraKick;
import com.jacob.jjk.network.ToolPayload;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Black Rope's Unravel. A curse is winding up an ability at you: a ring of black thread closes on the crosshair,
 * timed to land just before the ability fires. Left-click as it closes to tear the technique apart.
 * Perfect: the curse loses its abilities for 6s and the snapped technique backlashes on it. Good: 3s.
 */
public final class UnravelQte {
    public static final long PERFECT_MS = 70, GOOD_MS = 150, SHOW_MS = 650;
    private static final int THREADS = 16;

    private static long openedAt = -1, closeMs, resultAt = -1;
    private static int curseId = -1, result = -1;
    private static final float[] threadAng = new float[THREADS], threadLen = new float[THREADS];

    /** windupTicks: how long until the ability lands. The ring closes 3 ticks before that, so the answer arrives in time. */
    public static void open(int curse, int windupTicks) {
        long now = System.currentTimeMillis();
        if (active()) return;
        openedAt = now;
        closeMs = Math.max(150, (windupTicks - 3) * 50L);
        curseId = curse;
        result = -1;
        resultAt = -1;
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(ModSounds.QTE_CUE.get(), 0.8f, 0.8f);
        if (Boolean.getBoolean("jjk.qtelog")) System.out.println("JJKQTE unravel-open " + now + " close " + closeMs);
    }

    public static boolean active() {
        return openedAt >= 0 && result < 0 && System.currentTimeMillis() - openedAt < closeMs + GOOD_MS + 20;
    }

    public static boolean onClick() {
        if (!active()) return false;
        long now = System.currentTimeMillis();
        long dt = Math.abs(now - (openedAt + closeMs));
        int q = dt <= PERFECT_MS ? 2 : dt <= GOOD_MS ? 1 : 0;
        result = q;
        resultAt = now;
        for (int i = 0; i < THREADS; i++) {
            threadAng[i] = (float) (Math.PI * 2 * i / THREADS + Math.random() * 0.3);
            threadLen[i] = (float) (0.6 + Math.random() * 0.7);
        }
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.UNRAVEL, curseId, q));
        var p = Minecraft.getInstance().player;
        if (p != null && q == 2) p.playSound(ModSounds.QTE_PERFECT.get(), 0.9f, 0.8f);
        if (q == 2) CameraKick.kick(0.05f, 220);
        return true;
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        if (openedAt >= 0 && result < 0 && now - openedAt >= closeMs + GOOD_MS + 20) openedAt = -1;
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
            float t = (now - openedAt) / (float) closeMs;
            float r = 10 + 50 * Math.max(0, 1 - t);
            boolean inWindow = Math.abs(now - (openedAt + closeMs)) <= GOOD_MS;
            // the closing ring is a loop of thread: dashes that twist as it tightens
            int segs = 40;
            for (int i = 0; i < segs; i++) {
                if (i % 2 == 1) continue;
                double a = Math.PI * 2 * i / segs + t * 2.5;
                double a2 = a + Math.PI * 2 / segs;
                line(g, cx + Math.cos(a) * r, cy + Math.sin(a) * r, cx + Math.cos(a2) * r, cy + Math.sin(a2) * r, inWindow ? 0xFFFF4050 : 0xEE200810);
            }
            ring(g, cx, cy, 10, inWindow ? 0xFFFF6070 : 0xFF8A1020);
            if (inWindow) g.drawCenteredString(mc.font, "UNRAVEL", cx, cy - 28, 0xFFFF5060);
            return;
        }
        if (resultAt < 0) return;
        float t = (now - resultAt) / (float) SHOW_MS;
        int alpha = Math.max(16, (int) (255 * (1 - t)));
        if (result > 0) {
            // the ring snaps: thread ends whip outward
            float ts = Math.min(1, t * 1.8f);
            for (int i = 0; i < THREADS; i++) {
                float r0 = 10 + 50 * ts * threadLen[i], r1 = r0 + 10 + 8 * threadLen[i];
                float a = threadAng[i] + ts * 0.6f;
                int col = ((int) (220 * (1 - ts)) << 24) | (result == 2 ? 0xFF3040 : 0x401018);
                line(g, cx + Mth.cos(a) * r0, cy + Mth.sin(a) * r0, cx + Mth.cos(a + 0.25f) * r1, cy + Mth.sin(a + 0.25f) * r1, col);
            }
            if (result == 2 && t < 0.4f) {   // a crimson glow creeps in from the edges
                int w = g.guiWidth(), h = g.guiHeight(), a = (int) (120 * (1 - t / 0.4f));
                g.fillGradient(0, 0, w, 40, (a << 24) | 0x900010, 0x00900010);
                g.fillGradient(0, h - 40, w, h, 0x00900010, (a << 24) | 0x900010);
            }
        }
        String txt = result == 2 ? "UNRAVELED" : result == 1 ? "FRAYED" : "TOO LATE";
        int col = result == 2 ? 0xFF3A48 : result == 1 ? 0xE0B0B0 : 0x909090;
        float slam = Math.min(1, (now - resultAt) / 110f);
        float sc = (result == 2 ? 1.9f : 1.4f) + (result == 2 ? 1.4f : 0.6f) * (1 - slam) * (1 - slam);
        g.pose().pushPose();
        g.pose().translate(cx, cy - 36, 0);
        g.pose().scale(sc, sc, 1);
        if (result == 2) g.drawCenteredString(mc.font, txt, 1, 1, (alpha / 2 << 24) | 0x300008);
        g.drawCenteredString(mc.font, txt, 0, 0, (alpha << 24) | col);
        g.pose().popPose();
    }

    private static void line(GuiGraphics g, double x0, double y0, double x1, double y1, int color) {
        int steps = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) + 1;
        for (int i = 0; i <= steps; i++) {
            int x = (int) Math.round(x0 + (x1 - x0) * i / steps), y = (int) Math.round(y0 + (y1 - y0) * i / steps);
            g.fill(x, y, x + 2, y + 2, color);
        }
    }

    private static void ring(GuiGraphics g, int cx, int cy, float r, int color) {
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48;
            int x = Math.round(cx + (float) Math.cos(a) * r), y = Math.round(cy + (float) Math.sin(a) * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    public static void clear() {
        openedAt = resultAt = -1;
        result = -1;
    }

    private UnravelQte() {}
}
