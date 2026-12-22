package com.jacob.jjk.client;

import com.jacob.jjk.network.SyncPayload;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Technique;

/** Client-side copy of this player's sorcerer stats. Plain fields only, so it is safe to reference from common code. */
public final class ClientData {
    public static float energy;
    public static float maxEnergy = 100;
    public static int xp;
    public static int fingers;
    public static boolean sixEyes;
    public static boolean fistCharged;
    public static int takeoverTicks;
    public static int restriction;
    public static boolean blowCharged;
    public static float dragonCharge;
    public static int innate, shikiTamed, shikiLost, shikiSelected, shikiOut;
    public static float throat;
    public static boolean voiceLost, marked;
    public static int speechSelected, redScale;
    public static int[] innateCd = new int[4];
    public static int[] spirits = new int[0];
    public static int spiritSel, spiritOut, uzumaki;
    /** Idle Death Gamble: Fever, and jackpot ticks left. */
    public static float fever;
    public static int jackpot;
    public static int domainMastery;
    /** JJK Additions: the domain this player casts (DomainType ordinal), -1 for none (Simple Domain). */
    public static int domain = -1;
    public static boolean infinity;
    /** Ticks until a broken Infinity can be raised, counted down here between syncs. */
    public static int infinityCd;
    public static int[] cooldowns = new int[Technique.values().length];

    public static void update(SyncPayload p) {
        energy = p.energy();
        maxEnergy = p.maxEnergy();
        xp = p.xp();
        fingers = p.fingers();
        sixEyes = p.sixEyes();
        fistCharged = p.fistCharged();
        takeoverTicks = p.takeoverTicks();
        cooldowns = p.cooldowns();
        restriction = p.restriction();
        blowCharged = p.blowCharged();
        dragonCharge = p.dragonCharge();
        innate = p.innate();
        shikiTamed = p.shikiTamed();
        shikiLost = p.shikiLost();
        shikiSelected = p.shikiSelected();
        shikiOut = p.shikiOut();
        throat = p.throat();
        voiceLost = p.voiceLost();
        speechSelected = p.speechSelected();
        innateCd = p.innateCd();
        redScale = p.redScale();
        marked = p.marked();
        spirits = p.spirits();
        spiritSel = p.spiritSel();
        spiritOut = p.spiritOut();
        uzumaki = p.uzumaki();
        fever = p.fever();
        jackpot = p.jackpot();
        domainMastery = p.domainMastery();
        domain = p.domain();
        infinity = p.infinity();
        infinityCd = p.infinityCd();
    }

    public static int grade() {
        return Grades.fromXp(xp);
    }

    private ClientData() {}
}
