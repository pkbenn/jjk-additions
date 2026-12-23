package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.innate.SpiritManipulation;
import com.jacob.jjk.network.TechniquePayload;
import com.jacob.jjk.network.ToolPayload;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Restriction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cursed Spirit Manipulation's V key on the client.
 * Tap V: the release wheel opens, one slice per kind of curse held; click a slice to let one out.
 * Hold V: after a moment a bar fills over ten seconds, and when it's full every held curse comes out at once.
 * Let go early and nothing happens. The server keeps its own clock for the hold, so a modified client can't skip it.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class SpiritWheel {
    /** Shorter than this (in real time) is a tap: the wheel. Longer starts the hold. Real time, not ticks: a slow
     *  frame runs several ticks at once, which would turn a tap into a hold. */
    static final long TAP_MS = 250;

    static long holdMs() {
        return SpiritManipulation.massTicks() * 50L;
    }

    static long downAt = -1;
    static boolean fired, charging;
    /** Presses of V seen since the last tick (from the key loop), so a quick tap isn't missed between ticks. */
    public static int pressed;

    /** Does V belong to the wheel right now? */
    public static boolean owns() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && ClientData.innate == Innate.CURSED_SPIRIT_MANIPULATION.ordinal()
                && ClientData.restriction != Restriction.PHYSICAL.ordinal()
                && !(mc.player.getVehicle() instanceof com.jacob.jjk.puppet.MechEntity);
    }

    static float progress() {
        return downAt < 0 ? 0 : Math.min(1f, (System.currentTimeMillis() - downAt - TAP_MS) / (float) holdMs());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        boolean down = owns() && mc.screen == null && ClientSetup.TECHNIQUE_KEYS[2].isDown() && !StunClient.stunned();
        if (down) {
            pressed = 0;
            if (downAt < 0) downAt = now;
            long held = now - downAt;
            if (!charging && !fired && held >= TAP_MS && ClientData.spirits.length > 0) {
                charging = true;
                send(1);
            }
            if (charging && !fired && held >= TAP_MS + holdMs()) {
                fired = true;
                charging = false;
                send(2);
            }
            return;
        }
        boolean tap = (downAt >= 0 && now - downAt < TAP_MS) || (downAt < 0 && pressed > 0);   // (or pressed and let go between two ticks)
        pressed = 0;
        if (tap && owns() && mc.screen == null) {
            if (ClientData.spirits.length == 0) PacketDistributor.sendToServer(new TechniquePayload(2));   // the server says why not
            else mc.setScreen(new WheelScreen());
        } else if (charging) send(0);
        downAt = -1;
        fired = charging = false;
    }

    static void send(int stage) {
        PacketDistributor.sendToServer(new ToolPayload(ToolPayload.SPIRIT_MASS, 0, stage));
    }

    /** The hold bar, under the crosshair. */
    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post event) {
        if (!charging) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        float f = progress();
        int w = 120, x = g.guiWidth() / 2 - w / 2, y = g.guiHeight() / 2 + 22;
        g.fill(x - 1, y - 1, x + w + 1, y + 6, 0xCC000000);
        g.fill(x, y, x + (int) (w * f), y + 5, f >= 1 ? 0xFFFFD0FF : 0xFFA040E0);
        float secs = (1 - f) * holdMs() / 1000f;
        g.drawCenteredString(mc.font, String.format("Releasing all %d curses  %.1fs", ClientData.spirits.length, secs), g.guiWidth() / 2, y + 9, 0xFFE0C8FF);
    }

    /** The release wheel. */
    public static class WheelScreen extends Screen {
        final List<CurseType> kinds = new ArrayList<>();
        final Map<CurseType, Integer> counts = new LinkedHashMap<>();
        int hover = -1;

        WheelScreen() {
            super(Component.literal("Release"));
            for (int o : ClientData.spirits) {
                CurseType t = CurseType.values()[o];
                counts.merge(t, 1, Integer::sum);
            }
            kinds.addAll(counts.keySet());
            kinds.sort((a, b) -> a.grade != b.grade ? Integer.compare(b.grade, a.grade) : a.displayName.compareTo(b.displayName));
        }

        static int maxOut() {
            int grade = ClientData.grade();
            return 1 + (grade >= 2 ? 1 : 0) + (grade >= Grades.SPECIAL ? 1 : 0);
        }

        int radius() {
            return Math.min(110, Math.min(width, height) / 2 - 20);
        }

        int sliceAt(double mx, double my) {
            double dx = mx - width / 2.0, dy = my - height / 2.0, dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < radius() * 0.40 || dist > radius() * 1.15 || kinds.isEmpty()) return -1;
            double a = Math.atan2(dy, dx) + Math.PI / 2;   // 0 at the top, clockwise
            if (a < 0) a += Math.PI * 2;
            return (int) (a / (Math.PI * 2 / kinds.size())) % kinds.size();
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            int i = sliceAt(mx, my);
            if (i >= 0 && button == 0) {
                PacketDistributor.sendToServer(new ToolPayload(ToolPayload.SPIRIT_RELEASE, 0, kinds.get(i).ordinal()));
                if (minecraft != null && minecraft.player != null) minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 0.8f);
                onClose();
                return true;
            }
            if (i < 0) {
                onClose();
                return true;
            }
            return super.mouseClicked(mx, my, button);
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (ClientSetup.TECHNIQUE_KEYS[2].matches(key, scan)) {   // V again closes it
                onClose();
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
            g.fill(0, 0, width, height, 0x60000000);   // dim, but keep the world visible: it doesn't pause
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            super.render(g, mx, my, pt);
            hover = sliceAt(mx, my);
            int cx = width / 2, cy = height / 2, r = radius();
            int n = kinds.size();
            double step = Math.PI * 2 / n;
            boolean full = ClientData.spiritOut >= maxOut();

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            Matrix4f m = g.pose().last().pose();
            var b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < n; i++) {
                int col = i == hover ? (full ? 0xC0703040 : 0xD08A4CD0) : (i % 2 == 0 ? 0xB0241634 : 0xB02E1C42);
                int segs = Math.max(4, 48 / n);
                for (int s = 0; s < segs; s++) {
                    double a0 = i * step + s * step / segs - Math.PI / 2, a1 = i * step + (s + 1) * step / segs - Math.PI / 2;
                    float ri = r * 0.42f, ro = r;
                    quad(b, m, cx, cy, a0, a1, ri, ro, col);
                }
                // a thin divider
                double a = i * step - Math.PI / 2;
                quad(b, m, cx, cy, a - 0.006, a + 0.006, r * 0.42f, r, 0xFF5A3A80);
            }
            BufferUploader.drawWithShader(b.buildOrThrow());
            RenderSystem.enableCull();
            RenderSystem.disableBlend();

            // labels: smaller with many slices, and cut down to what fits the slice
            float ts = n > 10 ? 0.6f : n > 6 ? 0.75f : 1f;
            double arc = 2 * Math.PI * r * 0.71 / n;   // room along the ring, in screen px
            int room = (int) Math.max(24, Math.min(r * 0.6, arc * 1.15) / ts);
            for (int i = 0; i < n; i++) {
                CurseType t = kinds.get(i);
                double a = (i + 0.5) * step - Math.PI / 2;
                float lx = cx + (float) (Math.cos(a) * r * 0.71), ly = cy + (float) (Math.sin(a) * r * 0.71);
                String name = t.displayName;
                if (font.width(name) > room) name = name.split("[ -]")[0];
                if (font.width(name) > room) name = font.plainSubstrByWidth(name, room - font.width(".")) + ".";
                g.pose().pushPose();
                g.pose().translate(lx, ly, 0);
                g.pose().scale(ts, ts, 1);
                g.drawCenteredString(font, name, 0, -9, i == hover ? 0xFFFFFFFF : 0xFFD7BFFF);
                g.drawCenteredString(font, "x" + counts.get(t), 0, 1, 0xFFA890C8);
                g.pose().popPose();
            }

            // the middle: what you're pointing at
            float cs = Math.min(1f, r * 0.8f / 80f);
            g.pose().pushPose();
            g.pose().translate(cx, cy, 0);
            g.pose().scale(cs, cs, 1);
            if (hover >= 0) {
                CurseType t = kinds.get(hover);
                g.drawCenteredString(font, t.displayName, 0, -16, 0xFFFFFFFF);
                g.drawCenteredString(font, Grades.NAMES[t.grade], 0, -5, 0xFFB8A0D8);
                g.drawCenteredString(font, (10 + t.grade * 10) + " CE", 0, 5, 0xFF7FB2FF);
            } else {
                g.drawCenteredString(font, "Release", 0, -16, 0xFFFFFFFF);
                g.drawCenteredString(font, ClientData.spirits.length + "/" + SpiritManipulation.capacity(ClientData.grade()) + " held", 0, -5, 0xFFB8A0D8);
            }
            g.drawCenteredString(font, full ? "out " + ClientData.spiritOut + "/" + maxOut() + " (full)" : "out " + ClientData.spiritOut + "/" + maxOut(), 0, 16, full ? 0xFFFF7070 : 0xFF8F80A8);
            g.pose().popPose();
            g.drawCenteredString(font, "Click a curse to release it.  Hold V (10s) to release them all.", cx, cy + r + 12, 0xFFA0A0A0);
        }

        static void quad(com.mojang.blaze3d.vertex.BufferBuilder b, Matrix4f m, int cx, int cy, double a0, double a1, float ri, float ro, int col) {
            float x0i = cx + (float) Math.cos(a0) * ri, y0i = cy + (float) Math.sin(a0) * ri;
            float x1i = cx + (float) Math.cos(a1) * ri, y1i = cy + (float) Math.sin(a1) * ri;
            float x0o = cx + (float) Math.cos(a0) * ro, y0o = cy + (float) Math.sin(a0) * ro;
            float x1o = cx + (float) Math.cos(a1) * ro, y1o = cy + (float) Math.sin(a1) * ro;
            b.addVertex(m, x0i, y0i, 0).setColor(col);
            b.addVertex(m, x1o, y1o, 0).setColor(col);
            b.addVertex(m, x0o, y0o, 0).setColor(col);
            b.addVertex(m, x0i, y0i, 0).setColor(col);
            b.addVertex(m, x1i, y1i, 0).setColor(col);
            b.addVertex(m, x1o, y1o, 0).setColor(col);
        }
    }

    private SpiritWheel() {}
}
