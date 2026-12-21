package com.jacob.jjk.client;

import com.jacob.jjk.client.fx.CameraKick;
import com.jacob.jjk.network.ToolPayload;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client side of Idle Death Gamble's domain: the three reels everyone inside has to watch, and the caster's reach,
 * a ball dropping down a lane of pins toward the slot: left-click as it reaches the slot.
 */
public final class GambleClient {
    /** Reach colours (green, red, gold, rainbow), as screen colours. */
    static final int[] REACH = {0xFF5CFFB0, 0xFFFF4060, 0xFFFFD040, 0xFFFF80FF};
    static final String[] REACH_NAME = {"GREEN", "RED", "GOLD", "RAINBOW"};
    static final long REEL1_MS = 1000, REEL2_MS = 2000;

    // ---------------------------------------------------------------- the reels
    static long spinAt = -1, resultAt = -1;
    static int r1, r2, r3, colour = -1, spin;
    static boolean jackpot, last;

    // ---------------------------------------------------------------- the reach QTE
    public static final long DROP_MS = 900, PERFECT_MS = 60, GOOD_MS = 150, SHOW_MS = 700;
    static long qteAt = -1, answeredAt = -1;
    static int qteColour, answer = -1;

    public static void reels(int a, int b, int reach, int spinIndex) {
        spinAt = System.currentTimeMillis();
        resultAt = -1;
        r1 = a;
        r2 = b;
        colour = reach;
        spin = spinIndex;
        jackpot = false;
        last = spinIndex >= com.jacob.jjk.innate.IdleDeathGamble.SPINS - 1;
    }

    public static void result(int c, boolean won, int reach) {
        r3 = c;
        SHOWN[0] = r1;
        SHOWN[1] = r2;
        SHOWN[2] = c;
        jackpot = won;
        colour = reach;
        resultAt = System.currentTimeMillis();
        if (won) CameraKick.kick(0.08f, 400);
    }

    public static void reach(int c) {
        qteAt = System.currentTimeMillis();
        qteColour = c;
        answer = -1;
        answeredAt = -1;
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(ModSounds.QTE_CUE.get(), 0.8f, 1.2f);
    }

    /** What the giant drums last came to rest on (7-7-7 before the first spin). */
    static final int[] SHOWN = {7, 7, 7};

    /**
     * Which number faces out on drum k, as a position in cells (0 = "1" ... 6 = "7"); spinning drums run on, stopped
     * ones settle on their number with a little bounce.
     */
    public static float drumPos(int k) {
        long now = System.currentTimeMillis();
        if (spinAt < 0) return SHOWN[k] - 1;
        long t = now - spinAt;
        boolean stopped = k == 0 ? t >= REEL1_MS : k == 1 ? t >= REEL2_MS : resultAt >= 0;
        if (stopped) {
            long since = k == 0 ? t - REEL1_MS : k == 1 ? t - REEL2_MS : now - resultAt;
            float bounce = since < 300 ? (float) Math.sin(since / 300f * Math.PI) * 0.18f * (1 - since / 300f) : 0;
            return (k == 0 ? r1 : k == 1 ? r2 : r3) - 1 + bounce;
        }
        float speed = k == 2 && colour >= 0 && t >= REEL2_MS ? 0.005f : 0.016f;   // the last reel slows down for a reach
        return (t * speed + k * 2.3f) % 7f;
    }

    /** The hall's mood: -1 as usual, 0-3 a reach of that colour is on, 4 a jackpot just landed. */
    public static int mood() {
        long now = System.currentTimeMillis();
        if (jackpot && resultAt >= 0 && now - resultAt < 4500) return 4;
        if (spinAt >= 0 && resultAt < 0 && colour >= 0 && now - spinAt >= REEL2_MS) return colour;
        return -1;
    }

    /** How fast the giant reels in the hall should turn right now (radians a second). */
    public static float reelSpeed() {
        if (spinAt < 0) return 0.2f;
        long t = System.currentTimeMillis() - spinAt;
        if (resultAt >= 0) return 0.2f;
        return t < REEL2_MS ? 9f : 5f;
    }

    static boolean qteActive() {
        return qteAt >= 0 && answer < 0 && System.currentTimeMillis() - qteAt < DROP_MS + GOOD_MS + 40;
    }

    public static boolean onClick() {
        if (!qteActive()) return false;
        long now = System.currentTimeMillis();
        long dt = Math.abs(now - (qteAt + DROP_MS));
        answer = dt <= PERFECT_MS ? 2 : dt <= GOOD_MS ? 1 : 0;
        answeredAt = now;
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.REACH, -1, answer));
        var p = Minecraft.getInstance().player;
        if (p != null && answer == 2) p.playSound(ModSounds.QTE_PERFECT.get(), 0.9f, 1.3f);
        if (answer == 2) CameraKick.kick(0.04f, 200);
        return true;
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        if (qteAt >= 0 && answer < 0 && now - qteAt > DROP_MS + GOOD_MS + 40) {
            answer = 0;   // the ball went past the slot
            answeredAt = now;
        }
        if (answeredAt >= 0 && now - answeredAt > SHOW_MS) {
            qteAt = -1;
            answeredAt = -1;
        }
        if (!ClientDomain.inDomain() && spinAt >= 0 && now - spinAt > 6000) spinAt = -1;
    }

    public static void clear() {
        spinAt = resultAt = qteAt = answeredAt = -1;
    }

    // ================================================================ drawing

    public static void render(GuiGraphics g) {
        var mc = Minecraft.getInstance();
        if (spinAt < 0) return;
        long now = System.currentTimeMillis();
        if (resultAt >= 0 && now - resultAt > (jackpot ? 2600 : last ? 2200 : 1100)) {
            if (!jackpot && !last) return;   // between spins the reels just sit there until the next
            spinAt = -1;
            return;
        }
        int w = g.guiWidth();
        Font font = mc.font;
        int bw = 30, bh = 38, gap = 6, x0 = w / 2 - (bw * 3 + gap * 2) / 2, y0 = 34;
        long t = now - spinAt;
        boolean reachLit = colour >= 0 && t >= REEL2_MS;
        int frame = jackpot ? ((now / 120) % 2 == 0 ? 0xFFFFD040 : 0xFFFFFFFF)
                : reachLit ? (colour == 3 ? rainbow(now) : REACH[colour]) : 0xFF8070A0;
        g.fill(x0 - 4, y0 - 4, x0 + bw * 3 + gap * 2 + 4, y0 + bh + 4, 0xC0100818);
        for (int k = 0; k < 3; k++) {
            int x = x0 + k * (bw + gap);
            border(g, x - 1, y0 - 1, bw + 2, bh + 2, frame);
            g.fill(x, y0, x + bw, y0 + bh, 0xFF06030C);
            boolean stopped = k == 0 ? t >= REEL1_MS : k == 1 ? t >= REEL2_MS : resultAt >= 0;
            int value = k == 0 ? r1 : k == 1 ? r2 : r3;
            if (stopped) {
                number(g, font, x + bw / 2, y0 + bh / 2 - 7, value, jackpot ? 0xFFFFD040 : k == 2 && resultAt >= 0 && !jackpot ? 0xFF9090A0 : 0xFFFFFFFF, 2f);
            } else {   // a blur of numbers scrolling down
                float roll = (t * (k == 2 && reachLit ? 0.006f : 0.02f)) % 7f;
                int a = (int) roll, b = (a + 1) % 7;
                float frac = roll - a;
                g.enableScissor(x, y0, x + bw, y0 + bh);
                number(g, font, x + bw / 2, (int) (y0 + bh / 2 - 7 + frac * bh), a + 1, 0xFFB0A8C8, 2f);
                number(g, font, x + bw / 2, (int) (y0 + bh / 2 - 7 + (frac - 1) * bh), b + 1, 0xFFB0A8C8, 2f);
                g.disableScissor();
            }
        }
        int ty = y0 + bh + 8;
        if (jackpot) {
            float slam = Math.min(1, (now - resultAt) / 150f);
            float sc = 2.4f + 1.6f * (1 - slam) * (1 - slam);
            g.pose().pushPose();
            g.pose().translate(w / 2f, ty + 10, 0);
            g.pose().scale(sc, sc, 1);
            g.drawCenteredString(font, "JACKPOT", 1, 1, 0xFF402000);
            g.drawCenteredString(font, "JACKPOT", 0, 0, (now / 100) % 2 == 0 ? 0xFFFFD040 : 0xFFFFFFFF);
            g.pose().popPose();
        } else if (resultAt >= 0) {
            g.drawCenteredString(font, last ? "NO LUCK" : "MISS", w / 2, ty, 0xFF9090A0);
        } else if (reachLit) {
            g.drawCenteredString(font, REACH_NAME[colour] + " REACH!", w / 2, ty, colour == 3 ? rainbow(now) : REACH[colour]);
        } else {
            g.drawCenteredString(font, "SPIN " + (spin + 1) + " / " + com.jacob.jjk.innate.IdleDeathGamble.SPINS, w / 2, ty, 0xFF8070A0);
        }
        renderQte(g, font);
    }

    /** The reach: a lane of pins down the right of centre; the ball falls, and the slot glows at the bottom. */
    static void renderQte(GuiGraphics g, Font font) {
        if (qteAt < 0) return;
        long now = System.currentTimeMillis();
        int w = g.guiWidth(), h = g.guiHeight();
        int lx = w / 2 + 70, top = h / 2 - 70, slotY = h / 2 + 40, laneW = 34;
        int col = qteColour == 3 ? rainbow(now) : REACH[qteColour];
        g.fill(lx - laneW / 2 - 3, top - 6, lx + laneW / 2 + 3, slotY + 22, 0xB0100818);
        for (int r = 0; r < 7; r++)   // the pins
            for (int c = -1; c <= 1; c++) {
                int px = lx + c * 10 + (r % 2 == 0 ? 0 : 5) - 2, py = top + r * 16;
                if (px > lx - laneW / 2 && px < lx + laneW / 2) g.fill(px, py, px + 2, py + 2, 0xFFB0A8C8);
            }
        boolean open = qteActive();
        long since = now - qteAt;
        boolean inWindow = open && Math.abs(since - DROP_MS) <= GOOD_MS;
        g.fill(lx - 9, slotY - 4, lx + 9, slotY + 8, inWindow ? col : 0xFF403050);   // the slot
        border(g, lx - 10, slotY - 5, 20, 14, col);
        if (answer < 0 || answeredAt < 0) {
            float f = since / (float) DROP_MS;
            int by = (int) (top + (slotY - top) * f);
            int bx = lx + (int) (Math.sin(since * 0.03) * 6 * Math.max(0, 1 - f));   // it bounces between the pins on the way down
            g.fill(bx - 3, by - 3, bx + 3, by + 3, 0xFFE8E8F0);
            g.fill(bx - 2, by - 2, bx, by, 0xFFFFFFFF);
            g.drawCenteredString(font, "CLICK!", lx, top - 18, inWindow ? col : 0xFFAAAAAA);
        } else {
            String txt = answer == 2 ? "IN THE SLOT!" : answer == 1 ? "IN" : "MISSED";
            int c = answer == 2 ? col : answer == 1 ? 0xFFE0E0E0 : 0xFF808080;
            g.drawCenteredString(font, txt, lx, top - 18, c);
            if (answer > 0) g.fill(lx - 3, slotY - 1, lx + 3, slotY + 5, 0xFFFFFFFF);
        }
    }

    static int rainbow(long now) {
        float hue = (now % 1200) / 1200f;
        return 0xFF000000 | Mth.hsvToRgb(hue, 0.6f, 1f);
    }

    static void number(GuiGraphics g, Font font, int cx, int y, int n, int col, float scale) {
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, String.valueOf(n), 0, 0, col);
        g.pose().popPose();
    }

    static void border(GuiGraphics g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y, x + 1, y + h, col);
        g.fill(x + w - 1, y, x + w, y + h, col);
    }

    private GambleClient() {}
}
