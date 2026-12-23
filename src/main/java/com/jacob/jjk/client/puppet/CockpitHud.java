package com.jacob.jjk.client.puppet;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.ClientData;
import com.jacob.jjk.client.ClientSetup;
import com.jacob.jjk.puppet.MechEntity;
import com.jacob.jjk.puppet.PuppetEntity;
import com.jacob.jjk.sorcery.Grades;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Set;

/**
 * Piloting the mech in first person: you're looking out through its canopy. A frame of struts and a dashboard, and
 * over it the live readouts: integrity and cursed energy (with how long the energy lasts) on the left screen, the
 * weapons and their cooldowns on the right, a compass across the top, and a reticle with a rangefinder that names
 * what it's on. The screen flashes when the mech is hit, warns when it's running low, and boots up as it assembles.
 * The usual hearts, hotbar and hand are hidden while it's up.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class CockpitHud {
    static final ResourceLocation FRAME = JJKMod.id("textures/gui/mech_cockpit.png");
    static final int TEX_W = 1280, TEX_H = 720;
    // layout, as fractions of the screen (the frame texture is drawn to the same numbers: curses/cockpit_hud.py)
    static final float[] LEFT = {0.035f, 0.83f, 0.30f, 0.975f}, RIGHT = {0.70f, 0.83f, 0.965f, 0.975f}, COMPASS = {0.37f, 0.012f, 0.63f, 0.07f};
    static final int CYAN = 0xFF6EBEFF, CYAN_DIM = 0xFF2E5A88, WHITE = 0xFFE6ECF4, GRAY = 0xFF8A94A6, RED = 0xFFFF4A4A, AMBER = 0xFFFFB040, GREEN = 0xFF60E090;
    static final Set<ResourceLocation> HIDDEN = Set.of(VanillaGuiLayers.HOTBAR, VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.FOOD_LEVEL, VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.EXPERIENCE_LEVEL,
            VanillaGuiLayers.AIR_LEVEL, VanillaGuiLayers.CROSSHAIR, VanillaGuiLayers.SELECTED_ITEM_NAME, VanillaGuiLayers.JUMP_METER);

    static float lastHp = -1;
    static int flash;
    static int lastMech = -1;

    /** In the cockpit, looking out (first person, HUD showing)? */
    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getVehicle() instanceof MechEntity && mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui;
    }

    static MechEntity mech() {
        var p = Minecraft.getInstance().player;
        return p != null && p.getVehicle() instanceof MechEntity m ? m : null;
    }

    @SubscribeEvent
    public static void hideVanilla(RenderGuiLayerEvent.Pre event) {
        if (HIDDEN.contains(event.getName()) && active()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideHand(RenderHandEvent event) {
        if (active()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        MechEntity m = mech();
        if (m == null) {
            lastHp = -1;
            lastMech = -1;
            return;
        }
        if (m.getId() != lastMech) {
            lastMech = m.getId();
            lastHp = m.getHealth();
        }
        if (m.getHealth() < lastHp - 0.01f) flash = 12;   // hit: the screen flashes red
        lastHp = m.getHealth();
        if (flash > 0) flash--;
    }

    // ---------------------------------------------------------------- drawing

    public static void render(GuiGraphics g, DeltaTracker delta) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        MechEntity m = mech();
        if (m == null) return;
        Font font = mc.font;
        int w = g.guiWidth(), h = g.guiHeight();
        float pt = delta.getGameTimeDeltaPartialTick(true);
        long time = mc.level.getGameTime();
        boolean blink = (time / 6) % 2 == 0;

        if (flash > 0) {   // hit
            int a = (int) (flash / 12f * 90);
            g.fillGradient(0, 0, w, h / 3, (a << 24) | 0xC01010, 0x00C01010);
            g.fillGradient(0, h * 2 / 3, w, h, 0x00C01010, (a << 24) | 0xC01010);
        }
        RenderSystem.enableBlend();
        g.blit(FRAME, 0, 0, w, h, 0, 0, TEX_W, TEX_H, TEX_W, TEX_H);
        RenderSystem.disableBlend();

        compass(g, font, w, h, mc.player.getViewYRot(pt), m);
        reticle(g, font, w, h, m, pt);
        left(g, font, w, h, m);
        right(g, font, w, h, m);

        // warnings, centred above the dash
        int wy = (int) (h * 0.72f);
        float hp = m.getHealth() / m.getMaxHealth();
        float ce = ClientData.maxEnergy > 0 ? ClientData.energy / ClientData.maxEnergy : 0;
        if (m.charge() > 0) center(g, font, "CHARGING", w / 2, wy, CYAN, 1f);
        else if (hp < 0.25f && blink) center(g, font, "! INTEGRITY CRITICAL !", w / 2, wy, RED, 1f);
        else if (ce < 0.2f && blink) center(g, font, "! LOW CURSED ENERGY !", w / 2, wy, AMBER, 1f);

        if (m.assembling()) boot(g, font, w, h, m, time, pt);
    }

    /** The heading strip in the housing at the top, with speed and altitude under it. */
    static void compass(GuiGraphics g, Font font, int w, int h, float yaw, MechEntity m) {
        int x0 = (int) (COMPASS[0] * w), y0 = (int) (COMPASS[1] * h), x1 = (int) (COMPASS[2] * w), y1 = (int) (COMPASS[3] * h);
        int cx = (x0 + x1) / 2, span = x1 - x0;
        float heading = Mth.positiveModulo(yaw + 180f, 360f);   // 0 = north, clockwise (Minecraft's yaw 0 faces south)
        g.enableScissor(x0, y0, x1, y1);
        for (int deg = -90; deg <= 450; deg += 15) {
            float off = Mth.wrapDegrees(deg - heading);
            if (Math.abs(off) > 100) continue;
            int x = cx + (int) (off / 100f * span / 2);
            int d = Math.floorMod(deg, 360);
            String label = switch (d) {
                case 0 -> "N"; case 45 -> "NE"; case 90 -> "E"; case 135 -> "SE"; case 180 -> "S"; case 225 -> "SW"; case 270 -> "W"; case 315 -> "NW";
                default -> null;
            };
            if (label != null) {
                g.fill(x, y1 - 5, x + 1, y1 - 1, CYAN);
                small(g, font, label, x - (int) (font.width(label) * 0.8f / 2), y0 + 2, label.equals("N") ? RED : label.length() > 1 ? GRAY : WHITE, 0.8f);
            } else g.fill(x, y1 - 3, x + 1, y1 - 1, d % 45 == 0 ? CYAN : CYAN_DIM);
        }
        g.disableScissor();
        g.fill(cx, y0, cx + 1, y1, AMBER);
        double speed = Math.sqrt(m.getDeltaMovement().horizontalDistanceSqr()) * 20;
        String s = String.format("HDG %03d   SPD %.1f m/s   ALT %d", Math.round(heading) % 360, speed, (int) m.getY());
        small(g, font, s, cx - (int) (font.width(s) * 0.65f / 2), y1 + 3, GRAY, 0.65f);
    }

    /** Brackets and a ring of dots that fill as the cannon charges; a rangefinder naming what it's on. */
    static void reticle(GuiGraphics g, Font font, int w, int h, MechEntity m, float pt) {
        var p = Minecraft.getInstance().player;
        int cx = w / 2, cy = h / 2;
        // what's under the reticle (out to 96 blocks)
        Vec3 eye = p.getEyePosition(pt), look = p.getViewVector(pt);
        Vec3 end = eye.add(look.scale(96));
        var block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double dist = block.getType() == HitResult.Type.MISS ? -1 : block.getLocation().distanceTo(eye);
        Vec3 reach = dist < 0 ? end : block.getLocation();
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(p, eye, reach, new AABB(eye, reach).inflate(1.5),
                e -> e != m && e != p && e.isPickable() && !(e instanceof PuppetEntity pu && p.getUUID().equals(pu.ownerId())), eye.distanceToSqr(reach));
        LivingEntity target = eh != null && eh.getEntity() instanceof LivingEntity le ? le : null;
        if (target != null) dist = eh.getLocation().distanceTo(eye);
        int col = target != null ? RED : CYAN;

        int r = 9, L = 4;   // corner brackets
        for (int sx : new int[]{-1, 1})
            for (int sy : new int[]{-1, 1}) {
                int x = cx + sx * r, y = cy + sy * r;
                g.fill(Math.min(x, x - sx * L), y, Math.max(x, x - sx * L) + 1, y + 1, col);
                g.fill(x, Math.min(y, y - sy * L), x + 1, Math.max(y, y - sy * L) + 1, col);
            }
        g.fill(cx, cy, cx + 1, cy + 1, col);
        int dots = 16;
        float charged = m.charge() > 0 ? 1f - m.charge() / (float) (MechEntity.cannonCharge() + 6) : 0f;
        for (int i = 0; i < dots; i++) {
            double a = i * Math.PI * 2 / dots - Math.PI / 2;
            int x = cx + (int) Math.round(Math.cos(a) * 15), y = cy + (int) Math.round(Math.sin(a) * 15);
            boolean lit = charged > 0 && i < dots * charged;
            g.fill(x, y, x + 1, y + 1, lit ? 0xFFFFFFFF : (col & 0x00FFFFFF) | 0x80000000);
        }
        String range = dist < 0 ? "RANGE --" : String.format("RANGE %.1fm", dist);
        small(g, font, range, cx + 20, cy - 4, col, 0.65f);
        if (target != null) {
            String name = target.getDisplayName().getString();
            small(g, font, name.toUpperCase(), cx + 20, cy + 3, WHITE, 0.65f);
            float f = Mth.clamp(target.getHealth() / target.getMaxHealth(), 0, 1);
            g.fill(cx + 20, cy + 10, cx + 60, cy + 12, 0xAA000000);
            g.fill(cx + 20, cy + 10, cx + 20 + (int) (40 * f), cy + 12, RED);
        }
    }

    /** The left screen: integrity and cursed energy. */
    static void left(GuiGraphics g, Font font, int w, int h, MechEntity m) {
        int x0 = (int) (LEFT[0] * w) + 5, y0 = (int) (LEFT[1] * h) + 4, x1 = (int) (LEFT[2] * w) - 5;
        int bw = x1 - x0;
        float hp = m.getHealth() / m.getMaxHealth();
        int hc = hp > 0.5f ? GREEN : hp > 0.25f ? AMBER : RED;
        small(g, font, "INTEGRITY", x0, y0, GRAY, 0.6f);
        rightText(g, font, Math.round(hp * 100) + "%  " + (int) Math.ceil(m.getHealth()) + "/" + (int) m.getMaxHealth(), x1, y0, hc, 0.6f);
        segBar(g, x0, y0 + 7, bw, 4, hp, hc);
        float ce = ClientData.maxEnergy > 0 ? ClientData.energy / ClientData.maxEnergy : 0;
        int cc = ce > 0.2f ? CYAN : AMBER;
        small(g, font, "CURSED ENERGY", x0, y0 + 15, GRAY, 0.6f);
        rightText(g, font, Math.round(ClientData.energy) + "/" + Math.round(ClientData.maxEnergy), x1, y0 + 15, cc, 0.6f);
        segBar(g, x0, y0 + 22, bw, 4, ce, cc);
        float regen = Grades.regenPerSecond(ClientData.grade(), ClientData.sixEyes) * 2f;   // the frail body's doubled regeneration
        float net = MechEntity.UPKEEP_PER_SECOND - regen;
        String left = net <= 0 ? "SUSTAINED" : String.format("%d:%02d LEFT", (int) (ClientData.energy / net) / 60, (int) (ClientData.energy / net) % 60);
        small(g, font, "DRAIN " + String.format("%.0f", MechEntity.UPKEEP_PER_SECOND) + "/s", x0, y0 + 30, GRAY, 0.6f);
        rightText(g, font, left, x1, y0 + 30, cc, 0.6f);
    }

    /** The right screen: the weapons on their keys, ready or cooling down. */
    static void right(GuiGraphics g, Font font, int w, int h, MechEntity m) {
        int x0 = (int) (RIGHT[0] * w) + 5, y0 = (int) (RIGHT[1] * h) + 4, x1 = (int) (RIGHT[2] * w) - 5;
        String[] names = {"STOMP", "HAMMER FIST", "MAIN CANNON"};
        int[] full = {MechEntity.STOMP_CD, MechEntity.PUNCH_CD, MechEntity.CANNON_CD};
        for (int i = 0; i < 3; i++) {
            int y = y0 + i * 9;
            String key = ClientSetup.TECHNIQUE_KEYS[i].getTranslatedKeyMessage().getString().toUpperCase();
            int t = m.cooldown(i);
            boolean ready = t <= 0 && !(i == 2 && ClientData.energy < MechEntity.CANNON_COST);
            small(g, font, "[" + key + "] " + names[i], x0, y, ready ? WHITE : GRAY, 0.6f);
            if (t > 0) {
                int bx = x1 - 34;
                g.fill(bx, y + 2, x1, y + 4, 0xAA000000);
                g.fill(bx, y + 2, bx + (int) (34 * (1f - t / (float) full[i])), y + 4, CYAN_DIM);
            } else rightText(g, font, ready ? "READY" : "NO CE", x1, y, ready ? GREEN : AMBER, 0.6f);
        }
        String key = ClientSetup.TECHNIQUE_KEYS[3].getTranslatedKeyMessage().getString().toUpperCase();
        small(g, font, "[" + key + "] EJECT", x0, y0 + 28, GRAY, 0.6f);
    }

    /** Assembling: the systems coming up, line by line, over a darkened view. */
    static void boot(GuiGraphics g, Font font, int w, int h, MechEntity m, long time, float pt) {
        float f = m.bootProgress(pt);
        int dark = (int) ((1 - f) * 200);
        g.fill(0, 0, w, h, dark << 24);
        String[] lines = {"CURSED CORE ........ IGNITED", "PUPPET LINK ........ BOUND", "FRAME .............. LOCKED", "WEAPONS ............ ARMED", "ALL SYSTEMS ONLINE"};
        int shown = Math.min(lines.length, (int) (f * (lines.length + 1)));
        int y = h / 2 - 30;
        for (int i = 0; i < shown; i++) {
            small(g, font, lines[i], w / 2 - 60, y, i == lines.length - 1 ? GREEN : CYAN, 0.75f);
            y += 9;
        }
        int bw = 120;
        g.fill(w / 2 - bw / 2, y + 4, w / 2 + bw / 2, y + 6, 0xAA000000);
        g.fill(w / 2 - bw / 2, y + 4, w / 2 - bw / 2 + (int) (bw * f), y + 6, CYAN);
    }

    // ---------------------------------------------------------------- helpers

    static void segBar(GuiGraphics g, int x, int y, int w, int h, float f, int col) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xAA000000);
        int n = 20, sw = Math.max(1, w / n);
        int lit = Math.round(Mth.clamp(f, 0, 1) * n);
        for (int i = 0; i < n; i++) g.fill(x + i * sw, y, x + i * sw + sw - 1, y + h, i < lit ? col : 0x40FFFFFF);
    }

    static void small(GuiGraphics g, Font font, String s, int x, int y, int col, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, s, 0, 0, col, true);
        g.pose().popPose();
    }

    static void rightText(GuiGraphics g, Font font, String s, int xRight, int y, int col, float scale) {
        small(g, font, s, xRight - (int) (font.width(s) * scale), y, col, scale);
    }

    static void center(GuiGraphics g, Font font, String s, int cx, int y, int col, float scale) {
        small(g, font, s, cx - (int) (font.width(s) * scale / 2), y, col, scale);
    }

    private CockpitHud() {}
}
