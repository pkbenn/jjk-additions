package com.jacob.jjk.fx;

/** CAST_ANIM indexes the server sends (they match PlayerAnims.BY_INDEX on the client). */
public final class AnimIds {
    public static final int STUNNED = 34, GATE_OPEN = 35, GATE_SEAL = 36, BREAK_SEAL = 37, REINFORCE = 38;
    public static final int WORM_OPEN = 39, VEIL_RAISE = 40, BLINDFOLD_TIE = 41, BROOM_RIDE = 42, MEDICINE_DRINK = 43, GLASSES_ON = 44, FINGER_EAT = 45;
    public static final int SHADOW_SIGN = 46, NUE_HANG = 47;
    public static final int SPEECH = 48, COUGH = 49, CLAP = 50, BLOOD_COMPRESS = 51, BLOOD_FIRE = 52, SUPERNOVA = 53, RED_SCALE = 54;
    public static final int SPEECH_AREA = 55, SPEECH_HEAVY = 56;
    public static final int SPIRIT_ABSORB = 57, SPIRIT_RELEASE = 58, UZUMAKI = 59, UZUMAKI_FIRE = 60;
    public static final int SOUL_TOUCH = 61, SOUL_HEAL = 62, BODY_REPEL = 63, PROJ_DASH = 64, PROJ_FRAME = 65, EMBER_FLICK = 66, ERUPTION = 67,
            FLAME_WAVE = 68, METEOR = 69, FROST_WAVE = 70, ICE_SPIKES = 71, ENCASE = 72,
            DOMAIN_SIGN = 73, DOMAIN_OPEN = 74, SIMPLE_DOMAIN = 75, RCT_SELF = 76, RCT_OUT = 77,
            ROUGH_PUNCH = 78, SHUTTER_CALL = 79, BALL_RUSH = 80, JACKPOT = 81;
    /** Melee combos, three hits each (rope has one): first index of each family. */
    public static final int FIST_CHARGE = 100, FIST_STRIKE = 101, BLACK_FLASH = 102;
    public static final int QUICKDRAW_STANCE = 13, QUICKDRAW_CUT = 14;
    /** Batch four: Higuruma's sentence, Yuta's ring, Mai's revolver. */
    public static final int JUDGEMENT = 103, RING_RAISE = 104, REVOLVER_FIRE = 105, REVOLVER_RELOAD = 106,
            DODGE_BACK = 107, DODGE_FORWARD = 108, DODGE_LEFT = 109, DODGE_RIGHT = 110;
    public static final int MELEE_FIRST = 82, BLADE = 82, DAGGER = 85, STAFF = 88, HEAVY = 91, SPEAR = 94, HAMMER = 97, ROPE = 99;

    private AnimIds() {}
}
