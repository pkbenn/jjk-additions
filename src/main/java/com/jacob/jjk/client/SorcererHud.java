package com.jacob.jjk.client;

import com.jacob.jjk.item.SukunaFingerItem;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Technique;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Top-left sorcerer panel, plus the Six Eyes target readout under the crosshair. */
public final class SorcererHud {
    private static final int GOLD = 0xFFFFC94D, BLUE = 0xFF6FA8FF, RED = 0xFFFF5555, AQUA = 0xFF55FFFF,
            WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, DARK = 0xFF666666, GREEN = 0xFF55FF55, PURPLE = 0xFFC77DFF;

    private static com.jacob.jjk.client.hud.HudRecorder rec;

    /**
     * The sorcerer HUD. It's laid out first, then drawn into the corner the config chooses, at its scale, on a backdrop
     * (see HudConfig), so it can be moved clear of other mods' HUDs in a modpack.
     */
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator() || player.isDeadOrDying()) return;   // not over the death screen
        if (com.jacob.jjk.client.puppet.CockpitHud.active()) return;   // in the cockpit, its own screens take over
        if (com.jacob.jjk.client.hud.HudConfig.show()) {
            if (rec == null) rec = new com.jacob.jjk.client.hud.HudRecorder(mc);
            rec.reset();
            if (com.jacob.jjk.client.hud.HudConfig.style() == com.jacob.jjk.client.hud.HudConfig.Style.CARDS) {
                com.jacob.jjk.client.hud.AbilityHud.draw(rec, mc, com.jacob.jjk.client.hud.AbilityHud.build(mc, player));
            } else {
                panel(rec, mc, player);
                if (com.jacob.jjk.client.hud.HudConfig.keyHints() == com.jacob.jjk.client.hud.HudConfig.KeyHints.IN_PANEL)
                    ClientDomain.keyHints(rec, mc.font, rec.left(), rec.bottom() + 5);
            }
            rec.drawTo(g, com.jacob.jjk.client.hud.HudConfig.anchor(), com.jacob.jjk.client.hud.HudConfig.offsetX(),
                    com.jacob.jjk.client.hud.HudConfig.offsetY(), com.jacob.jjk.client.hud.HudConfig.scale(), com.jacob.jjk.client.hud.HudConfig.background());
        }
        if (ClientData.sixEyes) renderSixEyesTarget(g, mc, player, delta);
    }

    /** Lays the panel out (into the recorder): grade, energy, XP, fingers, then the keys for this sorcerer. */
    private static void panel(GuiGraphics g, Minecraft mc, LocalPlayer player) {
        Font font = mc.font;
        int grade = ClientData.grade();
        int x = 6, y = 6;

        boolean body = ClientData.restriction == com.jacob.jjk.sorcery.Restriction.PHYSICAL.ordinal();
        g.drawString(font, Grades.NAMES[grade] + " Sorcerer", x, y, GOLD, true);
        y += 11;
        if (body) {
            renderBody(g, font, player, grade, x, y);
            return;
        }
        if (ClientData.restriction == com.jacob.jjk.sorcery.Restriction.CURSED.ordinal()) {
            g.drawString(font, "Heavenly Restriction: frail body", x, y, 0xFFE0B060, true);
            y += 10;
        }

        // Cursed energy bar
        int w = 100, h = 6;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xAA000000);
        float frac = ClientData.maxEnergy > 0 ? Math.min(1f, ClientData.energy / ClientData.maxEnergy) : 0;
        g.fillGradient(x, y, x + (int) (w * frac), y + h, 0xFF4F8BFF, 0xFF1A2F8F);
        g.drawString(font, String.format("%.0f/%.0f", ClientData.energy, ClientData.maxEnergy), x + w + 4, y - 1, BLUE, true);
        y += 10;

        int next = Grades.nextXp(grade);
        g.drawString(font, next > 0 ? "XP " + ClientData.xp + " / " + next : "XP " + ClientData.xp + " (max grade)", x, y, GRAY, true);
        y += 10;
        g.drawString(font, "Fingers " + ClientData.fingers + "/" + SukunaFingerItem.MAX_FINGERS, x, y, RED, true);
        y += 10;
        if (ClientData.sixEyes) {
            g.drawString(font, "◉ Six Eyes", x, y, AQUA, true);
            y += 10;
        }
        if (ClientData.takeoverTicks > 0) {
            boolean blink = (player.tickCount / 5) % 2 == 0;
            g.drawString(font, String.format("SUKUNA IN CONTROL %.0fs", ClientData.takeoverTicks / 20f), x, y, blink ? RED : 0xFF8B0000, true);
            y += 10;
        }
        y += 3;

        if (ClientData.innate >= com.jacob.jjk.sorcery.Innate.CURSED_SPEECH.ordinal()) {
            renderInnate(g, font, player, grade, x, y);
            return;
        }
        if (ClientData.innate == com.jacob.jjk.sorcery.Innate.TEN_SHADOWS.ordinal()) {
            renderShadows(g, font, grade, x, y);
            return;
        }

        // Technique list with key, cooldown and lock state
        Technique[] all = Technique.values();
        for (int i = 0; i < all.length; i++) {
            Technique t = all[i];
            String key = ClientSetup.TECHNIQUE_KEYS[i].getTranslatedKeyMessage().getString();
            String label = "[" + key + "] " + t.displayName;
            int color;
            String status;
            if (grade < t.minGrade) {
                status = " - " + Grades.NAMES[t.minGrade];
                color = DARK;
            } else if (t.needsSixEyes && !ClientData.sixEyes) {
                status = " - needs Six Eyes";
                color = DARK;
            } else if (i < ClientData.cooldowns.length && ClientData.cooldowns[i] > 0) {
                status = String.format(" %.1fs", ClientData.cooldowns[i] / 20f);
                color = GRAY;
            } else if (t == Technique.DIVERGENT_FIST && ClientData.fistCharged) {
                status = " CHARGED";
                color = BLUE;
            } else {
                status = " (" + Math.round((t.cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes))) + ")";
                color = ClientData.energy >= (t.cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes))
                        ? (t == Technique.HOLLOW_PURPLE ? PURPLE : GREEN) : GRAY;
            }
            g.drawString(font, label + status, x, y, color, true);
            y += 10;
        }

    }

    /** Ten Shadows: Divergent Fist on R, then the selected shikigami, and what's out. */
    private static void renderShadows(GuiGraphics g, Font font, int grade, int x, int y) {
        String[] keys = new String[4];
        for (int i = 0; i < 4; i++) keys[i] = ClientSetup.TECHNIQUE_KEYS[i].getTranslatedKeyMessage().getString();
        Technique fist = Technique.DIVERGENT_FIST;
        String fs;
        int fc;
        if (ClientData.cooldowns.length > 0 && ClientData.cooldowns[0] > 0) {
            fs = String.format(" %.1fs", ClientData.cooldowns[0] / 20f);
            fc = GRAY;
        } else if (ClientData.fistCharged) {
            fs = " CHARGED";
            fc = BLUE;
        } else {
            fs = " (" + Math.round((fist.cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes))) + ")";
            fc = ClientData.energy >= (fist.cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes)) ? GREEN : GRAY;
        }
        g.drawString(font, "[" + keys[0] + "] " + fist.displayName + fs, x, y, fc, true);
        y += 10;
        g.drawString(font, "Ten Shadows", x, y, 0xFF9C8CFF, true);
        y += 10;
        var slot = com.jacob.jjk.shadows.Shiki.Slot.byId(ClientData.shikiSelected);
        boolean out = (ClientData.shikiOut & (1 << slot.ordinal())) != 0;
        boolean ritual = (ClientData.shikiOut >> 8) != 0;
        String st = slotStatus(slot, grade);
        int sc = st.equals("tamed") ? GREEN : st.equals("destroyed") ? DARK : st.startsWith("needs") ? DARK : 0xFFE0B060;
        g.drawString(font, "[" + keys[1] + "] " + slot.displayName + " - " + st, x, y, sc, true);
        y += 10;
        String act = ritual ? "in a taming ritual" : out ? "Dismiss" : st.equals("tamed") ? "Summon" : st.startsWith("untamed") ? "Begin taming ritual" : "-";
        g.drawString(font, "[" + keys[2] + "] " + act, x, y, ritual || act.equals("-") ? DARK : WHITE, true);
        y += 10;
        g.drawString(font, "[" + keys[3] + "] Dismiss all", x, y, (ClientData.shikiOut & 0xFF) != 0 ? WHITE : DARK, true);
        y += 10;
        StringBuilder sb = new StringBuilder();
        for (var sl : com.jacob.jjk.shadows.Shiki.Slot.values()) {
            if ((ClientData.shikiOut & (1 << sl.ordinal())) != 0) sb.append(sb.length() > 0 ? ", " : "").append(sl.displayName);
        }
        if (sb.length() > 0) g.drawString(font, "Out: " + sb, x, y, 0xFFB8B0FF, true);
        if (ritual) {
            var rs = com.jacob.jjk.shadows.Shiki.Slot.byId(Integer.numberOfTrailingZeros(ClientData.shikiOut >> 8));
            boolean blink = (net.minecraft.client.Minecraft.getInstance().player.tickCount / 8) % 2 == 0;
            boolean voided = (ClientData.shikiOut & (1 << 16)) != 0;
            g.drawString(font, voided ? "RITUAL VOID: " + rs.displayName + " fights everyone" : "RITUAL: defeat " + rs.displayName + " alone",
                    x, y + (sb.length() > 0 ? 10 : 0), voided ? (blink ? 0xFFFF5555 : 0xFF8B0000) : (blink ? 0xFFC77DFF : 0xFF7040A0), true);
        }
    }

    /** R is still Divergent Fist; G / V / B belong to the innate technique. */
    private static void renderFistRow(GuiGraphics g, Font font, String key, int x, int y) {
        Technique fist = Technique.DIVERGENT_FIST;
        String fs;
        int fc;
        if (ClientData.cooldowns.length > 0 && ClientData.cooldowns[0] > 0) {
            fs = String.format(" %.1fs", ClientData.cooldowns[0] / 20f);
            fc = GRAY;
        } else if (ClientData.fistCharged) {
            fs = " CHARGED";
            fc = BLUE;
        } else {
            fs = " (" + Math.round((fist.cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes))) + ")";
            fc = ClientData.energy >= (fist.cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes)) ? GREEN : GRAY;
        }
        g.drawString(font, "[" + key + "] " + fist.displayName + fs, x, y, fc, true);
    }

    /** Piloting the mech: its health, and what each key does now. */
    private static void renderMech(GuiGraphics g, Font font, String[] k, com.jacob.jjk.puppet.MechEntity m, int x, int y) {
        g.drawString(font, "Cursed Mech", x, y, 0xFF9CCBFF, true);
        y += 11;
        int w = 100, h = 4;
        float f = Math.max(0f, Math.min(1f, m.getHealth() / m.getMaxHealth()));
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xAA000000);
        g.fill(x, y, x + (int) (w * f), y + h, f > 0.5f ? 0xFF70B0FF : f > 0.25f ? 0xFFE09030 : 0xFFB01020);
        g.drawString(font, (int) Math.ceil(m.getHealth()) + " / " + (int) m.getMaxHealth(), x + w + 4, y - 2, GRAY, true);
        y += 9;
        String[] names = {"Stomp", "Hammer Fist", "Main Cannon (40)"};
        int[] slot = {0, 1, 2};
        for (int i = 0; i < 3; i++) {
            int t = m.cooldown(slot[i]);
            g.drawString(font, "[" + k[i] + "] " + names[i] + (t > 0 ? String.format(" %.1fs", t / 20f) : ""), x, y, t > 0 ? GRAY : GREEN, true);
            y += 10;
        }
        g.drawString(font, "[" + k[3] + "] Eject", x, y, WHITE, true);
    }

    private static String cd(int slot) {
        int t = slot < ClientData.innateCd.length ? ClientData.innateCd[slot] : 0;
        return t > 0 ? String.format(" %.1fs", t / 20f) : "";
    }

    private static int ready(int slot, float cost) {
        int t = slot < ClientData.innateCd.length ? ClientData.innateCd[slot] : 0;
        return t > 0 ? GRAY : ClientData.energy >= cost * com.jacob.jjk.armor.CursedArmor.costMult(net.minecraft.client.Minecraft.getInstance().player, ClientData.sixEyes) ? GREEN : GRAY;
    }

    private static void renderInnate(GuiGraphics g, Font font, LocalPlayer player, int grade, int x, int y) {
        String[] k = new String[4];
        for (int i = 0; i < 4; i++) k[i] = ClientSetup.TECHNIQUE_KEYS[i].getTranslatedKeyMessage().getString();
        var innate = com.jacob.jjk.sorcery.Innate.byId(ClientData.innate);
        if (player.getVehicle() instanceof com.jacob.jjk.puppet.MechEntity mech) {   // piloting: the keys are the mech's
            renderMech(g, font, k, mech, x, y);
            return;
        }
        renderFistRow(g, font, k[0], x, y);
        y += 10;
        g.drawString(font, innate.displayName, x, y, 0xFFE0B0FF, true);
        y += 10;
        switch (innate) {
            case CURSED_SPEECH -> {
                var c = com.jacob.jjk.innate.CursedSpeech.Command.byId(ClientData.speechSelected);
                boolean locked = grade < c.minGrade;
                g.drawString(font, "[" + k[1] + "] Command: \"" + c.spoken + "\"" + (locked ? " - " + Grades.NAMES[c.minGrade] : ""), x, y, locked ? DARK : 0xFFD7BFFF, true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Speak (" + Math.round(c.cost) + ")" + cd(2), x, y, ClientData.voiceLost || locked ? DARK : ready(2, c.cost), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] \"Stop.\"" + cd(3), x, y, ClientData.voiceLost ? DARK : ready(3, 10), true);
                y += 11;
                // the throat: green, then amber past the tearing point, red when the voice is gone
                int w = 100, h = 4;
                float f = Math.min(1f, ClientData.throat / 100f);
                int col = ClientData.voiceLost ? 0xFFB01020 : ClientData.throat > 60 ? 0xFFE09030 : 0xFF70C070;
                g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xAA000000);
                g.fill(x, y, x + (int) (w * f), y + h, col);
                g.fill(x + 60, y - 1, x + 61, y + h + 1, 0xFFFFFFFF);
                g.drawString(font, ClientData.voiceLost ? "Voice gone" : "Throat", x + w + 4, y - 2, ClientData.voiceLost ? 0xFFFF5555 : GRAY, true);
            }
            case BOOGIE_WOOGIE -> {
                g.drawString(font, "[" + k[1] + "] Mark" + (ClientData.marked ? " (marked)" : "") + cd(1), x, y, ClientData.marked ? GOLD : WHITE, true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Clap: swap with target (8)" + cd(2), x, y, ready(2, 8), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Clap: swap the mark (8)" + cd(3), x, y, ClientData.marked ? ready(3, 8) : DARK, true);
            }
            case BLOOD_MANIPULATION -> {
                g.drawString(font, "[" + k[1] + "] Piercing Blood (15, 1 heart)" + cd(1), x, y, ready(1, 15), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Supernova (20, 1.5 hearts)" + cd(2), x, y, ready(2, 20), true);
                y += 10;
                String rs = ClientData.redScale > 0 ? String.format(" ACTIVE %.0fs", ClientData.redScale / 20f)
                        : ClientData.redScale < 0 ? " crashing" : " (20, 1.5 hearts)" + cd(3);
                g.drawString(font, "[" + k[3] + "] Flowing Red Scale" + rs, x, y, ClientData.redScale > 0 ? 0xFFFF5555 : ClientData.redScale < 0 ? DARK : ready(3, 20), true);
            }
            case CURSED_SPIRIT_MANIPULATION -> {
                int n = ClientData.spirits.length;
                int cap = com.jacob.jjk.innate.SpiritManipulation.capacity(grade);
                String sel = "none";
                int selGrade = 0;
                if (n > 0) {
                    var t = com.jacob.jjk.curse.CurseType.values()[ClientData.spirits[Math.floorMod(ClientData.spiritSel, n)]];
                    sel = t.displayName;
                    selGrade = t.grade;
                }
                g.drawString(font, "[" + k[1] + "] Absorb  /  pick: " + sel + "  (" + n + "/" + cap + ")", x, y, n > 0 ? 0xFFD7BFFF : WHITE, true);
                y += 10;
                int maxOut = 1 + (grade >= 2 ? 1 : 0) + (grade >= Grades.SPECIAL ? 1 : 0);
                float cost = 10 + selGrade * 10;
                g.drawString(font, "[" + k[2] + "] Release wheel (hold: all)  out " + ClientData.spiritOut + "/" + maxOut,
                        x, y, n == 0 || ClientData.spiritOut >= maxOut ? DARK : ready(2, cost), true);
                y += 10;
                if (ClientData.spiritOut > 0) g.drawString(font, "[" + k[3] + "] Recall all", x, y, WHITE, true);
                else {
                    int fuel = 0;
                    for (int o : ClientData.spirits) if (com.jacob.jjk.curse.CurseType.values()[o].grade < Grades.SPECIAL) fuel++;
                    boolean ok = grade >= Grades.SPECIAL && fuel >= 4;
                    String st = ClientData.uzumaki > 0 ? " CHARGING" : grade < Grades.SPECIAL ? " - Special Grade" : fuel < 4 ? " - needs 4 curses" : " (60, uses " + fuel + ")";
                    g.drawString(font, "[" + k[3] + "] Maximum: Uzumaki" + st, x, y, ClientData.uzumaki > 0 ? 0xFFC77DFF : ok ? ready(3, 60) : DARK, true);
                }
            }
            case IDLE_TRANSFIGURATION -> {
                g.drawString(font, "[" + k[1] + "] Soul Touch (12)" + cd(1), x, y, ready(1, 12), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Self-Transfiguration (30)" + cd(2), x, y, grade < 1 ? DARK : ready(2, 30), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Body Repel (25)" + cd(3), x, y, ready(3, 25), true);
            }
            case PROJECTION_SORCERY -> {
                g.drawString(font, "[" + k[1] + "] Frame Touch (10)" + cd(1), x, y, ready(1, 10), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Projection dash (12) - again on the beat to chain" + cd(2), x, y, ready(2, 12), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] 24 FPS Rampage (40)" + (grade < 3 ? " - " + Grades.NAMES[3] : cd(3)), x, y, grade < 3 ? DARK : ready(3, 40), true);
            }
            case DISASTER_FLAMES -> {
                g.drawString(font, "[" + k[1] + "] Ember Insects (14)" + cd(1), x, y, ready(1, 14), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Eruption (22)" + cd(2), x, y, ready(2, 22), true);
                y += 10;
                boolean sp = grade >= Grades.SPECIAL;
                g.drawString(font, "[" + k[3] + "] " + (sp ? "Maximum: Meteor (80)" : "Flame Wave (22)") + cd(3), x, y, ready(3, sp ? 80 : 22), true);
            }
            case AUSPICIOUS_BEASTS -> {
                g.drawString(font, "[" + k[1] + "] Kaichi (15)" + cd(1), x, y, ready(1, 15), true);
                y += 10;
                boolean kirin = player.isShiftKeyDown();
                g.drawString(font, "[" + k[2] + "] " + (kirin ? "Kirin (30)" + (grade < 2 ? " - " + Grades.NAMES[2] : cd(4)) : "Reiki (12) - sneak: Kirin" + cd(2)), x, y,
                        kirin ? grade < 2 ? DARK : ready(4, 30) : ready(2, 12), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Ryu (45)" + (grade < 3 ? " - " + Grades.NAMES[3] : cd(3)), x, y, grade < 3 ? DARK : ready(3, 45), true);
            }
            case ENERGY_DISCHARGE -> {
                float tap = com.jacob.jjk.innate.EnergyDischarge.num("tapEnergy"), quick = com.jacob.jjk.innate.EnergyDischarge.num("quickEnergy");
                g.drawString(font, "[" + k[1] + "] Granite Blast - hold (" + Math.round(tap) + "+)" + cd(1), x, y, ready(1, tap), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Quick Discharge (" + Math.round(quick) + ")" + cd(2), x, y, ready(2, quick), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Split Blast - hold (" + Math.round(tap) + "+)" + (grade < 2 ? " - " + Grades.NAMES[2] : cd(3)), x, y, grade < 2 ? DARK : ready(3, tap), true);
            }
            case PUPPET_MANIPULATION -> {
                java.util.UUID me = player.getUUID();
                int n = player.level().getEntitiesOfClass(com.jacob.jjk.puppet.PuppetEntity.class, player.getBoundingBox().inflate(64),
                        e -> me.equals(e.ownerId()) && e.isAlive()).size();
                int cap = com.jacob.jjk.innate.PuppetManipulation.cap(grade);
                g.drawString(font, "[" + k[1] + "] Puppets " + n + "/" + cap + (n >= cap ? " (recall)" : " (15)") + cd(1), x, y, n >= cap ? 0xFF9CCBFF : ready(1, 15), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Cursed Cannon (35)" + (grade < 2 ? " - " + Grades.NAMES[2] : cd(2)), x, y, grade < 2 ? DARK : ready(2, 35), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Cursed Mech (150)" + (grade < Grades.SPECIAL ? " - " + Grades.NAMES[Grades.SPECIAL] : cd(3)), x, y,
                        grade < Grades.SPECIAL ? DARK : ready(3, 150), true);
            }
            case ICE_FORMATION -> {
                g.drawString(font, "[" + k[1] + "] Frost Calm (16)" + cd(1), x, y, ready(1, 16), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Ice Spikes (20)" + cd(2), x, y, ready(2, 20), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Encase (30)" + (grade < 3 ? " - " + Grades.NAMES[3] : cd(3)), x, y, grade < 3 ? DARK : ready(3, 30), true);
            }
            case IDLE_DEATH_GAMBLE -> {
                g.drawString(font, "[" + k[1] + "] Rough Energy (10)" + cd(1), x, y, ready(1, 10), true);
                y += 10;
                g.drawString(font, "[" + k[2] + "] Shutter Slam (20)" + (grade < 1 ? " - " + Grades.NAMES[1] : cd(2)), x, y, grade < 1 ? DARK : ready(2, 20), true);
                y += 10;
                g.drawString(font, "[" + k[3] + "] Ball Rush (18)" + cd(3), x, y, ready(3, 18), true);
                y += 11;
                if (ClientData.jackpot > 0) {   // the jackpot: a gold bar running down, flashing
                    int w = 100, h = 4;
                    float f = ClientData.jackpot / (float) com.jacob.jjk.innate.IdleDeathGamble.JACKPOT_TICKS;
                    boolean on = (System.currentTimeMillis() / 250) % 2 == 0;
                    g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xAA000000);
                    g.fill(x, y, x + (int) (w * f), y + h, on ? 0xFFFFD040 : 0xFFFFF0A0);
                    g.drawString(font, String.format("JACKPOT %ds", (ClientData.jackpot + 19) / 20), x + w + 4, y - 2, on ? 0xFFFFD040 : 0xFFFFFFFF, true);
                } else {   // Fever: green to hot pink as it fills
                    int w = 100, h = 4;
                    float f = Math.min(1f, ClientData.fever / 100f);
                    int col = f < 0.5f ? 0xFF50E090 : f < 0.85f ? 0xFFE0C040 : 0xFFFF50A0;
                    g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xAA000000);
                    g.fill(x, y, x + (int) (w * f), y + h, col);
                    g.drawString(font, "Fever " + Math.round(ClientData.fever), x + w + 4, y - 2, f > 0 ? col : GRAY, true);
                }
            }
            default -> {}
        }
    }

    /** Mirrors TenShadows.status() from the synced bits. */
    public static String slotStatus(com.jacob.jjk.shadows.Shiki.Slot slot, int grade) {
        int tamed = ClientData.shikiTamed, lost = ClientData.shikiLost;
        java.util.function.IntPredicate has = b -> (tamed & b) != 0 && (lost & b) == 0;
        switch (slot) {
            case DIVINE_DOGS -> {
                if ((tamed & com.jacob.jjk.shadows.Shiki.TOTALITY.bit()) != 0)
                    return has.test(com.jacob.jjk.shadows.Shiki.TOTALITY.bit()) ? "tamed" : "destroyed";
                return has.test(com.jacob.jjk.shadows.Shiki.DOG_WHITE.bit()) || has.test(com.jacob.jjk.shadows.Shiki.DOG_BLACK.bit()) ? "tamed" : "destroyed";
            }
            default -> {
                var k = switch (slot) {
                    case NUE -> com.jacob.jjk.shadows.Shiki.NUE;
                    case TOAD -> com.jacob.jjk.shadows.Shiki.TOAD;
                    case MAHORAGA -> com.jacob.jjk.shadows.Shiki.MAHORAGA;
                    default -> com.jacob.jjk.shadows.Shiki.RABBITS;
                };
                if ((lost & k.bit()) != 0) return "destroyed";
                if ((tamed & k.bit()) != 0) return "tamed";
                return grade < slot.minGrade ? "needs " + Grades.NAMES[slot.minGrade] : "untamed";
            }
        }
    }

    /** Body-restricted players: no energy bar, the physical arts instead of techniques. */
    private static void renderBody(GuiGraphics g, Font font, LocalPlayer player, int grade, int x, int y) {
        g.drawString(font, "Heavenly Restriction", x, y, 0xFFE0B060, true);
        y += 10;
        g.drawString(font, "No cursed energy", x, y, DARK, true);
        y += 10;
        int next = Grades.nextXp(grade);
        g.drawString(font, next > 0 ? "XP " + ClientData.xp + " / " + next : "XP " + ClientData.xp + " (max grade)", x, y, GRAY, true);
        y += 10;
        g.drawString(font, "Fingers " + ClientData.fingers + "/" + SukunaFingerItem.MAX_FINGERS, x, y, RED, true);
        y += 13;
        com.jacob.jjk.sorcery.PhysicalArt[] arts = com.jacob.jjk.sorcery.PhysicalArt.values();
        for (int i = 0; i < arts.length; i++) {
            var a = arts[i];
            String label = "[" + ClientSetup.TECHNIQUE_KEYS[i].getTranslatedKeyMessage().getString() + "] " + a.displayName;
            String status;
            int color;
            if (grade < a.minGrade) {
                status = " - " + Grades.NAMES[a.minGrade];
                color = DARK;
            } else if (i < ClientData.cooldowns.length && ClientData.cooldowns[i] > 0) {
                status = String.format(" %.1fs", ClientData.cooldowns[i] / 20f);
                color = GRAY;
            } else if (a == com.jacob.jjk.sorcery.PhysicalArt.CRUSHING_BLOW && ClientData.blowCharged) {
                status = " READY";
                color = GOLD;
            } else {
                status = "";
                color = 0xFFE0B060;
            }
            g.drawString(font, label + status, x, y, color, true);
            y += 10;
        }
    }

    /** Six Eyes: see any living thing's health in your line of sight, up to 48 blocks, even through walls. */
    private static void renderSixEyesTarget(GuiGraphics g, Minecraft mc, LocalPlayer player, DeltaTracker delta) {
        float pt = delta.getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 look = player.getViewVector(pt);
        double range = com.jacob.jjk.tool.last.GojoBlindfoldItem.wearing(player) ? 96 : 48;
        Vec3 end = eye.add(look.scale(range));
        AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end, box,
                e -> e instanceof LivingEntity && !e.isSpectator() && e.isAlive(), range * range);
        if (hit == null || !(hit.getEntity() instanceof LivingEntity target)) return;
        if (player.distanceTo(target) > com.jacob.jjk.sorcery.CeSense.throughWalls() && !player.hasLineOfSight(target)) return;

        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2 + 12;
        String name = (com.jacob.jjk.curse.CursedMob.hidden(target, false) && !com.jacob.jjk.curse.CursedMob.hidden(target, true) ? target.getType().getDescription() : target.getDisplayName()).getString();
        String hp = String.format("❤ %.1f / %.1f", target.getHealth(), target.getMaxHealth());
        String dist = String.format("%.0fm", Math.sqrt(player.distanceToSqr(target)));
        Font font = mc.font;
        g.drawCenteredString(font, name, cx, cy, AQUA);
        g.drawCenteredString(font, hp + "  " + dist, cx, cy + 10, WHITE);
    }

    private SorcererHud() {}
}
