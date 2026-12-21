package com.jacob.jjk.client;

import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.tool.BatchTwoItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Crosshair readouts for the hold-and-release tools: Quick Draw's closing ring, Yuta's charge, Dragon-Bone's stored force. */
public final class ToolHud {
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.options.hideGui) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        float pt = delta.getGameTimeDeltaPartialTick(true);
        com.jacob.jjk.client.qte.ParryQte.render(g, cx, cy);
        com.jacob.jjk.client.qte.UnravelQte.render(g, cx, cy);
        StunClient.render(g, cx, cy, pt);
        PrisonClient.render(g, cx, cy, pt);
        if (p.isUsingItem() && p.getUseItem().is(ModItems.SPLIT_SOUL_KATANA.get())) {
            float t = p.getTicksUsingItem() + pt;
            int ring = BatchTwoItems.SplitSoulKatana.RING_TICKS;
            float r = 8 + 44 * Math.max(0, 1 - t / ring);
            boolean now = Math.abs(t - ring) <= 1.2f;
            boolean late = t > ring * 2;
            circle(g, cx, cy, 8, now ? 0xFF7FF0FF : 0xFFFFC94D, 48);
            if (t <= ring + 1.2f) circle(g, cx, cy, r, now ? 0xFFFFFFFF : 0xCCE0F0FF, 64);
            String label = now ? "DRAW" : late ? "too late" : t > ring ? "draw" : "";
            if (!label.isEmpty()) g.drawCenteredString(mc.font, label, cx, cy + 16, now ? 0xFF7FF0FF : 0xFF999999);
        } else if (p.isUsingItem() && p.getUseItem().is(ModItems.YUTA_KATANA.get())) {
            float t = p.getTicksUsingItem() + pt;
            int min = BatchTwoItems.YutaKatana.MIN_CHARGE, full = BatchTwoItems.YutaKatana.FULL_CHARGE;
            float k = Mth.clamp((t - min) / (full - min), 0, 1);
            circle(g, cx, cy, 14, 0x55B06CFF, 48);
            if (t >= min) arc(g, cx, cy, 14, k, k >= 1 ? 0xFFE0B0FF : 0xFFB06CFF);
            g.drawCenteredString(mc.font, t < min ? "charging..." : String.format("-%d CE", Math.round(20 + 20 * k)), cx, cy + 20, 0xFFC9A0FF);
        } else if (p.getMainHandItem().is(ModItems.DRAGON_BONE.get()) && ClientData.dragonCharge > 0) {
            int w = 50;
            float k = ClientData.dragonCharge / BatchTwoItems.DragonBone.MAX_CHARGE;
            g.fill(cx - w / 2 - 1, cy + 14, cx + w / 2 + 1, cy + 18, 0xAA000000);
            g.fill(cx - w / 2, cy + 15, cx - w / 2 + (int) (w * k), cy + 17, 0xFFFFB040);
            g.drawCenteredString(Minecraft.getInstance().font, "stored " + Math.round(ClientData.dragonCharge), cx, cy + 21, 0xFFFFC870);
        } else if (p.isUsingItem() && p.getUseItem().is(ModItems.MEIMEI_AXE.get())) {
            float t = p.getTicksUsingItem() + pt;
            int min = com.jacob.jjk.tool.BatchThree.MeiMeiAxe.MIN_CHARGE, full = com.jacob.jjk.tool.BatchThree.MeiMeiAxe.FULL_CHARGE;
            float k = Mth.clamp((t - min) / (full - min), 0, 1);
            circle(g, cx, cy, 15, 0x55C8CCD8, 48);
            if (t >= min) arc(g, cx, cy, 15, k, k >= 1 ? 0xFFFFFFFF : 0xFFC8CCD8);
            g.drawCenteredString(mc.font, t < min ? "winding..." : k >= 1 ? "FULL CLEAVE" : "cleave", cx, cy + 21, k >= 1 ? 0xFFFFFFFF : 0xFFB8BCC8);
        } else if (p.isUsingItem() && p.getUseItem().is(ModItems.KAMUTOKE.get())) {
            float t = p.getTicksUsingItem() + pt;
            int[] pulses = com.jacob.jjk.tool.BatchThree.Kamutoke.PULSES;
            for (int i = 0; i < 3; i++) {   // one pip per thunderclap
                int px = cx - 16 + i * 16;
                boolean lit = t >= pulses[i];
                g.fill(px - 3, cy + 16, px + 3, cy + 22, lit ? 0xFFFFD050 : 0x66403010);
                if (lit && t - pulses[i] < 4) g.fill(px - 5, cy + 14, px + 5, cy + 24, 0x55FFE080);
            }
            float d = t - pulses[2];
            if (t >= pulses[0] && d <= 1.5f) {
                float r = 8 + 44 * Mth.clamp(-d / (pulses[2] - pulses[0]), 0, 1);
                circle(g, cx, cy, 8, 0xFFFFD050, 48);
                circle(g, cx, cy, r, Math.abs(d) <= com.jacob.jjk.tool.BatchThree.Kamutoke.PERFECT_TOL ? 0xFFFFFFFF : 0xCCFFE6A0, 64);
            }
            String label = t < pulses[0] ? "the storm gathers..." : Math.abs(d) <= com.jacob.jjk.tool.BatchThree.Kamutoke.PERFECT_TOL ? "STRIKE"
                    : Math.abs(d) <= com.jacob.jjk.tool.BatchThree.Kamutoke.GOOD_TOL ? "strike" : d > 0 ? "too late" : "";
            if (!label.isEmpty()) g.drawCenteredString(mc.font, label, cx, cy + 28, label.equals("STRIKE") ? 0xFFFFF0A0 : 0xFFC0A060);
        } else if (p.getMainHandItem().is(ModItems.KASHIMO_STAFF.get())) {
            int st = com.jacob.jjk.client.fx.ClientFx.staticOf(p), max = com.jacob.jjk.tool.BatchThree.KashimoStaff.MAX_STACKS;
            for (int i = 0; i < max; i++) {   // five static pips
                int px = cx - 20 + i * 10, py = cy + 16;
                int col = i < st ? (st == max && (p.tickCount / 4) % 2 == 0 ? 0xFFFFFFFF : 0xFF8CE0FF) : 0x5530405A;
                g.fill(px - 2, py - 2, px + 2, py + 2, col);
                g.fill(px - 1, py - 3, px + 1, py + 3, col);
                g.fill(px - 3, py - 1, px + 3, py + 1, col);
            }
            if (st == max) g.drawCenteredString(mc.font, "DISCHARGE", cx, cy + 23, 0xFF8CE0FF);
        }
    }

    private static void circle(GuiGraphics g, int cx, int cy, float r, int color, int segs) {
        for (int i = 0; i < segs; i++) {
            double a = i * Math.PI * 2 / segs;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static void arc(GuiGraphics g, int cx, int cy, float r, float frac, int color) {
        int segs = 64;
        for (int i = 0; i < segs * frac; i++) {
            double a = -Math.PI / 2 + i * Math.PI * 2 / segs;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    private ToolHud() {}
}
