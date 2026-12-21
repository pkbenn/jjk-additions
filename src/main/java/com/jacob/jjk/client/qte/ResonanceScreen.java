package com.jacob.jjk.client.qte;

import com.jacob.jjk.client.fx.CameraKick;
import com.jacob.jjk.network.ToolPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Nobara's Resonance as a rhythm QTE. One nail per beat slides along the track toward the straw doll; strike (click
 * or Space) as each one reaches it. Each beat lands through the nails the moment you strike it. Struck nails stay
 * driven into the doll, the doll jolts with each blow, misses glance off, and a flawless run ends in a big slam.
 */
public class ResonanceScreen extends Screen {
    public static final long LEAD_MS = 900, GAP_MS = 420, PERFECT_MS = 55, GOOD_MS = 120, WINDOW_MS = 200, TRAVEL_MS = 900;
    private static final int[] NAIL_Y = {-7, 3, -2, 8, -11, 5};   // where each driven nail sits in the doll

    private final int beats;
    private final long start = System.currentTimeMillis();
    private final int[] judged;          // -1 pending, 0 miss, 1 good, 2 perfect
    private final long[] judgedAt;
    private long finishedAt = -1, lastHitAt = -1, shakeAt = -1;
    private int combo, lastHitQ;
    private float shakeAmt;
    private boolean flawless;

    public ResonanceScreen(int beats) {
        super(Component.literal("Resonance"));
        this.beats = Math.max(1, beats);
        this.judged = new int[this.beats];
        this.judgedAt = new long[this.beats];
        java.util.Arrays.fill(judged, -1);
        if (Boolean.getBoolean("jjk.qtelog")) System.out.println("JJKQTE resonance-open " + start + " beats " + this.beats);  // dev only
    }

    private long noteTime(int i) {
        return start + LEAD_MS + i * GAP_MS;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // keep the world (and your targets) in view
    }

    private void judge(int i, int q) {
        if (judged[i] >= 0) return;
        long now = System.currentTimeMillis();
        judged[i] = q;
        judgedAt[i] = now;
        combo = q > 0 ? combo + 1 : 0;
        lastHitAt = now;
        lastHitQ = q;
        if (q == 2) {
            shakeAt = now;
            shakeAmt = 2.5f;
            CameraKick.kick(0.025f, 170);
        } else if (q == 1) {
            CameraKick.kick(0.012f, 140);
        }
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.RESONANCE_BEAT, i, q));
        if (minecraft != null && minecraft.player != null) {
            float pitch = 0.9f + i * 0.06f;   // each beat a step higher
            minecraft.player.playSound(q == 2 ? com.jacob.jjk.registry.ModSounds.QTE_PERFECT.get() : q == 1 ? com.jacob.jjk.registry.ModSounds.QTE_GOOD.get() : com.jacob.jjk.registry.ModSounds.QTE_MISS.get(), 0.6f, q == 0 ? 1f : pitch);
        }
        boolean done = true, all = true;
        for (int j : judged) {
            done &= j >= 0;
            all &= j == 2;
        }
        if (done) {
            finishedAt = now;
            flawless = all;
            if (all) {
                shakeAt = now + 200;   // lands with the overhead slam
                shakeAmt = 6f;
                CameraKick.kick(0.08f, 320);
            }
        }
    }

    private void strike() {
        long now = System.currentTimeMillis();
        for (int i = 0; i < beats; i++) {
            if (judged[i] >= 0) continue;
            long dt = Math.abs(now - noteTime(i));
            if (dt > WINDOW_MS) return;      // nothing close enough: ignore the press
            judge(i, dt <= PERFECT_MS ? 2 : dt <= GOOD_MS ? 1 : 0);
            return;
        }
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        for (int i = 0; i < beats; i++) if (judged[i] < 0 && now - noteTime(i) > WINDOW_MS) judge(i, 0);   // let it pass: a miss
        if (finishedAt >= 0 && now - finishedAt > (flawless ? 1000 : 750)) onClose();
    }

    @Override
    public void onClose() {
        for (int i = 0; i < beats; i++) if (judged[i] < 0) judge(i, 0);
        super.onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_SPACE) {
            strike();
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
        strike();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        long now = System.currentTimeMillis();
        // panel shake on perfect beats (bigger on the finisher)
        float sx = 0, sy = 0;
        if (shakeAt >= 0 && now >= shakeAt && now - shakeAt < 180) {
            float k = shakeAmt * (1 - (now - shakeAt) / 180f);
            sx = (float) Math.sin(now * 0.9) * k;
            sy = (float) Math.cos(now * 1.3) * k * 0.6f;
        }
        g.pose().pushPose();
        g.pose().translate(sx, sy, 0);

        int w = 300, h = 26;
        int x0 = (width - w) / 2, y0 = (int) (height * 0.70);
        int hitX = x0 + 36, midY = y0 + h / 2;
        // crimson flash on a perfect beat
        if (lastHitQ == 2 && now - lastHitAt < 150) {
            int a = (int) (55 * (1 - (now - lastHitAt) / 150f));
            g.fill(-10, -10, width + 10, height + 10, (a << 24) | 0xB01020);
        }
        g.fill(x0 - 8, y0 - 24, x0 + w + 8, y0 + h + 20, 0xA0100008);
        g.drawCenteredString(font, finishedAt < 0 ? "RESONANCE  -  strike as each nail reaches the doll  (click / Space)" : "", width / 2, y0 - 18, 0xFFF0B0B0);
        g.fill(x0, y0, x0 + w, y0 + h, 0xFF24121A);
        g.fill(x0, midY, x0 + w, midY + 1, 0xFF5A2030);
        // hit zone
        int gz = (int) (w * GOOD_MS / (float) TRAVEL_MS), pz = (int) (w * PERFECT_MS / (float) TRAVEL_MS);
        g.fill(hitX - gz, y0, hitX + gz, y0 + h, 0xFF4A1824);
        g.fill(hitX - pz, y0, hitX + pz, y0 + h, 0xFF8A2232);

        // ripples from each struck beat
        for (int i = 0; i < beats; i++) {
            if (judged[i] <= 0 || now - judgedAt[i] > 320) continue;
            float f = (now - judgedAt[i]) / 320f;
            int a = (int) (220 * (1 - f));
            ring(g, hitX, midY, 6 + f * (judged[i] == 2 ? 34 : 22), (a << 24) | (judged[i] == 2 ? 0xFF3040 : 0xF0B0B0));
        }

        // the doll: jolts back from each blow, squashes, glows on the finisher
        float jolt = 0, squash = 0;
        if (lastHitAt >= 0 && now - lastHitAt < 160 && lastHitQ > 0) {
            float f = 1 - (now - lastHitAt) / 160f;
            jolt = -(lastHitQ == 2 ? 6 : 3.5f) * f;
            squash = (lastHitQ == 2 ? 0.25f : 0.12f) * f;
        }
        boolean finisherGlow = flawless && now - finishedAt > 200 && now - finishedAt < 700;
        int dx = Math.round(hitX + jolt);
        if (finisherGlow) {
            float f = 1 - (now - finishedAt - 200) / 500f;
            g.fill(dx - 14, midY - 20, dx + 14, midY + 18, ((int) (110 * f) << 24) | 0xFF2030);
        }
        doll(g, dx, midY, squash);
        // nails already driven in
        for (int i = 0; i < beats; i++) {
            if (judged[i] <= 0) continue;
            int ny = midY + NAIL_Y[i % NAIL_Y.length];
            boolean hot = finisherGlow || now - judgedAt[i] < 140;
            int c = hot ? 0xFFFF5060 : judged[i] == 2 ? 0xFFE0E0E8 : 0xFFA0A0A8;
            g.fill(dx + 1, ny, dx + 9, ny + 1, c);          // shank, mostly sunk in
            g.fill(dx + 8, ny - 2, dx + 10, ny + 3, c);     // head
        }

        // incoming nails
        for (int i = 0; i < beats; i++) {
            if (judged[i] >= 0) continue;
            float k = (noteTime(i) - now) / (float) TRAVEL_MS;  // 1 = entering at the right edge, 0 = at the doll
            if (k > 1.05f) continue;
            int nx = hitX + 10 + (int) (k * (w - 46));
            nail(g, nx, midY, k < 0.2f && k > -0.2f);
        }
        // missed nails glance off and tumble away
        for (int i = 0; i < beats; i++) {
            if (judged[i] != 0 || now - judgedAt[i] > 500) continue;
            float f = (now - judgedAt[i]) / 500f;
            float mx = hitX + 10 + 40 * f, my = midY - 26 * f + 60 * f * f;
            float ang = f * 9;
            int a = (int) (230 * (1 - f));
            for (int s = 0; s < 8; s++) {
                int px = Math.round(mx + Mth.cos(ang) * s), py = Math.round(my + Mth.sin(ang) * s);
                g.fill(px, py, px + 1, py + 1, (a << 24) | 0x9090A0);
            }
        }

        // judgements pop over the doll with a bounce
        for (int i = 0; i < beats; i++) {
            if (judged[i] < 0 || now - judgedAt[i] > 480) continue;
            float f = (now - judgedAt[i]) / 480f;
            float pop = Math.min(1, (now - judgedAt[i]) / 100f);
            float sc = 1 + (judged[i] == 2 ? 0.8f : 0.4f) * (1 - pop) * (1 - pop);
            int a = Math.max(16, (int) (255 * (1 - f))) << 24;
            String txt = judged[i] == 2 ? "PERFECT" : judged[i] == 1 ? "GOOD" : "MISS";
            int col = judged[i] == 2 ? 0xFF5060 : judged[i] == 1 ? 0xF0D0D0 : 0x808080;
            g.pose().pushPose();
            g.pose().translate(hitX, y0 - 32 - f * 10, 0);
            g.pose().scale(sc, sc, 1);
            g.drawCenteredString(font, txt, 0, 0, a | col);
            g.pose().popPose();
        }
        if (combo >= 2) {
            float pop = lastHitAt >= 0 ? Math.min(1, (now - lastHitAt) / 120f) : 1;
            g.pose().pushPose();
            g.pose().translate(x0 + w - 18, y0 - 12, 0);
            float sc = 1 + 0.5f * (1 - pop);
            g.pose().scale(sc, sc, 1);
            g.drawCenteredString(font, "x" + combo, 0, 0, 0xFFFF6070);
            g.pose().popPose();
        }
        // score dots
        for (int i = 0; i < beats; i++) {
            int bx = width / 2 - beats * 7 + i * 14;
            int col = judged[i] == 2 ? 0xFFFF4050 : judged[i] == 1 ? 0xFFE0C0C0 : judged[i] == 0 ? 0xFF505050 : 0xFF2A1A20;
            g.fill(bx, y0 + h + 8, bx + 8, y0 + h + 12, col);
        }
        if (finishedAt >= 0) {
            int perfect = 0;
            for (int j : judged) if (j == 2) perfect++;
            String txt = flawless ? "FLAWLESS" : perfect + "/" + beats + " perfect";
            float pop = Math.min(1, (now - finishedAt) / 140f);
            float sc = 2.2f + (flawless ? 1.8f : 0.6f) * (1 - pop) * (1 - pop);
            g.pose().pushPose();
            g.pose().translate(width / 2f, y0 - 58, 0);
            g.pose().scale(sc, sc, 1);
            if (flawless) g.drawCenteredString(font, txt, 1, 1, 0xFF5A0010);
            g.drawCenteredString(font, txt, 0, 0, flawless ? 0xFFFF4050 : 0xFFF0D0D0);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    /** A straw doll: body, arms, head, two red bands. squash flattens it for a blow. */
    private static void doll(GuiGraphics g, int x, int y, float squash) {
        int hw = Math.round(3 * (1 + squash)), hh = Math.round(11 * (1 - squash * 0.5f));
        int straw = 0xFFC8A050, band = 0xFFB01828;
        g.fill(x - hw, y - hh, x + hw, y + hh, straw);
        g.fill(x - 8 - Math.round(squash * 4), y - 5, x + 8 + Math.round(squash * 4), y - 2, straw);
        g.fill(x - hw, y - 6, x + hw, y - 4, band);
        g.fill(x - hw, y + 3, x + hw, y + 5, band);
        g.fill(x - 2, y - hh - 4, x + 2, y - hh, straw);
    }

    /** A nail pointing at the doll. */
    private static void nail(GuiGraphics g, int x, int y, boolean hot) {
        int c = hot ? 0xFFFFFFFF : 0xFFC8C8D0;
        g.fill(x, y - 1, x + 14, y + 1, c);           // shank
        g.fill(x + 12, y - 4, x + 14, y + 4, c);      // head
        g.fill(x - 3, y, x, y + 1, c);                // point
        if (hot) g.fill(x - 4, y - 5, x + 16, y + 6, 0x40FF4050);
    }

    private static void ring(GuiGraphics g, float cx, float cy, float r, int color) {
        int segs = Math.max(32, (int) (r * 1.6f));
        for (int i = 0; i < segs; i++) {
            double ang = Math.PI * 2 * i / segs;
            int x = Math.round(cx + (float) Math.cos(ang) * r), y = Math.round(cy + (float) Math.sin(ang) * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }
}
