package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.fx.CameraKick;
import com.jacob.jjk.client.fx.PrisonFx;
import com.jacob.jjk.network.ToolPayload;
import com.jacob.jjk.prison.PrisonRealm;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Random;

/**
 * The Prison Realm from the inside and from the holder's hand: the prisoner's HUD and Break the Seal rhythm,
 * the holder's gate meter and Reinforce prompt, and the cell's fog, heartbeat and breathing.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class PrisonClient {
    // ---------------------------------------------------------------- prisoner status (from the server, twice a second)
    static int flags;
    static float secondsLeft, lockout;
    static int progress;
    static long statusAt = -1000;
    static long quakeAt = -1000;
    static int quakeKind;

    public static void status(int f, float left, int prog, float lock) {
        flags = f;
        secondsLeft = left;
        progress = prog;
        lockout = lock;
        statusAt = now();
    }

    public static void quake(int kind) {
        quakeAt = System.currentTimeMillis();
        quakeKind = kind;
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(kind < 0 ? ModSounds.REINFORCE.get() : ModSounds.CUBE_CRACK.get(), 1f, 0.8f);
    }

    static boolean inside() {
        var mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == PrisonRealm.DIM && now() - statusAt < 60;
    }

    static long now() {
        var mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    // ---------------------------------------------------------------- Break the Seal: hit every beat as its ring closes

    static long breakStart = -1;
    static long[] beatAt = new long[0];
    static int beatIdx, phase;
    static long goodMs;
    static long resultAt = -1;
    static int result = -1;   // 0 miss, 1 a beat landed, 2 phase won
    static long lastHitAt = -1;

    public static void startBreak(int ph, int beats, int intervalTicks, int seed) {
        if (beats <= 0) {   // JJK Additions: a curse let go before you were done
            if (breaking()) endBreak(2);
            return;
        }
        long t0 = System.currentTimeMillis() + 1500;   // a moment to get ready
        Random r = new Random(seed);
        beatAt = new long[beats];
        long t = t0;
        for (int i = 0; i < beats; i++) {
            beatAt[i] = t;
            int jitter = ph >= 2 ? r.nextInt(5) - 2 : 0;   // later phases stop being even
            t += (intervalTicks + jitter) * 50L;
        }
        phase = ph;
        goodMs = ph == 0 ? 170 : ph == 1 ? 150 : ph == 2 ? 120 : 95;
        beatIdx = 0;
        breakStart = System.currentTimeMillis();
        result = -1;
        resultAt = -1;
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(ModSounds.QTE_CUE.get(), 0.9f, 0.7f);
        if (Boolean.getBoolean("jjk.qtelog")) System.out.println("JJKQTE break " + java.util.Arrays.toString(beatAt).replaceAll("[\\[\\] ]", ""));
    }

    static boolean breaking() {
        return breakStart >= 0 && beatIdx < beatAt.length;
    }

    static boolean breakClick() {
        if (!breaking()) return false;
        long now = System.currentTimeMillis();
        long dt = Math.abs(now - beatAt[beatIdx]);
        if (now < beatAt[0] - 400) return true;   // still counting in: ignore
        int q = dt <= 70 ? 2 : dt <= goodMs ? 1 : 0;
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.BREAK_BEAT, beatIdx, q));
        var p = Minecraft.getInstance().player;
        if (q == 0) {
            endBreak(0);
            return true;
        }
        if (p != null) p.playSound(q == 2 ? ModSounds.QTE_PERFECT.get() : ModSounds.QTE_GOOD.get(), 0.8f, 0.7f + beatIdx * 0.08f);
        CameraKick.kick(0.03f, 160);
        lastHitAt = now;
        beatIdx++;
        if (beatIdx >= beatAt.length) endBreak(2);
        return true;
    }

    static void endBreak(int r) {
        breakStart = -1;
        result = r;
        resultAt = System.currentTimeMillis();
        beatIdx = beatAt.length;
    }

    // ---------------------------------------------------------------- Reinforce: one closing ring

    static long reinforceOpen = -1, reinforceClose;
    static int reinforceResult = -1;
    static long reinforceResultAt = -1;

    public static void startReinforce(int ticks) {
        reinforceOpen = System.currentTimeMillis();
        reinforceClose = ticks * 50L;
        reinforceResult = -1;
        if (Boolean.getBoolean("jjk.qtelog")) System.out.println("JJKQTE reinforce-open " + reinforceOpen + " close " + reinforceClose);
        var p = Minecraft.getInstance().player;
        if (p != null) p.playSound(ModSounds.QTE_CUE.get(), 0.9f, 0.6f);
    }

    static boolean reinforcing() {
        return reinforceOpen >= 0 && reinforceResult < 0 && System.currentTimeMillis() - reinforceOpen < reinforceClose + 180;
    }

    static boolean reinforceClick() {
        if (!reinforcing()) return false;
        long dt = Math.abs(System.currentTimeMillis() - (reinforceOpen + reinforceClose));
        int q = dt <= 80 ? 2 : dt <= 170 ? 1 : 0;
        reinforceResult = q;
        reinforceResultAt = System.currentTimeMillis();
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.REINFORCE, 0, q));
        if (q > 0) CameraKick.kick(0.05f, 220);
        return true;
    }

    /** Left-click: answers whichever prompt is up. */
    public static boolean onClick() {
        return reinforceClick() || breakClick();
    }

    // ---------------------------------------------------------------- every client tick

    static int heartbeatIn, droneIn;

    public static void tick() {
        var mc = Minecraft.getInstance();
        long ms = System.currentTimeMillis();
        if (breaking() && ms > beatAt[beatIdx] + goodMs + 30) {   // let a beat pass: that's a miss
            PacketDistributor.sendToServer(new ToolPayload(ToolPayload.BREAK_BEAT, beatIdx, 0));
            endBreak(0);
        }
        if (reinforceOpen >= 0 && reinforceResult < 0 && ms - reinforceOpen >= reinforceClose + 180) {
            reinforceResult = 0;
            reinforceResultAt = ms;
            PacketDistributor.sendToServer(new ToolPayload(ToolPayload.REINFORCE, 0, 0));
        }
        if (mc.player == null || mc.level == null || mc.level.dimension() != PrisonRealm.DIM || mc.isPaused()) return;
        if (--heartbeatIn <= 0) {   // the walls have a pulse
            heartbeatIn = 26;
            mc.player.playSound(ModSounds.PRISON_HEARTBEAT.get(), 0.7f, 1f);
        }
        if (--droneIn <= 0) {
            droneIn = 118;
            mc.player.playSound(ModSounds.PRISON_DRONE.get(), 0.8f, 1f);
        }
        if (mc.level.random.nextInt(140) == 0) mc.player.playSound(ModSounds.PRISON_BLINK.get(), 0.5f, 0.9f + mc.level.random.nextFloat() * 0.2f);
    }

    /** A prisoner's clicks do nothing: refuse them here too, so the client doesn't play a throw or a bite the server won't allow. */
    @SubscribeEvent
    public static void onClick(net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered event) {
        if (!inside()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    // ---------------------------------------------------------------- fog: close and red

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != PrisonRealm.DIM) return;
        event.setNearPlaneDistance(2f);
        event.setFarPlaneDistance(38f);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != PrisonRealm.DIM) return;
        float k = 0.5f + 0.5f * Mth.sin((float) ((mc.level.getGameTime() + event.getPartialTick()) * 0.24f));
        event.setRed(0.2f + 0.06f * k);
        event.setGreen(0.0f);
        event.setBlue(0.04f);
    }

    // ---------------------------------------------------------------- HUD

    public static void render(GuiGraphics g, int cx, int cy, float pt) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        long ms = System.currentTimeMillis();
        int w = g.guiWidth(), h = g.guiHeight();
        if (mc.level != null && mc.level.dimension() == PrisonRealm.DIM) {
            float beat = (float) Math.pow(Math.max(0, Mth.sin((mc.level.getGameTime() + pt) * 0.24f)), 6);
            int a = (int) (50 + 60 * beat);
            g.fillGradient(0, 0, w, 60, (a << 24) | 0x2A0006, 0x002A0006);
            g.fillGradient(0, h - 60, w, h, 0x002A0006, (a << 24) | 0x2A0006);
            if (ms - quakeAt < 500) {   // a flash when the cell flinches
                int fa = (int) (120 * (1 - (ms - quakeAt) / 500f));
                g.fill(0, 0, w, h, (fa << 24) | (quakeKind < 0 ? 0x200000 : 0x801010));
            }
        }
        if (inside()) {
            g.drawCenteredString(mc.font, "PRISON REALM", cx, 14, 0xFFB01828);
            boolean special = (flags & 1) != 0;
            String line;
            if (!special) {
                int s = (int) Math.ceil(secondsLeft);
                line = String.format("Released in %d:%02d", s / 60, s % 60);
            } else if ((flags & 2) != 0 || breaking()) line = "Break the Seal - click as each ring closes";
            else if (lockout > 0) line = String.format("The seal is too strong (%ds)", (int) Math.ceil(lockout));
            else line = "Sealed indefinitely. Press a technique key to fight the seal.";
            g.drawCenteredString(mc.font, line, cx, 26, special ? 0xFFE0A0A0 : 0xFFB0B0B0);
            if (special) for (int i = 0; i < 3; i++) {   // three cracks to win
                int x = cx - 18 + i * 18, y = 40;
                int col = i < progress ? 0xFFFF5040 : 0x66501010;
                g.fill(x - 5, y - 1, x + 5, y + 1, col);
                g.fill(x - 1, y - 4, x + 1, y + 4, col);
            }
        }
        renderBreak(g, cx, cy, ms);
        renderReinforce(g, cx, cy, ms);
        var gate = PrisonFx.mine();
        if (gate != null) {   // the holder's gate meter
            int bw = 60;
            float k = Mth.clamp(PrisonFx.meter(gate), 0, 1);
            g.fill(cx - bw / 2 - 1, cy + 14, cx + bw / 2 + 1, cy + 19, 0xAA000000);
            g.fill(cx - bw / 2, cy + 15, cx - bw / 2 + (int) (bw * k), cy + 18, PrisonFx.distracted(gate) ? 0xFFFF3040 : 0xFF802028);
            String label = PrisonFx.distracted(gate) ? "SEALING" : "distract them";
            g.drawCenteredString(mc.font, label, cx, cy + 22, PrisonFx.distracted(gate) ? 0xFFFF6070 : 0xFFA08080);
            g.drawCenteredString(mc.font, String.format("%.1fs", PrisonFx.windowLeft(gate) / 20f), cx, cy + 32, 0xFF806060);
        }
    }

    static void renderBreak(GuiGraphics g, int cx, int cy, long ms) {
        var mc = Minecraft.getInstance();
        if (breaking()) {
            for (int i = beatIdx; i < beatAt.length; i++) {   // one ring per beat, closing on the centre
                float t = (beatAt[i] - ms) / 1100f;
                if (t > 1 || t < -0.2f) continue;
                float r = 12 + 70 * Math.max(0, t);
                boolean now = Math.abs(ms - beatAt[i]) <= goodMs;
                ring(g, cx, cy, r, now && i == beatIdx ? 0xFFFFFFFF : i == beatIdx ? 0xFFFF4050 : 0x88A02030, 2);
            }
            ring(g, cx, cy, 12, 0xFFFF6070, 1);
            g.drawCenteredString(mc.font, (phase == 0 ? "BREAK FREE - click as each ring closes  " : "PHASE " + phase + "  ") + beatIdx + "/" + beatAt.length, cx, cy - 34, 0xFFFF8080);
            if (ms < beatAt[0] - 400) g.drawCenteredString(mc.font, "ready...", cx, cy + 20, 0xFFC08080);
            return;
        }
        if (resultAt < 0 || ms - resultAt > 900) return;
        float t = (ms - resultAt) / 900f;
        int alpha = Math.max(16, (int) (255 * (1 - t)));
        String txt = phase == 0 ? (result == 2 ? "FREE" : "MISSED") : result == 2 ? "CRACKED" : "THE SEAL HOLDS";
        int col = result == 2 ? 0xFF5040 : 0x907070;
        float sc = 1.8f + 0.8f * Math.max(0, 1 - (ms - resultAt) / 120f);
        g.pose().pushPose();
        g.pose().translate(cx, cy - 36, 0);
        g.pose().scale(sc, sc, 1);
        g.drawCenteredString(mc.font, txt, 0, 0, (alpha << 24) | col);
        g.pose().popPose();
    }

    static void renderReinforce(GuiGraphics g, int cx, int cy, long ms) {
        var mc = Minecraft.getInstance();
        if (reinforcing()) {
            float t = (ms - reinforceOpen) / (float) reinforceClose;
            float r = 10 + 46 * Math.max(0, 1 - t);
            boolean now = Math.abs(ms - (reinforceOpen + reinforceClose)) <= 170;
            ring(g, cx, cy, r, now ? 0xFFFFFFFF : 0xEEC02030, 2);
            ring(g, cx, cy, 10, 0xFFFF5060, 1);
            if (now) g.drawCenteredString(mc.font, "TIGHTEN", cx, cy - 26, 0xFFFF6070);
            return;
        }
        if (reinforceResultAt < 0 || ms - reinforceResultAt > 700) return;
        int alpha = Math.max(16, (int) (255 * (1 - (ms - reinforceResultAt) / 700f)));
        String txt = reinforceResult == 2 ? "CLAMPED" : reinforceResult == 1 ? "TIGHTENED" : "SLIPPED";
        g.drawCenteredString(mc.font, txt, cx, cy - 30, (alpha << 24) | (reinforceResult > 0 ? 0xFF4050 : 0x909090));
    }

    static void ring(GuiGraphics g, int cx, int cy, float r, int color, int thick) {
        int segs = Math.max(32, (int) (r * 2));
        for (int i = 0; i < segs; i++) {
            double a = Math.PI * 2 * i / segs;
            int x = Math.round(cx + (float) Math.cos(a) * r), y = Math.round(cy + (float) Math.sin(a) * r);
            g.fill(x, y, x + thick, y + thick, color);
        }
    }

    public static void clear() {
        breakStart = -1;
        reinforceOpen = -1;
        statusAt = -1000;
        PrisonFx.clear();
    }

    private PrisonClient() {}
}
