package com.jacob.jjk.client.hud;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.ClientData;
import com.jacob.jjk.client.ClientDomain;
import com.jacob.jjk.client.ClientSetup;
import com.jacob.jjk.item.SukunaFingerItem;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Technique;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The sorcerer HUD: a grade emblem and title, a cursed energy bar, then four ability slots (R G V B) with icons, key
 * badges, costs and cooldown sweeps, names underneath, and the always-there keys (RCT, Domain) as chips. Every
 * technique fills the same model, so they all look alike; it's laid out into the HudRecorder so the config can still
 * move and scale it.
 */
public final class AbilityHud {
    public enum State { READY, LOW, COOLDOWN, LOCKED, ACTIVE, INFO }

    /** One ability slot. cost < 0 = no cost shown. note: a short second line (selection, count, lock reason). */
    public record Slot(String name, String icon, State state, int cost, int cd, String note, int noteColor) {}

    public record Bar(String label, float frac, int color, String right) {}

    public static final class Model {
        String title, subtitle;
        int grade, accent = 0xFF6FA8FF;
        boolean energy = true;
        final List<Slot> slots = new ArrayList<>();
        final List<Bar> bars = new ArrayList<>();
        final List<Object[]> lines = new ArrayList<>();   // {text, colour}
    }

    // ---------------------------------------------------------------- colours

    static final int GOLD = 0xFFFFC94D, WHITE = 0xFFFFFFFF, GRAY = 0xFFAAAAAA, DARK = 0xFF666666, RED = 0xFFFF5555, GREEN = 0xFF7CFF9A;
    static final int[] ACCENT = {
            0xFF6FA8FF, 0xFF9C8CFF, 0xFFD7A0FF, 0xFFFFC94D, 0xFFFF5060, 0xFFC77DFF, 0xFF60E0C0, 0xFF70E8FF, 0xFFFF9030, 0xFF9AD8FF, 0xFFFFD040, 0xFF9CCBFF, 0xFFE8D48A, 0xFF7FB4F0
    };

    // ---------------------------------------------------------------- building the model from the synced state

    static String key(int i) {
        String k = ClientSetup.TECHNIQUE_KEYS[i].getTranslatedKeyMessage().getString();
        return k.length() > 3 ? k.substring(0, 3) : k;
    }

    static float mult(LocalPlayer p) {
        return com.jacob.jjk.armor.CursedArmor.costMult(p, ClientData.sixEyes);
    }

    static int icd(int slot) {
        return slot < ClientData.innateCd.length ? ClientData.innateCd[slot] : 0;
    }

    /** A plain innate move on G (1), V (2) or B (3). */
    static Slot move(LocalPlayer p, int slot, String name, String icon, float cost, int minGrade, String note) {
        int grade = ClientData.grade();
        int c = Math.round(cost * mult(p));
        if (grade < minGrade) return new Slot(name, icon, State.LOCKED, c, 0, Grades.NAMES[minGrade], DARK);
        int cd = icd(slot);
        if (cd > 0) return new Slot(name, icon, State.COOLDOWN, c, cd, note, GRAY);
        return new Slot(name, icon, ClientData.energy >= c ? State.READY : State.LOW, c, 0, note, GRAY);
    }

    static Slot fist(LocalPlayer p) {
        Technique f = Technique.DIVERGENT_FIST;
        int c = Math.round(f.cost * mult(p));
        int cd = ClientData.cooldowns.length > 0 ? ClientData.cooldowns[0] : 0;
        if (cd > 0) return new Slot(f.displayName, "fist", State.COOLDOWN, c, cd, null, GRAY);
        if (ClientData.fistCharged) return new Slot(f.displayName, "fist", State.ACTIVE, c, 0, "CHARGED", 0xFF8FC0FF);
        return new Slot(f.displayName, "fist", ClientData.energy >= c ? State.READY : State.LOW, c, 0, null, GRAY);
    }

    public static Model build(Minecraft mc, LocalPlayer player) {
        Model m = new Model();
        int grade = ClientData.grade();
        m.grade = grade;
        boolean body = ClientData.restriction == com.jacob.jjk.sorcery.Restriction.PHYSICAL.ordinal();
        Innate innate = Innate.byId(ClientData.innate);
        m.title = Grades.NAMES[grade];
        m.subtitle = body ? "Heavenly Restriction" : innate.displayName;
        m.accent = body ? 0xFFE0B060 : ACCENT[Math.min(ACCENT.length - 1, innate.ordinal())];
        if (body) {
            m.energy = false;
            var arts = com.jacob.jjk.sorcery.PhysicalArt.values();
            String[] icons = {"flash_step", "crushing_blow", "leap", "unshackled"};
            for (int i = 0; i < arts.length && i < 4; i++) {
                var a = arts[i];
                int cd = i < ClientData.cooldowns.length ? ClientData.cooldowns[i] : 0;
                if (grade < a.minGrade) m.slots.add(new Slot(a.displayName, icons[i], State.LOCKED, -1, 0, Grades.NAMES[a.minGrade], DARK));
                else if (cd > 0) m.slots.add(new Slot(a.displayName, icons[i], State.COOLDOWN, -1, cd, null, GRAY));
                else if (a == com.jacob.jjk.sorcery.PhysicalArt.CRUSHING_BLOW && ClientData.blowCharged)
                    m.slots.add(new Slot(a.displayName, icons[i], State.ACTIVE, -1, 0, "READY", GOLD));
                else m.slots.add(new Slot(a.displayName, icons[i], State.READY, -1, 0, null, GRAY));
            }
        } else if (player.getVehicle() instanceof com.jacob.jjk.puppet.MechEntity mech) {
            m.subtitle = "Cursed Mech";
            String[] names = {"Stomp", "Hammer Fist", "Main Cannon"};
            String[] icons = {"stomp", "hammer", "main_cannon"};
            for (int i = 0; i < 3; i++) {
                int t = mech.cooldown(i);
                m.slots.add(new Slot(names[i], icons[i], t > 0 ? State.COOLDOWN : State.READY, i == 2 ? 40 : -1, t, null, GRAY));
            }
            m.slots.add(new Slot("Eject", "eject", State.INFO, -1, 0, null, GRAY));
            float f = Math.max(0f, Math.min(1f, mech.getHealth() / mech.getMaxHealth()));
            m.bars.add(new Bar("Integrity", f, f > 0.5f ? 0xFF70B0FF : f > 0.25f ? 0xFFE09030 : 0xFFB01020, (int) Math.ceil(mech.getHealth()) + " / " + (int) mech.getMaxHealth()));
        } else {
            m.slots.add(fist(player));
            innateSlots(m, player, innate, grade);
        }
        // status lines
        if (ClientData.restriction == com.jacob.jjk.sorcery.Restriction.CURSED.ordinal()) m.lines.add(new Object[]{"Heavenly Restriction: frail body", 0xFFE0B060});
        if (ClientData.takeoverTicks > 0) {
            boolean blink = (player.tickCount / 5) % 2 == 0;
            m.lines.add(new Object[]{String.format("SUKUNA IN CONTROL %.0fs", ClientData.takeoverTicks / 20f), blink ? RED : 0xFF8B0000});
        }
        return m;
    }

    static void innateSlots(Model m, LocalPlayer p, Innate innate, int grade) {
        switch (innate) {
            case LIMITLESS -> {
                Technique[] all = Technique.values();
                String[] icons = {"fist", "blue", "red", "purple"};
                for (int i = 1; i < all.length && i < 4; i++) {
                    Technique t = all[i];
                    int c = Math.round(t.cost * mult(p));
                    int cd = i < ClientData.cooldowns.length ? ClientData.cooldowns[i] : 0;
                    if (grade < t.minGrade) m.slots.add(new Slot(t.displayName, icons[i], State.LOCKED, c, 0, Grades.NAMES[t.minGrade], DARK));
                    else if (t.needsSixEyes && !ClientData.sixEyes) m.slots.add(new Slot(t.displayName, icons[i], State.LOCKED, c, 0, "needs Six Eyes", DARK));
                    else if (cd > 0) m.slots.add(new Slot(t.displayName, icons[i], State.COOLDOWN, c, cd, null, GRAY));
                    else m.slots.add(new Slot(t.displayName, icons[i], ClientData.energy >= c ? State.READY : State.LOW, c, 0, null, GRAY));
                }
            }
            case TEN_SHADOWS -> {
                var slot = com.jacob.jjk.shadows.Shiki.Slot.byId(ClientData.shikiSelected);
                boolean out = (ClientData.shikiOut & (1 << slot.ordinal())) != 0;
                boolean ritual = (ClientData.shikiOut >> 8) != 0;
                String st = com.jacob.jjk.client.SorcererHud.slotStatus(slot, grade);
                String icon = switch (slot) {
                    case DIVINE_DOGS -> "dogs";
                    case NUE -> "nue";
                    case TOAD -> "toad";
                    case MAHORAGA -> "mahoraga";
                    default -> "rabbits";
                };
                State s = st.equals("tamed") ? State.READY : st.startsWith("untamed") ? State.ACTIVE : State.LOCKED;
                m.slots.add(new Slot(slot.displayName, icon, s == State.ACTIVE ? State.READY : s, -1, 0, st, st.equals("tamed") ? GREEN : st.startsWith("untamed") ? 0xFFE0B060 : DARK));
                String act = ritual ? "In a ritual" : out ? "Dismiss" : st.equals("tamed") ? "Summon" : st.startsWith("untamed") ? "Taming ritual" : "-";
                m.slots.add(new Slot(act, out ? "dismiss" : "summon", ritual || act.equals("-") ? State.LOCKED : State.READY, -1, icd(2), null, GRAY));
                m.slots.add(new Slot("Dismiss all", "dismiss", (ClientData.shikiOut & 0xFF) != 0 ? State.INFO : State.LOCKED, -1, 0, null, GRAY));
                StringBuilder sb = new StringBuilder();
                for (var sl : com.jacob.jjk.shadows.Shiki.Slot.values())
                    if ((ClientData.shikiOut & (1 << sl.ordinal())) != 0) sb.append(sb.length() > 0 ? ", " : "").append(sl.displayName);
                if (sb.length() > 0) m.lines.add(new Object[]{"Out: " + sb, 0xFFB8B0FF});
                if (ritual) {
                    var rs = com.jacob.jjk.shadows.Shiki.Slot.byId(Integer.numberOfTrailingZeros(ClientData.shikiOut >> 8));
                    boolean blink = (p.tickCount / 8) % 2 == 0;
                    boolean voided = (ClientData.shikiOut & (1 << 16)) != 0;
                    m.lines.add(new Object[]{voided ? "RITUAL VOID: " + rs.displayName + " fights everyone" : "RITUAL: defeat " + rs.displayName + " alone",
                            voided ? (blink ? RED : 0xFF8B0000) : (blink ? 0xFFC77DFF : 0xFF7040A0)});
                }
            }
            case CURSED_SPEECH -> {
                var c = com.jacob.jjk.innate.CursedSpeech.Command.byId(ClientData.speechSelected);
                boolean locked = grade < c.minGrade;
                m.slots.add(new Slot("Command", "command", locked ? State.LOCKED : State.INFO, -1, 0, "\"" + c.spoken + "\"", locked ? DARK : 0xFFD7BFFF));
                Slot speak = move(p, 2, "Speak", "speak", c.cost, c.minGrade, null);
                m.slots.add(ClientData.voiceLost ? new Slot("Speak", "speak", State.LOCKED, speak.cost(), 0, "voice gone", RED) : speak);
                Slot stop = move(p, 3, "\"Stop.\"", "stop", 10, 0, null);
                m.slots.add(ClientData.voiceLost ? new Slot("\"Stop.\"", "stop", State.LOCKED, stop.cost(), 0, null, DARK) : stop);
                float f = Math.min(1f, ClientData.throat / 100f);
                m.bars.add(new Bar(ClientData.voiceLost ? "Voice gone" : "Throat", f, ClientData.voiceLost ? 0xFFB01020 : ClientData.throat > 60 ? 0xFFE09030 : 0xFF70C070, null));
            }
            case BOOGIE_WOOGIE -> {
                m.slots.add(new Slot("Mark", "mark", ClientData.marked ? State.ACTIVE : State.READY, -1, icd(1), ClientData.marked ? "marked" : null, GOLD));
                m.slots.add(move(p, 2, "Clap: swap", "clap", 8, 0, null));
                Slot sm = move(p, 3, "Clap: mark", "clap", 8, 0, null);
                m.slots.add(ClientData.marked ? sm : new Slot(sm.name(), sm.icon(), State.LOCKED, sm.cost(), 0, "no mark", DARK));
            }
            case BLOOD_MANIPULATION -> {
                m.slots.add(move(p, 1, "Piercing Blood", "pierce", 15, 0, "1 heart"));
                m.slots.add(move(p, 2, "Supernova", "supernova", 20, 0, "1.5 hearts"));
                if (ClientData.redScale > 0) m.slots.add(new Slot("Flowing Red Scale", "red_scale", State.ACTIVE, -1, 0, String.format("%.0fs", ClientData.redScale / 20f), RED));
                else if (ClientData.redScale < 0) m.slots.add(new Slot("Flowing Red Scale", "red_scale", State.LOCKED, -1, 0, "crashing", DARK));
                else m.slots.add(move(p, 3, "Flowing Red Scale", "red_scale", 20, 0, "1.5 hearts"));
            }
            case CURSED_SPIRIT_MANIPULATION -> {
                int n = ClientData.spirits.length, cap = com.jacob.jjk.innate.SpiritManipulation.capacity(grade);
                String sel = "none";
                int selGrade = 0;
                if (n > 0) {
                    var t = com.jacob.jjk.curse.CurseType.values()[ClientData.spirits[Math.floorMod(ClientData.spiritSel, n)]];
                    sel = t.displayName;
                    selGrade = t.grade;
                }
                m.slots.add(new Slot("Absorb / pick", "absorb", State.INFO, -1, icd(1), sel + " (" + n + "/" + cap + ")", n > 0 ? 0xFFD7BFFF : GRAY));
                int maxOut = 1 + (grade >= 2 ? 1 : 0) + (grade >= Grades.SPECIAL ? 1 : 0);
                Slot rel = move(p, 2, "Release (hold: all)", "release", 10 + selGrade * 10, 0, "out " + ClientData.spiritOut + "/" + maxOut);
                m.slots.add(n == 0 || ClientData.spiritOut >= maxOut ? new Slot("Release", "release", State.LOCKED, rel.cost(), 0, "out " + ClientData.spiritOut + "/" + maxOut, DARK) : rel);
                if (ClientData.spiritOut > 0) m.slots.add(new Slot("Recall all", "recall", State.INFO, -1, 0, null, GRAY));
                else {
                    int fuel = 0;
                    for (int o : ClientData.spirits) if (com.jacob.jjk.curse.CurseType.values()[o].grade < Grades.SPECIAL) fuel++;
                    if (ClientData.uzumaki > 0) m.slots.add(new Slot("Uzumaki", "uzumaki", State.ACTIVE, 60, 0, "CHARGING", 0xFFC77DFF));
                    else if (grade < Grades.SPECIAL) m.slots.add(new Slot("Uzumaki", "uzumaki", State.LOCKED, 60, 0, Grades.NAMES[Grades.SPECIAL], DARK));
                    else if (fuel < 4) m.slots.add(new Slot("Uzumaki", "uzumaki", State.LOCKED, 60, 0, "needs 4 curses", DARK));
                    else m.slots.add(move(p, 3, "Uzumaki", "uzumaki", 60, 0, "uses " + fuel));
                }
            }
            case IDLE_TRANSFIGURATION -> {
                m.slots.add(move(p, 1, "Soul Touch", "soul_touch", 12, 0, null));
                m.slots.add(move(p, 2, "Self-Transfiguration", "self_transfig", 30, 1, null));
                m.slots.add(move(p, 3, "Body Repel", "body_repel", 25, 0, null));
            }
            case PROJECTION_SORCERY -> {
                m.slots.add(move(p, 1, "Frame Touch", "frame_touch", 10, 0, null));
                m.slots.add(move(p, 2, "Projection", "proj_dash", 12, 0, "chain on the beat"));
                m.slots.add(move(p, 3, "24 FPS Rampage", "rampage", 40, 3, null));
            }
            case DISASTER_FLAMES -> {
                m.slots.add(move(p, 1, "Ember Insects", "ember", 14, 0, null));
                m.slots.add(move(p, 2, "Eruption", "eruption", 22, 0, null));
                m.slots.add(grade >= Grades.SPECIAL ? move(p, 3, "Maximum: Meteor", "meteor", 80, 0, null) : move(p, 3, "Flame Wave", "flame_wave", 22, 0, null));
            }
            case ICE_FORMATION -> {
                m.slots.add(move(p, 1, "Frost Calm", "frost", 16, 0, null));
                m.slots.add(move(p, 2, "Ice Spikes", "ice_spikes", 20, 0, null));
                m.slots.add(move(p, 3, "Encase", "encase", 30, 3, null));
            }
            case IDLE_DEATH_GAMBLE -> {
                m.slots.add(move(p, 1, "Rough Energy", "rough", 10, 0, null));
                m.slots.add(move(p, 2, "Shutter Slam", "shutter", 20, 1, null));
                m.slots.add(move(p, 3, "Ball Rush", "ball_rush", 18, 0, null));
                if (ClientData.jackpot > 0) {
                    boolean on = (System.currentTimeMillis() / 250) % 2 == 0;
                    m.bars.add(new Bar("JACKPOT", ClientData.jackpot / (float) com.jacob.jjk.innate.IdleDeathGamble.JACKPOT_TICKS, on ? 0xFFFFD040 : 0xFFFFF0A0,
                            (ClientData.jackpot + 19) / 20 + "s"));
                } else {
                    float f = Math.min(1f, ClientData.fever / 100f);
                    m.bars.add(new Bar("Fever", f, f < 0.5f ? 0xFF50E090 : f < 0.85f ? 0xFFE0C040 : 0xFFFF50A0, String.valueOf(Math.round(ClientData.fever))));
                }
            }
            case AUSPICIOUS_BEASTS -> {
                m.slots.add(move(p, 1, "Kaichi", "kaichi", 15, 0, null));
                m.slots.add(p.isShiftKeyDown() ? move(p, 4, "Kirin", "kirin", 30, 2, "sneak") : move(p, 2, "Reiki", "reiki", 12, 0, "sneak: Kirin"));
                m.slots.add(move(p, 3, "Ryu", "ryu", 45, 3, null));
            }
            case ENERGY_DISCHARGE -> {
                m.slots.add(move(p, 1, "Granite Blast", "granite_blast", com.jacob.jjk.innate.EnergyDischarge.num("tapEnergy"), 0, "hold to charge"));
                m.slots.add(move(p, 2, "Quick Discharge", "quick_discharge", com.jacob.jjk.innate.EnergyDischarge.num("quickEnergy"), 0, null));
                m.slots.add(move(p, 3, "Split Blast", "split_blast", com.jacob.jjk.innate.EnergyDischarge.num("tapEnergy"), 2, "hold to charge"));
            }
            case PUPPET_MANIPULATION -> {
                java.util.UUID me = p.getUUID();
                int n = p.level().getEntitiesOfClass(com.jacob.jjk.puppet.PuppetEntity.class, p.getBoundingBox().inflate(64), e -> me.equals(e.ownerId()) && e.isAlive()).size();
                int cap = com.jacob.jjk.innate.PuppetManipulation.cap(grade);
                Slot pu = move(p, 1, "Puppets", "puppets", 15, 0, n + "/" + cap);
                m.slots.add(n >= cap ? new Slot("Puppets", "puppets", State.INFO, -1, 0, n + "/" + cap + " recall", 0xFF9CCBFF) : pu);
                m.slots.add(move(p, 2, "Cursed Cannon", "cannon", 35, 2, null));
                m.slots.add(move(p, 3, "Cursed Mech", "mech", 150, Grades.SPECIAL, null));
            }
            default -> {}
        }
    }

    // ---------------------------------------------------------------- cooldown sweeps

    /** The longest each slot's cooldown has been since it last came off cooldown: what its sweep is a fraction of. */
    static final Map<String, Integer> CD_MAX = new HashMap<>();

    /** When each slot last came off cooldown: it flashes for a moment. */
    static final Map<String, Long> READY_AT = new HashMap<>();
    static final long FLASH_MS = 450;

    static float cdFrac(int i, Slot s) {
        String k = i + ":" + s.name();
        if (s.cd() <= 0) {
            if (CD_MAX.remove(k) != null) READY_AT.put(k, System.currentTimeMillis());
            return 0;
        }
        int max = Math.max(s.cd(), CD_MAX.getOrDefault(k, 0));
        CD_MAX.put(k, max);
        return s.cd() / (float) max;
    }

    // ---------------------------------------------------------------- drawing

    static final int SLOT = 30, GAP = 5, WIDTH = SLOT * 4 + GAP * 3;

    static ResourceLocation icon(String id) {
        return JJKMod.id("textures/gui/icons/" + id + ".png");
    }

    static void small(GuiGraphics g, Font f, String s, float x, float y, float scale, int color, boolean centered) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(f, s, centered ? -f.width(s) / 2 : 0, 0, color, true);
        g.pose().popPose();
    }

    /** Small text, shrunk further if it would run past maxW. */
    static void fit(GuiGraphics g, Font f, String s, float x, float y, float scale, float maxW, int color) {
        float w = f.width(s) * scale;
        float sc = w > maxW ? scale * maxW / w : scale;
        small(g, f, s, x, y + (scale - sc) * 4, sc, color, false);
    }

    static int alpha(int argb, float a) {
        return ((int) (((argb >>> 24) & 0xFF) * a) << 24) | (argb & 0xFFFFFF);
    }

    static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255), g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255), bl = (int) Mth.lerp(t, a & 255, b & 255);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** A framed box: dark fill, a 1px border, a lighter top edge (bevel). */
    static void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int border, int fillTop, int fillBottom) {
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xE0050508);
        g.fill(x0, y0, x1, y1, border);
        g.fillGradient(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fillTop, fillBottom);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, 0x30FFFFFF);
    }

    public static void draw(HudRecorder rec, Minecraft mc, Model m) {
        Font font = mc.font;
        long ms = System.currentTimeMillis();
        int y = 0;
        // header: emblem, grade, technique
        final int hy = y;
        rec.custom(0, hy, WIDTH, hy + 20, g -> {
            RenderSystem.enableBlend();
            g.blit(icon("grade_" + Mth.clamp(m.grade, 0, 4)), 0, hy, 20, 20, 0, 0, 32, 32, 32, 32);
            g.drawString(font, m.title.toUpperCase(), 23, hy + 2, GOLD, true);
            small(g, font, m.subtitle, 23, hy + 12, 0.75f, m.accent, false);
        });
        y += 23;
        if (m.energy) {
            final int by = y;
            float frac = ClientData.maxEnergy > 0 ? Math.min(1f, ClientData.energy / ClientData.maxEnergy) : 0;
            rec.custom(0, by, WIDTH, by + 9, g -> energyBar(g, font, 0, by, WIDTH, 9, frac, ms));
            y += 11;
        }
        // XP and fingers on one thin line
        final int xy = y;
        int next = Grades.nextXp(m.grade);
        float xf = next > 0 ? Mth.clamp((ClientData.xp - Grades.XP_REQUIRED[m.grade]) / (float) Math.max(1, next - Grades.XP_REQUIRED[m.grade]), 0, 1) : 1;
        rec.custom(0, xy, WIDTH, xy + 7, g -> {
            g.fill(0, xy, WIDTH, xy + 2, 0xA0000000);
            g.fill(0, xy, (int) (WIDTH * xf), xy + 2, 0xFFD8A830);
            small(g, font, next > 0 ? "XP " + ClientData.xp + " / " + next : "XP " + ClientData.xp + "  MAX", 0, xy + 3.5f, 0.5f, 0xFFC8B070, false);
            String fg = ClientData.fingers + "/" + SukunaFingerItem.MAX_FINGERS + " fingers" + (ClientData.sixEyes ? "   ◉ Six Eyes" : "");
            small(g, font, fg, WIDTH - font.width(fg) * 0.5f, xy + 3.5f, 0.5f, ClientData.sixEyes ? 0xFF80F0FF : 0xFFE06060, false);
        });
        y += 10;
        // the four slots
        final int sy = y;
        for (int i = 0; i < Math.min(4, m.slots.size()); i++) {
            Slot s = m.slots.get(i);
            int x = i * (SLOT + GAP);
            float cdf = cdFrac(i, s);
            final int fi = i;
            Long readyAt = READY_AT.get(i + ":" + s.name());
            float flash = readyAt == null ? 0 : Math.max(0, 1 - (ms - readyAt) / (float) FLASH_MS);
            rec.custom(x, sy, x + SLOT, sy + SLOT, g -> {
                slot(g, font, x, sy, s, fi, cdf, m.accent, ms);
                if (flash > 0) {   // off cooldown: a white flash and a ring that grows out of the slot
                    g.fill(x + 1, sy + 1, x + SLOT - 1, sy + SLOT - 1, alpha(0xFFFFFFFF, flash * 0.55f));
                    int r = (int) ((1 - flash) * 5) + 1;
                    int c = alpha(mix(m.accent, 0xFFFFFFFF, 0.5f), flash);
                    g.fill(x - r, sy - r, x + SLOT + r, sy - r + 1, c);
                    g.fill(x - r, sy + SLOT + r - 1, x + SLOT + r, sy + SLOT + r, c);
                    g.fill(x - r, sy - r, x - r + 1, sy + SLOT + r, c);
                    g.fill(x + SLOT + r - 1, sy - r, x + SLOT + r, sy + SLOT + r, c);
                }
            });
            // name (and note) under the slot
            final String name = s.name(), note = s.note();
            rec.custom(x - 2, sy + SLOT + 2, x + SLOT + 2, sy + SLOT + 13, g -> {
                int nc = s.state() == State.LOCKED ? DARK : s.state() == State.COOLDOWN ? GRAY : WHITE;
                wrapSmall(g, font, name, x + SLOT / 2f, sy + SLOT + 2.5f, SLOT + 4, nc);
                if (note != null) small(g, font, note, x + SLOT / 2f, sy + SLOT + 9.5f, 0.45f, s.noteColor(), true);
            });
        }
        y += SLOT + 15;
        // extra bars (throat, fever, mech integrity)
        for (Bar b : m.bars) {
            final int bby = y;
            rec.custom(0, bby, WIDTH, bby + 7, g -> {
                small(g, font, b.label(), 0, bby, 0.55f, b.color(), false);
                int bx = 34;
                g.fill(bx - 1, bby, WIDTH + 1, bby + 6, 0xC0000000);
                g.fill(bx, bby + 1, bx + (int) ((WIDTH - bx) * Mth.clamp(b.frac(), 0, 1)), bby + 5, b.color());
                g.fill(bx, bby + 1, bx + (int) ((WIDTH - bx) * Mth.clamp(b.frac(), 0, 1)), bby + 2, 0x50FFFFFF);
                if (b.right() != null) small(g, font, b.right(), WIDTH - font.width(b.right()) * 0.5f - 1, bby + 1.5f, 0.5f, WHITE, false);
            });
            y += 9;
        }
        // always-there keys: RCT and Domain, as chips
        if (HudConfig.keyHints() == HudConfig.KeyHints.IN_PANEL) {
            List<Object[]> hints = ClientDomain.hints();
            int cw = (WIDTH - GAP) / 2;
            for (int i = 0; i < hints.size(); i++) {
                Object[] h = hints.get(i);
                int cx = (i % 2) * (cw + GAP);
                final int cy = y + (i / 2) * 17;
                rec.custom(cx, cy, cx + cw, cy + 14, g -> {
                    frame(g, cx, cy, cx + cw, cy + 14, 0xFF2A2838, 0xF0181622, 0xF00E0C14);
                    RenderSystem.enableBlend();
                    g.blit(icon((String) h[4]), cx + 1, cy + 1, 12, 12, 0, 0, 32, 32, 32, 32);
                    int room = cw - 15 - 11;
                    fit(g, font, (String) h[1], cx + 15, cy + 2.5f, 0.5f, room, 0xFFCCCCCC);
                    fit(g, font, (String) h[2], cx + 15, cy + 8, 0.5f, room, (int) h[3]);
                    keyBadge(g, font, (String) h[0], cx + cw - 10, cy + 3);
                });
            }
            y += 17 * ((hints.size() + 1) / 2);
        }
        for (Object[] l : m.lines) {
            final int ly = y;
            rec.custom(0, ly, WIDTH, ly + 6, g -> small(g, font, (String) l[0], 0, ly, 0.6f, (int) l[1], false));
            y += 7;
        }
    }

    /** The cursed energy bar: framed, a deep blue gradient, notches every tenth, and a slow shimmer along it. */
    /** The CE bar's trailing "spent" segment: holds a moment where the bar was, then drains down to it. */
    static float lagFrac = -1, prevFrac = -1;
    static long lagHoldUntil, lastFrame;

    static void energyBar(GuiGraphics g, Font font, int x, int y, int w, int h, float frac, long ms) {
        frame(g, x, y, x + w, y + h, 0xFF1C2440, 0xF0080A14, 0xF0060810);
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (ms - lastFrame) / 1000f);
        lastFrame = ms;
        if (prevFrac >= 0 && frac < prevFrac - 0.004f) lagHoldUntil = ms + 350;   // just spent: hold the trail a moment
        prevFrac = frac;
        if (lagFrac < 0 || frac >= lagFrac) lagFrac = frac;
        else if (ms > lagHoldUntil) lagFrac = Math.max(frac, lagFrac - dt * 0.6f);
        int lw = (int) ((w - 2) * lagFrac);
        int fw = (int) ((w - 2) * frac);
        if (lw > fw) g.fillGradient(x + 1 + fw, y + 1, x + 1 + lw, y + h - 1, 0xE0FFE8C8, 0xE0C89060);
        boolean low = frac < 0.15f;
        if (low && (ms / 300) % 2 == 0) g.fill(x, y, x + w, y + 1, 0xC0FF4040);
        if (fw > 0) {
            g.fillGradient(x + 1, y + 1, x + 1 + fw, y + h - 1, 0xFF7FB4FF, 0xFF2440B8);
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, 0x70FFFFFF);
            // shimmer: a soft bright band drifting along the filled part
            float p = (ms % 2600) / 2600f;
            int sx = x + 1 + (int) (p * (w + 30)) - 15;
            for (int k = -6; k <= 6; k++) {
                int px = sx + k;
                if (px < x + 1 || px >= x + 1 + fw) continue;
                int a = (int) (60 * (1 - Math.abs(k) / 7f));
                g.fill(px, y + 1, px + 1, y + h - 1, (a << 24) | 0xFFFFFF);
            }
        }
        for (int i = 1; i < 10; i++) g.fill(x + i * w / 10, y + h - 3, x + i * w / 10 + 1, y + h - 1, 0x60000000);
        String t = String.format("%.0f / %.0f", ClientData.energy, ClientData.maxEnergy);
        small(g, font, t, x + w - font.width(t) * 0.55f - 3, y + 2.2f, 0.55f, 0xFFE8F0FF, false);
        small(g, font, "CE", x + 3, y + 2.2f, 0.55f, 0xFFB8D0FF, false);
    }

    static void keyBadge(GuiGraphics g, Font font, String key, int x, int y) {
        int w = Math.max(8, (int) (font.width(key) * 0.6f) + 3);
        g.fill(x, y, x + w, y + 8, 0xF0000000);
        g.fill(x, y, x + w, y + 1, 0x40FFFFFF);
        small(g, font, key, x + w / 2f, y + 1.6f, 0.6f, 0xFFFFE0A0, true);
    }

    static void slot(GuiGraphics g, Font font, int x, int y, Slot s, int index, float cdFrac, int accent, long ms) {
        State st = s.state();
        int border = switch (st) {
            case READY, INFO -> mix(accent, 0xFF000000, 0.25f);
            case ACTIVE -> mix(accent, 0xFFFFFFFF, 0.35f + 0.35f * (0.5f + 0.5f * Mth.sin(ms / 140f)));
            case LOW -> 0xFF503040;
            case COOLDOWN -> 0xFF3A3A48;
            case LOCKED -> 0xFF26242E;
        };
        frame(g, x, y, x + SLOT, y + SLOT, border, st == State.LOCKED ? 0xF0101016 : 0xF0222034, 0xF00C0A14);
        if (st == State.READY || st == State.ACTIVE) {   // a soft inner glow in the technique's colour
            g.fillGradient(x + 1, y + SLOT - 12, x + SLOT - 1, y + SLOT - 1, alpha(accent, 0f), alpha(accent, st == State.ACTIVE ? 0.45f : 0.22f));
        }
        float dim = st == State.LOCKED ? 0.28f : st == State.COOLDOWN ? 0.45f : st == State.LOW ? 0.6f : 1f;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(dim, dim, dim, 1f);
        g.blit(icon(s.icon()), x + 3, y + 3, SLOT - 6, SLOT - 6, 0, 0, 32, 32, 32, 32);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        if (cdFrac > 0) {   // a shade that drains away as the cooldown runs out, and the seconds left
            int top = y + 1 + (int) ((SLOT - 2) * (1 - cdFrac));
            g.fill(x + 1, top, x + SLOT - 1, y + SLOT - 1, 0xA0000000);
            g.fill(x + 1, top, x + SLOT - 1, top + 1, 0x80FFFFFF);
            String sec = s.cd() >= 200 ? String.valueOf((s.cd() + 19) / 20) : String.format("%.1f", s.cd() / 20f);
            small(g, font, sec, x + SLOT / 2f, y + SLOT / 2f - 3, 0.85f, WHITE, true);
        }
        if (st == State.LOCKED) {
            RenderSystem.enableBlend();
            g.blit(icon("locked"), x + SLOT - 11, y + 1, 10, 10, 0, 0, 32, 32, 32, 32);
        }
        if (s.cost() >= 0) {
            String c = String.valueOf(s.cost());
            small(g, font, c, x + SLOT - 2 - font.width(c) * 0.5f, y + SLOT - 6.5f, 0.5f, st == State.LOW ? 0xFFFF6060 : 0xFF9FC4FF, false);
        }
        keyBadge(g, font, key(index), x - 1, y - 1);
    }

    /** A name under a slot, at half size, split onto two lines if it's too wide. */
    static void wrapSmall(GuiGraphics g, Font font, String s, float cx, float y, int maxW, int color) {
        float scale = 0.5f;
        if (font.width(s) * scale <= maxW) {
            small(g, font, s, cx, y, scale, color, true);
            return;
        }
        int cut = s.lastIndexOf(' ', s.length() / 2 + 3);
        if (cut <= 0) cut = s.indexOf(' ');
        if (cut <= 0) {
            small(g, font, s, cx, y, 0.42f, color, true);
            return;
        }
        small(g, font, s.substring(0, cut), cx, y - 2.5f, scale, color, true);
        small(g, font, s.substring(cut + 1), cx, y + 2.5f, scale, color, true);
    }

    private AbilityHud() {}
}
