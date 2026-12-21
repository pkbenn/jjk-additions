package com.jacob.jjk.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Stands in for the screen while a HUD panel is laid out: the text and bars it's given are remembered, not drawn,
 * along with the box they cover. Then the whole panel is drawn where the config puts it (any corner, any size), on
 * a backdrop that fits it exactly.
 */
public final class HudRecorder extends GuiGraphics {
    private final List<Consumer<GuiGraphics>> ops = new ArrayList<>();
    private int minX, minY, maxX, maxY;

    public HudRecorder(Minecraft mc) {
        super(mc, mc.renderBuffers().bufferSource());
        reset();
    }

    public void reset() {
        ops.clear();
        minX = minY = Integer.MAX_VALUE;
        maxX = maxY = Integer.MIN_VALUE;
    }

    public boolean empty() {
        return ops.isEmpty();
    }

    /** The bottom edge of what's been laid out so far. */
    public int bottom() {
        return empty() ? 0 : maxY;
    }

    /** The left edge of what's been laid out so far. */
    public int left() {
        return empty() ? 0 : minX;
    }

    private void grow(int x0, int y0, int x1, int y1) {
        minX = Math.min(minX, Math.min(x0, x1));
        minY = Math.min(minY, Math.min(y0, y1));
        maxX = Math.max(maxX, Math.max(x0, x1));
        maxY = Math.max(maxY, Math.max(y0, y1));
    }

    @Override
    public int drawString(Font font, String text, int x, int y, int color, boolean shadow) {
        if (text == null || text.isEmpty()) return x;
        ops.add(g -> g.drawString(font, text, x, y, color, shadow));
        int w = font.width(text);
        grow(x, y, x + w + 1, y + font.lineHeight - 1);
        return x + w;
    }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int color) {
        ops.add(g -> g.fill(x0, y0, x1, y1, color));
        grow(x0, y0, x1, y1);
    }

    @Override
    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        ops.add(g -> g.fillGradient(x0, y0, x1, y1, top, bottom));
        grow(x0, y0, x1, y1);
    }

    /** Anything else (icons, scaled text): drawn as given, and counted as covering the box. */
    public void custom(int x0, int y0, int x1, int y1, Consumer<GuiGraphics> op) {
        ops.add(op);
        grow(x0, y0, x1, y1);
    }

    /** Draws the panel into the given corner, at the given scale, on a backdrop. */
    public void drawTo(GuiGraphics g, HudConfig.Anchor anchor, int offX, int offY, float scale, float background) {
        if (empty()) return;
        int pad = 3;
        int w = maxX - minX + pad * 2, h = maxY - minY + pad * 2;
        float sw = w * scale, sh = h * scale;
        boolean right = anchor == HudConfig.Anchor.TOP_RIGHT || anchor == HudConfig.Anchor.BOTTOM_RIGHT;
        boolean bottom = anchor == HudConfig.Anchor.BOTTOM_LEFT || anchor == HudConfig.Anchor.BOTTOM_RIGHT;
        float px = right ? g.guiWidth() - offX - sw : offX;
        float py = bottom ? g.guiHeight() - offY - sh : offY;
        px = Math.max(0, Math.min(px, g.guiWidth() - sw));   // never off screen, whatever the offsets say
        py = Math.max(0, Math.min(py, g.guiHeight() - sh));
        g.pose().pushPose();
        g.pose().translate(px, py, 0);
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(pad - minX, pad - minY, 0);
        int a = Math.round(Math.max(0f, Math.min(1f, background)) * 255);
        if (a > 0) g.fill(minX - pad, minY - pad, maxX + pad, maxY + pad, (a << 24) | 0x0A0C14);
        for (var op : ops) op.accept(g);
        g.pose().popPose();
    }
}
