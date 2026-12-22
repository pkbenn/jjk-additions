package com.jacob.jjk.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JJK Additions: every tunable number of the Phase 7 curses, in jjk-server.toml under [newCurses.<curse>].
 * Damage is before curseDamageMultiplier. Health and melee are the curse's base attributes: override health with bossHealth.
 */
public final class CurseNumbers {
    private static final Map<String, Double> DEFAULTS = new LinkedHashMap<>();
    private static final Map<String, String> COMMENTS = new HashMap<>();
    private static final Map<String, ModConfigSpec.DoubleValue> VALUES = new HashMap<>();

    static {
        add("fairness.burstShare", 0.6, "The most of a player's maximum health that wild curses can take in any one second, all of them together. 1 or more turns it off.");
        add("fairness.visitorLeavesSeconds", 5, "A boss that came looking for someone goes away this long after killing them, if nobody else is fighting it.");
        add("wild.nightVisitChance", 0.01, "Chance each nightfall, rolled for every Grade 1+ player in the Overworld, that one of the roaming Special Grades comes for them.");
        add("wild.dimensionRollMinutes", 10, "Minutes between the rolls for Grade 1+ players in the Nether and the End.");
        add("wild.dimensionChance", 0.1, "Chance per roll, per player, that one of that dimension's own Special Grades appears nearby.");
        add("wild.minGrade", 3, "Lowest grade they come for: 3 = Grade 1, 4 = Special Grade.");
        add("wild.leaveMinutes", 5, "A night visitor leaves after sunrise once it has gone this many real minutes without a fight.");
        add("traps.beats", 3, "Quick-time beats to escape any hold (coffin, coils, jaws, claws...). Alone is always enough.");
        add("traps.beatTicks", 14, "Ticks between beats.");
        add("traps.missDamage", 1, "Damage for a missed beat. A new try starts a second later.");
        add("traps.teammateHits", 3, "Hits on a held player by someone else that also free them.");
        add("traps.breakShare", 0.04, "Losing this share of its health also makes a curse let go.");
        add("traps.graceSeconds", 8, "Nobody can be held again this soon after getting out.");

        add("nine_tailed_courtesan.copies", 3, "False copies each time she splits (at 75, 50 and 25% health). A copy has six tails, she has nine.");
        add("nine_tailed_courtesan.copySeconds", 20, "How long the copies last. They never deal damage themselves.");
        add("nine_tailed_courtesan.copyBurnDamage", 3, "Hitting a copy burns you for this much, and it vanishes.");
        add("nine_tailed_courtesan.foxfireDamage", 6, "Each foxfire that lands (the ring on the ground shows where).");
        add("nine_tailed_courtesan.lashDamage", 9, "Her tails sweeping round her.");
        add("pox_mother.coffinSeconds", 9, "How long the coffin holds before the gravestone falls (long enough for two tries at the beats).");
        add("pox_mother.gravestoneDamage", 12, "The gravestone, if you never got out.");
        add("pox_mother.miasmaDamage", 2, "Her pox cloud, twice a second while you stand in it (it also poisons).");
        add("pox_mother.miasmaRadius", 5, "Blocks.");
        add("gashadokuro.risingDeaths", 500, "Mobs that must die in one chunk in one day for it to rise there that night. 0 turns that off.");
        add("gashadokuro.stompDamage", 14, "Its foot, inside the ring.");
        add("gashadokuro.stompRadius", 4.5, "Blocks.");
        add("gashadokuro.boneDamage", 8, "Each falling bone.");
        add("gashadokuro.gripDamage", 14, "The bite, if you don't break its grip.");
        add("gashadokuro.gripSeconds", 8, "How long it holds you before it bites.");
        add("quake_catfish.waveDamage", 8, "A ground wave that passes while your feet are on the ground. Jump it.");
        add("quake_catfish.waveReach", 16, "Blocks a wave travels.");
        add("quake_catfish.breachDamage", 13, "Bursting up under you, inside the ring.");
        add("falling_daruma.crushDamage", 13, "Landing on you.");
        add("falling_daruma.crushRadius", 3, "Blocks.");
        add("falling_daruma.warnTicks", 20, "How long its shadow shows before it drops.");
        add("hollow_worm.burstDamage", 9, "Coming up under you.");
        add("hollow_worm.swallowSeconds", 8, "How long it keeps you down.");
        add("hollow_worm.digestDamage", 1, "Each second inside it.");
        add("hollow_worm.cutOutShare", 0.04, "Share of its health you take with you when you cut your way out.");
        add("sky_ray.diveDamage", 7, "Its tail, on the way past.");
        add("roc_winged_curse.carryHeight", 12, "Blocks it lifts you before it lets go.");
        add("roc_winged_curse.carrySeconds", 6, "How long it carries you.");
        add("roc_winged_curse.gustDamage", 5, "Its wing beat.");
        add("rainbow_serpent.coilSeconds", 7, "How long it squeezes.");
        add("rainbow_serpent.coilDamage", 1, "Each second in its coils.");
        add("cloth_wraith.wrapSeconds", 8, "How long it stays round your face.");
        add("cloth_wraith.wrapDamage", 0.5, "Each second.");
        add("pack_ox.chargeDamage", 7, "Its charge.");
        add("hasshaku_sama.nights", 3, "Nights she keeps coming back for the player she marked.");
        add("hasshaku_sama.wardRadius", 6, "Soul fire, lanterns, torches or campfires this close to you keep her away.");
        add("hasshaku_sama.reachDamage", 8, "Her long arm.");
        add("tenome.hearing", 24, "Blocks it hears sprinting, jumping, fighting and casting from.");
        add("tenome.forgetSeconds", 3, "Seconds of quiet (sneak, or stand still) before it loses you.");
        add("tenome.palmDamage", 7, "Its slap.");
        add("kunekune.stareSeconds", 3, "Watching it this long from further than 6 blocks turns your controls around.");
        add("kunekune.stareRange", 48, "Blocks.");
        add("kunekune.reverseSeconds", 5, "How long they stay turned around.");
        add("kunekune.whipDamage", 8, "Its arms.");
        add("okiku.shriekDamage", 14, "What waits at nine.");
        add("okiku.shriekRadius", 10, "Blocks.");
        add("okiku.resetShare", 0.08, "A technique hit resets the count; so does any one hit worth this share of her health.");
        add("paper_lantern.spitDamage", 2, "Its fire. It never lights blocks.");
        add("gaki.healPerBite", 4, "Health it gets back when a hit eats a piece of food from your hotbar.");
        add("nure_onna.coilSeconds", 7, "How long she holds on.");
        add("nure_onna.coilDamage", 1, "Each second in her coils.");
        add("overtime_salaryman.towerChance", 0.06, "Chance each minute, at night, that he turns up near a player inside a company tower.");
        add("overtime_salaryman.memoDamage", 5, "His paperwork.");
    }

    private static void add(String key, double def, String comment) {
        DEFAULTS.put(key, def);
        COMMENTS.put(key, comment);
    }

    static void define(ModConfigSpec.Builder b) {
        b.comment("JJK Additions: the Phase 7 curses.").push("newCurses");
        for (var e : DEFAULTS.entrySet()) VALUES.put(e.getKey(), b.comment(COMMENTS.get(e.getKey())).defineInRange(e.getKey(), e.getValue(), 0.0, 100000.0));
        b.pop();
    }

    public static double get(String key) {
        var v = VALUES.get(key);
        if (v == null) throw new IllegalArgumentException("no such curse number: " + key);
        return ServerConfig.get(v, DEFAULTS.get(key));
    }

    private CurseNumbers() {}
}
