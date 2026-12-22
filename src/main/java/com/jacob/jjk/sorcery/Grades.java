package com.jacob.jjk.sorcery;

/**
 * Sorcerer grades. Index 0 = Grade 4 (weakest) ... index 4 = Special Grade.
 *
 * Paced for about 16 hours of ordinary play to Special Grade (see balance/model.py for the reasoning): roughly 1.5h
 * at Grade 4, 3h at Grade 3, 4.5h at Grade 2 and 7h at Grade 1. XP comes from exorcising curses (and, a little, from
 * other hostile mobs), clearing cursed sites, and milestones; never from simply using a technique.
 */
public final class Grades {
    /** Jacob's thresholds; the live ones in XP_REQUIRED are these times the server's gradeXpMultiplier. */
    public static final int[] BASE_XP_REQUIRED = {0, 120, 480, 1050, 2600};
    public static final int[] XP_REQUIRED = BASE_XP_REQUIRED.clone();
    static { refresh(); }

    /** Re-reads gradeXpMultiplier; called when the server config loads or changes (it is synced to clients too). */
    public static void refresh() {
        double m = com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.GRADE_XP_MULT, 3.0);
        for (int i = 0; i < XP_REQUIRED.length; i++) XP_REQUIRED[i] = (int) Math.round(BASE_XP_REQUIRED[i] * m);
    }

    /** Grade XP for a kill or an absorbed curse after the server's killXpMultiplier. */
    public static int killXp(int base) {
        return (int) Math.round(base * com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.KILL_XP_MULT, 1.0));
    }
    public static final String[] NAMES = {"Grade 4", "Grade 3", "Grade 2", "Grade 1", "Special Grade"};
    public static final int SPECIAL = 4;

    public static int fromXp(int xp) {
        int grade = 0;
        for (int i = 0; i < XP_REQUIRED.length; i++) {
            if (xp >= XP_REQUIRED[i]) grade = i;
        }
        return grade;
    }

    /** XP needed for the next grade, or -1 at Special Grade. */
    public static int nextXp(int grade) {
        return grade + 1 < XP_REQUIRED.length ? XP_REQUIRED[grade + 1] : -1;
    }

    /** Max health a sorcerer gains per grade: 3.5 hearts, so a Special Grade has 48 (24 hearts) before fingers. */
    public static final int HEALTH_PER_GRADE = 7;

    public static float maxEnergy(int grade, int fingers) {
        return 100 + grade * 50 + fingers * (float) com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.FINGER_ENERGY, 40);
    }

    /** Cursed energy regenerated per second. */
    public static float regenPerSecond(int grade, boolean sixEyes) {
        float base = 3f + grade * 1.5f;
        return sixEyes ? base * 1.5f : base;
    }

    /**
     * How hard the innate techniques with fixed damage hit at each grade: x0.7 at Grade 4 up to x1.5 at Special Grade
     * (Grade 2 is the 1.1x their listed numbers were tuned around). Limitless, the Divergent Fist, Hakari and the
     * restriction arts already add damage per grade, so they don't use this.
     */
    public static float power(int grade) {
        return 0.7f + 0.2f * Math.max(0, Math.min(SPECIAL, grade));
    }

    /**
     * Jujutsu against anything that isn't a player: curse health climbs about 75x from Grade 4 to Special Grade, so a
     * sorcerer's techniques (and shikigami, and cursed-tool abilities) hit mobs harder as they rise. Tuned so a main
     * move kills a same-grade curse in about 3-6 casts and a Special Grade boss in about 8-15 (balance/damage.py).
     * Player-vs-player damage doesn't use this.
     */
    public static final float[] PVE = {1f, 1.3f, 1.9f, 2.4f, 3.5f};

    public static float pve(int grade) {
        return PVE[Math.max(0, Math.min(SPECIAL, grade))];
    }

    private Grades() {}
}
