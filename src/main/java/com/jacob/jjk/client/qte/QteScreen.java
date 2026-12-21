package com.jacob.jjk.client.qte;

import com.jacob.jjk.network.QtePayload;
import com.jacob.jjk.sorcery.PurpleScale;
import com.jacob.jjk.sorcery.Technique;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The quick-time event overlay. While it is open you stand still and focus (the world keeps running).
 *
 *  Blue           - hand seals: press the 3 shown keys (W/A/S/D) in order before time runs out.
 *  Red            - timing ring: press SPACE when the shrinking ring lines up with the target.
 *  Hollow Purple  - 1) seals for Blue (5 keys)  2) timing ring for Red (faster)
 *                   3) hold SPACE to charge; keep the needle inside the stable zone with A / D while it grows.
 *                      Release SPACE to fire. The longer you charge (up to 10s), the bigger it is.
 */
public class QteScreen extends Screen {
    private static final int[] SEAL_KEYS = {GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_D};
    private static final String[] SEAL_NAMES = {"W", "A", "S", "D"};
    private static final int RING_START = 44, RING_TARGET = 16;

    private enum Phase { SEAL, RING, CHARGE_WAIT, CHARGE }

    private final Technique technique;
    private final RandomSource rand = RandomSource.create();
    private Phase phase;
    private long phaseStart;
    private boolean finished;
    /** Dev only: the automated capture rig sets -Djjk.qteauto=true so Blue and Red cast without the mini-game. */
    private static final boolean AUTO = Boolean.getBoolean("jjk.qteauto");

    // seals
    private int[] seq;
    private int seqIdx;
    private long sealMs;
    // ring
    private long ringMs;
    // charge
    private long chargeStart;
    private float needle, needleVel, instability;
    private boolean left, right;

    public QteScreen(Technique technique) {
        super(Component.literal("Cursed Technique"));
        this.technique = technique;
        switch (technique) {
            case BLUE -> startSeal(3, 2000);
            case RED -> startRing(1000);
            default -> {
                startSeal(5, 2600);
                send(QtePayload.STAGE, 1);
            }
        }
    }

    private static long now() {
        return Util.getMillis();
    }

    private long elapsed() {
        return now() - phaseStart;
    }

    private void startSeal(int n, long ms) {
        phase = Phase.SEAL;
        seq = new int[n];
        for (int i = 0; i < n; i++) seq[i] = rand.nextInt(4);
        seqIdx = 0;
        sealMs = ms;
        if (Boolean.getBoolean("jjk.qtelog")) { // dev only: lets the automated test read the seals
            StringBuilder sb = new StringBuilder();
            for (int k : seq) sb.append(SEAL_NAMES[k].toLowerCase());
            org.slf4j.LoggerFactory.getLogger("JJK-QTE").info("SEALS {}", sb);
        }
        phaseStart = now();
    }

    private void startRing(long ms) {
        phase = Phase.RING;
        ringMs = ms;
        phaseStart = now();
    }

    private float ringRadius() {
        return RING_START * (1f - elapsed() / (float) ringMs);
    }

    private float chargeSeconds() {
        return phase == Phase.CHARGE ? (now() - chargeStart) / 1000f : 0f;
    }

    private float chargeFrac() {
        return Mth.clamp(chargeSeconds() / 10f, 0f, 1f);
    }

    private float stableZone() {
        return 0.7f - 0.38f * chargeFrac();
    }

    // ---------------------------------------------------------------- outcome

    private void send(int action, int value) {
        PacketDistributor.sendToServer(new QtePayload(technique.ordinal(), action, value));
    }

    private void fail() {
        if (finished) return;
        finished = true;
        send(QtePayload.RESULT, 0);
        onClose();
    }

    private void succeed(boolean perfect) {
        if (finished) return;
        finished = true;
        send(QtePayload.RESULT, perfect ? 2 : 1);
        onClose();
    }

    private void release() {
        if (finished) return;
        finished = true;
        send(QtePayload.RELEASE, 0);
        onClose();
    }

    /** Closed by the server (e.g. Purple auto-released at 10s or ran out of energy). */
    public void closeFromServer() {
        finished = true;
        onClose();
    }

    @Override
    public void onClose() {
        if (!finished) { // Escape or anything else closing it counts as giving up
            finished = true;
            send(QtePayload.RESULT, 0);
        }
        super.onClose();
    }

    // ---------------------------------------------------------------- logic

    @Override
    public void tick() {
        if (finished) return;
        if (AUTO && (technique == Technique.BLUE || technique == Technique.RED) && now() - phaseStart > 200) {   // dev only (-Djjk.qteauto=true)
            succeed(true);
            return;
        }
        switch (phase) {
            case SEAL -> {
                if (elapsed() > sealMs) fail();
            }
            case RING -> {
                if (ringRadius() < RING_TARGET - 8) fail();
            }
            case CHARGE_WAIT -> {
                if (elapsed() > 2000) fail();
            }
            case CHARGE -> {
                float c = chargeFrac();
                // The orb fights you more the bigger it gets: random jolts plus a pull away from the centre.
                needleVel += (rand.nextFloat() - 0.5f) * (0.02f + 0.05f * c);
                needleVel += needle * 0.006f * (1f + 2f * c);
                if (right) needleVel += 0.012f;
                if (left) needleVel -= 0.012f;
                needleVel *= 0.88f;
                needle += needleVel;
                if (Math.abs(needle) > 1f) {
                    needle = Math.signum(needle);
                    needleVel = 0;
                }
                if (Math.abs(needle) > stableZone()) instability += 0.02f + 0.03f * c;
                else instability = Math.max(0f, instability - 0.012f);
                if (instability >= 1f) fail(); // it collapses in your hands
                else if (chargeSeconds() >= 10f) release();
            }
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            fail();
            return true;
        }
        if (finished) return true;
        switch (phase) {
            case SEAL -> {
                for (int i = 0; i < SEAL_KEYS.length; i++) {
                    if (key != SEAL_KEYS[i]) continue;
                    if (i != seq[seqIdx]) {
                        fail();
                        return true;
                    }
                    if (++seqIdx >= seq.length) {
                        boolean fast = elapsed() < sealMs * 0.5;
                        if (technique == Technique.BLUE) {
                            succeed(fast);
                        } else { // Purple: Blue is ready, now Red
                            send(QtePayload.STAGE, 2);
                            startRing(800);
                        }
                    }
                    return true;
                }
            }
            case RING -> {
                if (key == GLFW.GLFW_KEY_SPACE) {
                    float diff = Math.abs(ringRadius() - RING_TARGET);
                    if (diff > 6f) {
                        fail();
                    } else if (technique == Technique.RED) {
                        succeed(diff <= 2.5f);
                    } else { // Purple: Red is ready, now merge and charge
                        if (diff <= 2.5f) send(QtePayload.RESULT, 2);
                        phase = Phase.CHARGE_WAIT;
                        phaseStart = now();
                    }
                }
            }
            case CHARGE_WAIT -> {
                if (key == GLFW.GLFW_KEY_SPACE) {
                    phase = Phase.CHARGE;
                    chargeStart = now();
                    needle = 0;
                    instability = 0;
                    send(QtePayload.STAGE, 3);
                }
            }
            case CHARGE -> {
                if (key == GLFW.GLFW_KEY_A) left = true;
                if (key == GLFW.GLFW_KEY_D) right = true;
            }
        }
        return true;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (phase == Phase.CHARGE && !finished) {
            if (key == GLFW.GLFW_KEY_SPACE) release();
            if (key == GLFW.GLFW_KEY_A) left = false;
            if (key == GLFW.GLFW_KEY_D) right = false;
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // no blur or dimming: you still see the fight
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = (int) (height * 0.66f);
        int panelW = 240, panelH = phase == Phase.RING ? 116 : phase == Phase.CHARGE || phase == Phase.CHARGE_WAIT ? 92 : 74;
        g.fill(cx - panelW / 2, cy - 30, cx + panelW / 2, cy - 30 + panelH, 0x99000000);

        String title = switch (technique) {
            case BLUE -> "Cursed Technique Lapse: Blue";
            case RED -> "Cursed Technique Reversal: Red";
            default -> "Hollow Technique: Purple";
        };
        int titleColor = switch (technique) {
            case BLUE -> 0xFF6FA8FF;
            case RED -> 0xFFFF5555;
            default -> 0xFFC77DFF;
        };
        g.drawCenteredString(font, title, cx, cy - 26, titleColor);

        switch (phase) {
            case SEAL -> drawSeal(g, cx, cy);
            case RING -> drawRing(g, cx, cy);
            case CHARGE_WAIT -> {
                g.drawCenteredString(font, "Hold SPACE to merge Blue and Red", cx, cy - 10, 0xFFFFFFFF);
                drawTimer(g, cx, cy + 30, 1f - elapsed() / 2000f, 0xFFC77DFF);
            }
            case CHARGE -> drawCharge(g, cx, cy);
        }
    }

    private void drawSeal(GuiGraphics g, int cx, int cy) {
        String hint = technique == Technique.BLUE ? "Form the seals" : "Stage 1 - Lapse: Blue";
        g.drawCenteredString(font, hint, cx, cy - 13, 0xFFAAAAAA);
        int box = 20, gap = 6;
        int total = seq.length * box + (seq.length - 1) * gap;
        int x = cx - total / 2;
        for (int i = 0; i < seq.length; i++) {
            int color = i < seqIdx ? 0xFF2E8B57 : i == seqIdx ? 0xFFE0B020 : 0xFF444444;
            g.fill(x, cy, x + box, cy + box, color);
            g.fill(x + 1, cy + 1, x + box - 1, cy + box - 1, 0xFF111111);
            g.drawCenteredString(font, SEAL_NAMES[seq[i]], x + box / 2, cy + 6, i < seqIdx ? 0xFF55FF55 : 0xFFFFFFFF);
            x += box + gap;
        }
        drawTimer(g, cx, cy + 30, 1f - elapsed() / (float) sealMs, 0xFF6FA8FF);
    }

    private void drawRing(GuiGraphics g, int cx, int cy) {
        String hint = technique == Technique.RED ? "SPACE when the rings meet" : "Stage 2 - Reversal: Red (SPACE)";
        g.drawCenteredString(font, hint, cx, cy - 13, 0xFFAAAAAA);
        int rcx = cx, rcy = cy + 38;
        circle(g, rcx, rcy, RING_TARGET, 0xFFFFFFFF, 1);
        float r = ringRadius();
        float diff = Math.abs(r - RING_TARGET);
        int color = diff <= 2.5f ? 0xFFFFD700 : diff <= 6f ? 0xFF55FF55 : 0xFFFF4040;
        if (r > 0) circle(g, rcx, rcy, r, color, 2);
        g.fill(rcx - 1, rcy - 1, rcx + 1, rcy + 1, 0xFFFF4040);
    }

    private void drawCharge(GuiGraphics g, int cx, int cy) {
        float secs = chargeSeconds();
        int ticks = (int) (secs * 20);
        g.drawCenteredString(font, String.format("Charging %.1fs  -  %s level  (release SPACE)", secs, PurpleScale.tier(ticks)),
                cx, cy - 13, 0xFFFFFFFF);
        // charge meter, House -> Mountain
        int w = 200, x0 = cx - w / 2;
        int y = cy;
        g.fill(x0 - 1, y - 1, x0 + w + 1, y + 7, 0xFF000000);
        g.fillGradient(x0, y, x0 + (int) (w * chargeFrac()), y + 6, 0xFFE0B0FF, 0xFF6A0DAD);
        g.drawString(font, "House", x0, y + 9, 0xFF888888);
        g.drawString(font, "Mountain", x0 + w - font.width("Mountain"), y + 9, 0xFF888888);
        // stability track: keep the needle inside the zone with A / D
        int ty = cy + 26;
        g.fill(x0, ty, x0 + w, ty + 8, 0xFF2A2A2A);
        int zone = (int) (w / 2f * stableZone());
        g.fill(cx - zone, ty, cx + zone, ty + 8, 0xFF3A5F3A);
        int nx = cx + (int) (needle * w / 2f);
        boolean outside = Math.abs(needle) > stableZone();
        g.fill(nx - 1, ty - 3, nx + 2, ty + 11, outside ? 0xFFFF4040 : 0xFFFFFFFF);
        g.drawCenteredString(font, "A  < keep it stable >  D", cx, ty + 12, 0xFFAAAAAA);
        // instability
        int iy = ty + 24;
        g.fill(x0, iy, x0 + w, iy + 3, 0xFF2A2A2A);
        g.fill(x0, iy, x0 + (int) (w * Math.min(1f, instability)), iy + 3, 0xFFFF4040);
    }

    private void drawTimer(GuiGraphics g, int cx, int y, float frac, int color) {
        int w = 200;
        frac = Mth.clamp(frac, 0f, 1f);
        g.fill(cx - w / 2, y, cx + w / 2, y + 3, 0xFF2A2A2A);
        g.fill(cx - w / 2, y, cx - w / 2 + (int) (w * frac), y + 3, color);
    }

    private static void circle(GuiGraphics g, int cx, int cy, float r, int color, int thick) {
        int n = Math.max(24, (int) (r * 3));
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            int x = cx + (int) Math.round(Math.cos(a) * r);
            int y = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(x, y, x + thick, y + thick, color);
        }
    }
}
