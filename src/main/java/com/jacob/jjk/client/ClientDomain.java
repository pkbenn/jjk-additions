package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.fx.DomainScene;
import com.jacob.jjk.domain.DomainType;
import com.jacob.jjk.domain.Domains;
import com.jacob.jjk.network.DomainPayload;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Restriction;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** The client's view of domains: the HUD, the fog and colour inside one, and the fade as you're pulled in or out. */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class ClientDomain {
    public static int type = -1, left, burnout, domainCd, simpleCd;
    public static float barrier = 1;
    public static String owner = "";
    public static boolean simple;
    /** Reverse Cursed Technique: 0 not yet understood, 1 ready, 2 healing, 3 putting it out. */
    public static int rct;
    static long awakenAt = -1;

    public static void awakenFlash() {
        awakenAt = System.currentTimeMillis();
    }
    static long fadeAt = -1, overloadAt = -1, titleAt = -1;
    static int titleType = -1;
    /** Cracks across your view as the barrier holding you weakens: each a jagged line in from the edge of the screen. */
    static final java.util.List<float[]> CRACKS = new java.util.ArrayList<>();
    static long tremorAt = -1;
    static final java.util.Random CR = new java.util.Random();

    public static void tremor(float left) {
        tremorAt = System.currentTimeMillis();
        int want = (int) ((1 - left) * 14);
        while (CRACKS.size() < want) {   // points in 0..1 screen space
            int n = 6 + CR.nextInt(5);
            float[] pts = new float[n * 2];
            int edge = CR.nextInt(4);
            float x = edge == 0 ? 0 : edge == 1 ? 1 : CR.nextFloat(), y = edge == 2 ? 0 : edge == 3 ? 1 : CR.nextFloat();
            float dx = 0.5f - x, dy = 0.5f - y, len = (float) Math.sqrt(dx * dx + dy * dy);
            dx /= len;
            dy /= len;
            for (int i = 0; i < n; i++) {
                pts[i * 2] = x;
                pts[i * 2 + 1] = y;
                float step = 0.03f + CR.nextFloat() * 0.04f;
                x += (dx + (CR.nextFloat() - 0.5f) * 1.2f) * step;
                y += (dy + (CR.nextFloat() - 0.5f) * 1.2f) * step;
            }
            CRACKS.add(pts);
        }
    }

    static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int color) {
        int steps = (int) Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        for (int i = 0; i <= steps; i++) {
            float t = steps == 0 ? 0 : i / (float) steps;
            int x = (int) (x0 + (x1 - x0) * t), y = (int) (y0 + (y1 - y0) * t);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    public static void update(DomainPayload p) {
        int old = type;
        type = p.domain();
        left = p.left();
        barrier = p.barrier();
        owner = p.owner();
        burnout = p.burnout();
        domainCd = p.domainCd();
        simpleCd = p.simpleCd();
        simple = p.simple();
        rct = p.rct();
        if (type >= 0 && type != old) DomainScene.start(type);
    }

    public static void fade(int t) {
        fadeAt = System.currentTimeMillis();
        if (t >= 0) {
            titleAt = fadeAt + 500;
            titleType = t;
        }
    }

    public static void overload() {
        overloadAt = System.currentTimeMillis();
    }

    static boolean inDomain() {
        var mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Domains.DIM && type >= 0;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.isPaused() || mc.player == null || mc.level == null) return;
        if (left > 0) left--;
        if (burnout > 0) burnout--;
        if (domainCd > 0) domainCd--;
        if (ClientData.infinityCd > 0) ClientData.infinityCd--;
        if (simpleCd > 0) simpleCd--;
        if (inDomain()) DomainScene.tick(mc.level, mc.player, DomainType.byId(type));
        com.jacob.jjk.client.fx.DomainFx.tickDomes(mc.level);
        com.jacob.jjk.client.fx.RctFx.tick(mc.level);
    }

    @SubscribeEvent
    public static void onFog(ViewportEvent.RenderFog event) {
        if (!inDomain()) return;
        float far = switch (DomainType.byId(type)) {
            case INFINITE_VOID -> 100;
            case COFFIN_OF_THE_IRON_MOUNTAIN -> 72;
            case CHIMERA_SHADOW_GARDEN -> 46;
            case SELF_EMBODIMENT_OF_PERFECTION -> 40;
            case TIME_CELL_MOON_PALACE -> 110;
            case IDLE_DEATH_GAMBLE -> 70;
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> 150;
            case CANOPY_OF_TEN_THOUSAND_ROOTS -> 60;
            case MAW_OF_THE_CHARNEL_PIT -> 56;
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> 80;
        };
        event.setNearPlaneDistance(far * 0.2f);
        event.setFarPlaneDistance(far);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!inDomain()) return;
        var mc = Minecraft.getInstance();
        float t = (float) (mc.level.getGameTime() + event.getPartialTick());
        float r, g, b;
        switch (DomainType.byId(type)) {
            case INFINITE_VOID -> { r = 0.01f; g = 0.015f; b = 0.04f; }
            case COFFIN_OF_THE_IRON_MOUNTAIN -> { float k = 0.5f + 0.5f * Mth.sin(t * 0.05f); r = 0.30f + 0.05f * k; g = 0.07f + 0.02f * k; b = 0.02f; }
            case CHIMERA_SHADOW_GARDEN -> { r = 0.04f; g = 0.015f; b = 0.07f; }
            case SELF_EMBODIMENT_OF_PERFECTION -> {
                float beat = (float) Math.pow(Math.max(0, Mth.sin(t * 0.2f)), 6);
                r = 0.15f + 0.06f * beat; g = 0.02f; b = 0.05f;
            }
            case IDLE_DEATH_GAMBLE -> {   // a dark hall washed in slowly cycling neon
                float k = 0.5f + 0.5f * Mth.sin(t * 0.04f);
                r = 0.05f + 0.04f * k; g = 0.03f + 0.03f * (1 - k); b = 0.09f + 0.03f * k;
            }
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> { r = 0.62f; g = 0.82f; b = 0.88f; }   // a bright sea haze
            case CANOPY_OF_TEN_THOUSAND_ROOTS -> { r = 0.12f; g = 0.18f; b = 0.07f; }
            case MAW_OF_THE_CHARNEL_PIT -> { float k = 0.5f + 0.5f * Mth.sin(t * 0.035f); r = 0.16f + 0.05f * k; g = 0.03f; b = 0.04f; }
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> { r = 0.42f; g = 0.30f; b = 0.38f; }
            default -> { r = 0.03f; g = 0.05f; b = 0.14f; }
        }
        event.setRed(r);
        event.setGreen(g);
        event.setBlue(b);
    }

    // ---------------------------------------------------------------- HUD

    public static void render(GuiGraphics g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        int w = g.guiWidth(), h = g.guiHeight();
        long ms = System.currentTimeMillis();
        Font font = mc.font;
        if (overloadAt > 0 && ms - overloadAt < 350) {   // the Void: a flood of white
            int a = (int) (170 * (1 - (ms - overloadAt) / 350f));
            g.fill(0, 0, w, h, (a << 24) | 0xF0F4FF);
        }
        GambleClient.render(g);
        if (!inDomain()) CRACKS.clear();
        if (inDomain() && !CRACKS.isEmpty()) {   // the barrier cracking all round you
            float flash = tremorAt > 0 ? Math.max(0, 1 - (ms - tremorAt) / 400f) : 0;
            int a = (int) (150 + 105 * flash);
            int col = (a << 24) | 0xF4F6FF, shade = (a / 2 << 24);
            for (float[] c : CRACKS)
                for (int i = 0; i + 3 < c.length; i += 2) {
                    line(g, c[i] * w + 1, c[i + 1] * h + 1, c[i + 2] * w + 1, c[i + 3] * h + 1, shade);
                    line(g, c[i] * w, c[i + 1] * h, c[i + 2] * w, c[i + 3] * h, col);
                    line(g, c[i] * w + 1, c[i + 1] * h, c[i + 2] * w + 1, c[i + 3] * h, col);
                }
            if (flash > 0) g.fill(0, 0, w, h, ((int) (60 * flash) << 24) | 0xFFFFFF);
        }
        if (inDomain()) {
            DomainType t = DomainType.byId(type);
            String name = t.displayName.toUpperCase();
            int accent = 0xFF000000 | t.accent;
            boolean mine = mc.player.getGameProfile().getName().equals(owner);
            // a curse's domain: its boss bar is at the top of the screen, so the domain's name goes under it
            int top = 6 + 19 * bossBars(mc);   // under any boss bars (a curse's own, for one)
            g.drawCenteredString(font, name, w / 2, top, accent);
            if (!mine) g.drawCenteredString(font, owner + "'s domain", w / 2, top + 10, 0xFFAAAAAA);
            int bw = 120, x0 = w / 2 - bw / 2, y0 = top + (mine ? 12 : 22);
            float f = left / (float) t.duration;
            g.fill(x0, y0, x0 + bw, y0 + 3, 0x80000000);
            g.fill(x0, y0, x0 + (int) (bw * f), y0 + 3, accent);
            if (barrier < 0.999f) {
                g.fill(x0, y0 + 5, x0 + bw, y0 + 7, 0x80000000);
                g.fill(x0, y0 + 5, x0 + (int) (bw * barrier), y0 + 7, barrier < 0.3f ? 0xFFFF5040 : 0xFFE0E0E0);
                g.drawCenteredString(font, "barrier", w / 2, y0 + 9, 0xFF888888);
            }
            if (!mine && !simple && ClientData.restriction != Restriction.PHYSICAL.ordinal()) {
                g.drawCenteredString(font, "SURE-HIT", w / 2, h / 2 + 30, (ms / 300) % 2 == 0 ? 0xFFFF4040 : 0xFFB02020);
                if (t == DomainType.COFFIN_OF_THE_IRON_MOUNTAIN) {   // the heat: glowing edges that pulse
                    int a = (int) (90 + 50 * Mth.sin(ms / 160f));
                    int c = (a << 24) | 0xFF5010;
                    g.fillGradient(0, 0, w, 50, c, 0x00FF5010);
                    g.fillGradient(0, h - 50, w, h, 0x00FF5010, c);
                }
            }
        }
        if (fadeAt > 0) {
            long dt = ms - fadeAt;
            if (dt < 900) g.fill(0, 0, w, h, ((int) (255 * Math.min(1, 1.6f * (1 - dt / 900f))) << 24));
            else fadeAt = -1;
        }
        if (rct >= 2) {   // warm light at the edges while it works
            int a = (int) (40 + 25 * Mth.sin(ms / 300f));
            int c = (a << 24) | 0xFFD890;
            g.fillGradient(0, 0, w, 40, c, 0x00FFD890);
            g.fillGradient(0, h - 40, w, h, 0x00FFD890, c);
        }
        if (awakenAt > 0 && ms - awakenAt < 1200) {
            float f = 1 - (ms - awakenAt) / 1200f;
            g.fill(0, 0, w, h, ((int) (200 * f * f) << 24) | 0xFFF4DC);
        }
        renderTitle(g, font, w, h, ms);
        if (com.jacob.jjk.client.hud.HudConfig.keyHints() == com.jacob.jjk.client.hud.HudConfig.KeyHints.BOTTOM_RIGHT
                && !com.jacob.jjk.client.puppet.CockpitHud.active()) {   // on their own in the corner (otherwise they're in the HUD panel)
            if (hintRec == null) hintRec = new com.jacob.jjk.client.hud.HudRecorder(mc);
            hintRec.reset();
            keyHints(hintRec, font, 0, 0);
            hintRec.drawTo(g, com.jacob.jjk.client.hud.HudConfig.Anchor.BOTTOM_RIGHT, 4, 4, com.jacob.jjk.client.hud.HudConfig.classicScale(),
                    com.jacob.jjk.client.hud.HudConfig.background());
        }
    }

    private static java.lang.reflect.Field bossEvents;

    /** How many boss bars are showing at the top of the screen. */
    static int bossBars(net.minecraft.client.Minecraft mc) {
        try {
            if (bossEvents == null) {
                bossEvents = net.minecraft.client.gui.components.BossHealthOverlay.class.getDeclaredField("events");
                bossEvents.setAccessible(true);
            }
            return Math.min(4, ((java.util.Map<?, ?>) bossEvents.get(mc.gui.getBossOverlay())).size());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return mc.getConnection() != null && mc.getConnection().getPlayerInfo(owner) == null ? 1 : 0;
        }
    }

    /** The title card as a domain takes you: letterbox bars slide in, lines draw outward, and its name. */
    static void renderTitle(GuiGraphics g, Font font, int w, int h, long ms) {
        if (titleAt < 0 || ms < titleAt) return;
        float t = (ms - titleAt) / 1000f, len = 4.2f;
        if (t > len) {
            titleAt = -1;
            return;
        }
        DomainType d = DomainType.byId(titleType);
        if (d == null) return;
        float in = Mth.clamp(t / 0.35f, 0, 1), out = Mth.clamp((len - t) / 0.8f, 0, 1), k = Math.min(in, out);
        float ease = 1 - (1 - k) * (1 - k) * (1 - k);
        int bar = (int) (h * 0.11f * ease);
        g.fill(0, 0, w, bar, 0xF0000000);
        g.fill(0, h - bar, w, h, 0xF0000000);
        int a = (int) (255 * k);
        if (a < 8) return;
        int cy = (int) (h * 0.36f);
        int accent = (a << 24) | d.accent, white = (a << 24) | 0xFFFFFF;
        float grow = 1 - (float) Math.pow(1 - Mth.clamp(t / 0.7f, 0, 1), 3);
        int half = (int) (130 * grow);
        g.fill(w / 2 - half, cy - 15, w / 2 + half, cy - 14, accent);
        g.fill(w / 2 - half, cy + 23, w / 2 + half, cy + 24, accent);
        String small = "D O M A I N   E X P A N S I O N";
        g.drawCenteredString(font, small, w / 2, cy - 27, accent);
        g.pose().pushPose();
        float sc = 2.2f + 0.15f * (1 - grow);
        g.pose().translate(w / 2f, cy + 4, 0);
        g.pose().scale(sc, sc, 1);
        g.drawCenteredString(font, d.displayName, 0, -4, white);
        g.pose().popPose();
    }

    private static com.jacob.jjk.client.hud.HudRecorder hintRec;

    /** The Reverse Cursed Technique and Domain keys, two rows from (x, y): what they do and whether they're ready. */
    /** The two always-there keys (RCT, Domain / Simple Domain) as data for the HUD: {key, name, status, colour, icon}. */
    public static java.util.List<Object[]> hints() {
        var out = new java.util.ArrayList<Object[]>();
        var mc = Minecraft.getInstance();
        if (ClientData.restriction == Restriction.PHYSICAL.ordinal() || mc.player == null) return out;
        int grade = ClientData.grade();
        String rk = ClientSetup.RCT_KEY.getTranslatedKeyMessage().getString();
        String rs;
        int rc;
        if (grade < com.jacob.jjk.sorcery.Rct.MIN_GRADE) { rs = "Grade 1"; rc = 0xFF555555; }
        else if (rct == 0) { rs = "not understood"; rc = 0xFF666666; }
        else if (rct == 3) { rs = "OUTPUT"; rc = 0xFFFFFFFF; }
        else if (rct == 2) { rs = String.format("+%.1f HP/s", com.jacob.jjk.sorcery.Rct.rate(grade, ClientData.sixEyes)); rc = 0xFFFFD890; }
        else { rs = "hold"; rc = 0xFFE8D8B0; }
        out.add(new Object[]{rk, "Reverse Cursed T.", rs, rc, "rct"});
        String key = ClientSetup.TECHNIQUE_KEYS[4].getTranslatedKeyMessage().getString();
        DomainType t = DomainType.of(Innate.byId(ClientData.innate));
        String label, status;
        int color;
        if (t == null) {
            label = "Simple Domain";
            if (grade < 2) { status = "Grade 2"; color = 0xFF555555; }
            else if (simple) { status = "ACTIVE"; color = 0xFF9FE6FF; }
            else if (simpleCd > 0) { status = String.format("%.1fs", simpleCd / 20f); color = 0xFFAAAAAA; }
            else { status = "ready"; color = 0xFFDDDDDD; }
            out.add(new Object[]{key, label, status, color, "simple_domain"});
        } else {
            label = domainLabel(t);
            boolean caught = type >= 0 && !mc.player.getGameProfile().getName().equals(owner);
            if (grade < 3) { status = "Grade 1"; color = 0xFF555555; }
            else if (burnout > 0) { status = "burnt out " + (burnout + 19) / 20 + "s"; color = 0xFF666666; }
            else if (domainCd > 0) { int s = (domainCd + 19) / 20; status = String.format("%d:%02d", s / 60, s % 60); color = 0xFF888888; }
            else if (t.lastResort && !caught && mc.player.getHealth() > mc.player.getMaxHealth() * Domains.LOW_HP) { status = "below 50% HP"; color = 0xFF888888; }
            else if (ClientData.energy < ClientData.maxEnergy * domainCost(t)) { status = Math.round(domainCost(t) * 100) + "% CE"; color = 0xFF6080C0; }
            else { status = caught ? "CLASH" : "READY"; color = ((System.currentTimeMillis() / 400) % 2 == 0) ? (0xFF000000 | t.accent) : 0xFFFFFFFF; }
            out.add(new Object[]{key, label, status, color, "domain"});
        }
        String[] inf = infinityStatus();
        if (inf != null) out.add(new Object[]{ClientSetup.INFINITY_KEY.getTranslatedKeyMessage().getString(), "Infinity", inf[0], Integer.parseUnsignedInt(inf[1], 16), "infinity"});
        return out;
    }

    /** The domain's name on the HUD, with its mastery: "Domain Expansion", "Domain Exp. III", "Perfected Domain". */
    static String domainLabel(DomainType t) {
        int lvl = com.jacob.jjk.domain.DomainMastery.level(ClientData.domainMastery);
        String base = t == DomainType.IDLE_DEATH_GAMBLE ? "Idle Death Gamble" : "Domain Expansion";
        if (lvl == 0) return base;
        if (lvl == com.jacob.jjk.domain.DomainMastery.PERFECTED) return t == DomainType.IDLE_DEATH_GAMBLE ? "Perfected Gamble" : "Perfected Domain";
        return (t == DomainType.IDLE_DEATH_GAMBLE ? "Death Gamble " : "Domain Exp. ") + new String[]{"", "I", "II", "III", "IV"}[lvl];
    }

    static float domainCost(DomainType t) {
        return com.jacob.jjk.domain.DomainMastery.cost(t, com.jacob.jjk.domain.DomainMastery.level(ClientData.domainMastery), false);
    }

    static void keyHints(GuiGraphics g, Font font, int x, int y) {
        var mc = Minecraft.getInstance();
        if (ClientData.restriction == Restriction.PHYSICAL.ordinal()) return;
        String key = ClientSetup.TECHNIQUE_KEYS[4].getTranslatedKeyMessage().getString();
        DomainType t = DomainType.of(Innate.byId(ClientData.innate));
        int grade = ClientData.grade();
        String label, status;
        int color;
        if (t == null) {
            label = "[" + key + "] Simple Domain";
            if (grade < 2) { status = "Grade 2"; color = 0xFF555555; }
            else if (simple) { status = "ACTIVE"; color = 0xFF9FE6FF; }
            else if (simpleCd > 0) { status = String.format("%.1fs", simpleCd / 20f); color = 0xFFAAAAAA; }
            else { status = "ready"; color = 0xFFDDDDDD; }
        } else {
            label = "[" + key + "] " + domainLabel(t);
            boolean caught = type >= 0 && !mc.player.getGameProfile().getName().equals(owner);
            if (grade < 3) { status = "Grade 1"; color = 0xFF555555; }
            else if (burnout > 0) { status = "burnt out " + (burnout + 19) / 20 + "s"; color = 0xFF666666; }
            else if (domainCd > 0) { int s = (domainCd + 19) / 20; status = String.format("%d:%02d", s / 60, s % 60); color = 0xFF888888; }
            else if (t.lastResort && !caught && mc.player.getHealth() > mc.player.getMaxHealth() * Domains.LOW_HP) { status = "below 50% HP"; color = 0xFF888888; }
            else if (ClientData.energy < ClientData.maxEnergy * domainCost(t)) { status = Math.round(domainCost(t) * 100) + "% CE"; color = 0xFF6080C0; }
            else { status = caught ? "CLASH" : "READY"; color = ((System.currentTimeMillis() / 400) % 2 == 0) ? (0xFF000000 | t.accent) : 0xFFFFFFFF; }
        }
        g.drawString(font, label, x, y + 10, 0xFFCCCCCC, true);
        g.drawString(font, status, x + font.width(label + "  "), y + 10, color, true);
        // Reverse Cursed Technique
        String rk = ClientSetup.RCT_KEY.getTranslatedKeyMessage().getString();
        String rl = "[" + rk + "] Reverse Cursed Technique", rs;
        int rc;
        if (grade < com.jacob.jjk.sorcery.Rct.MIN_GRADE) { rs = "Grade 1"; rc = 0xFF555555; }
        else if (rct == 0) { rs = "not yet understood"; rc = 0xFF666666; }
        else if (rct == 3) { rs = "OUTPUT"; rc = 0xFFFFFFFF; }
        else if (rct == 2) { rs = String.format("+%.1f HP/s", com.jacob.jjk.sorcery.Rct.rate(grade, ClientData.sixEyes)); rc = 0xFFFFD890; }
        else { rs = "hold"; rc = 0xFFE8D8B0; }
        g.drawString(font, rl, x, y, 0xFFCCCCCC, true);
        g.drawString(font, rs, x + font.width(rl + "  "), y, rc, true);
        String[] inf = infinityStatus();
        if (inf != null) {
            String il = "[" + ClientSetup.INFINITY_KEY.getTranslatedKeyMessage().getString() + "] Infinity";
            g.drawString(font, il, x, y + 20, 0xFFCCCCCC, true);
            g.drawString(font, inf[0], x + font.width(il + "  "), y + 20, Integer.parseUnsignedInt(inf[1], 16), true);
        }
    }

    /** Infinity's HUD status (Limitless only): {text, ARGB hex}, or null for other techniques. */
    static String[] infinityStatus() {
        if (Innate.byId(ClientData.innate) != Innate.LIMITLESS || ClientData.restriction != Restriction.NONE.ordinal()) return null;
        if (!ClientData.sixEyes && ClientData.grade() < com.jacob.jjk.sorcery.Infinity.MIN_GRADE_BLIND) return new String[]{"Grade 2", "FF555555"};
        if (ClientData.infinity) return ClientData.sixEyes ? new String[]{"ON", (System.currentTimeMillis() / 600) % 2 == 0 ? "FF9FE6FF" : "FFFFFFFF"}
                : new String[]{"ON -" + Math.round(com.jacob.jjk.sorcery.Infinity.UPKEEP_BLIND) + "/s", "FFFFB040"};
        if (ClientData.infinityCd > 0) return new String[]{"broken " + (ClientData.infinityCd + 19) / 20 + "s", "FF557788"};
        return new String[]{"off", "FFAAAAAA"};
    }

    private ClientDomain() {}
}
