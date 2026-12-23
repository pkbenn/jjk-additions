package com.jacob.jjk.sorcery;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** Per-player sorcerer state, stored as a data attachment on the player. */
public class SorcererData implements INBTSerializable<CompoundTag> {
    // Saved
    public float energy = 100;
    public int xp;
    /** Domain mastery points (DomainMastery). */
    public int domainMastery;
    /** JJK Additions: a domain picked with Kenjaku's Choice (DomainType name), in place of the technique's own; "" for none. */
    public String domainChoice = "";
    /** Late-game bosses this player has helped exorcise at least once (CurseType ids): see BossRewards. */
    public java.util.Set<String> bossesBeaten = new java.util.HashSet<>();
    /** Infinity (Limitless + Six Eyes): up or not (not saved: it's down after a relog), and when it can be raised after breaking. */
    public boolean infinity;
    public long infinityReadyAt;
    /** Set when a Divergent Fist rolled its Black Flash early, against Infinity: onFistHit must land it as one. */
    public boolean forceBlackFlash;
    public int fingers;
    public boolean sixEyes;
    public boolean rolledSixEyes;
    public Restriction restriction = Restriction.NONE;
    public boolean rolledRestriction;
    /** Innate technique, rolled at first join. Saves from before Ten Shadows existed load as Limitless. */
    public Innate innate = Innate.LIMITLESS;
    public boolean rolledInnate;
    /** Ten Shadows: shikigami tamed / destroyed for good (bits by Shiki ordinal), and the one selected on G. */
    public int shikiTamed, shikiLost, shikiSelected;
    /** Not saved: which slots are out right now (bits by Slot ordinal; +8 for a ritual in progress), for the HUD. */
    public transient int shikiOut;
    /** Cursed Speech: how strained the throat is (0-100+), whether the voice is gone, and the command picked on G. */
    public float throat;
    public boolean voiceLost;
    public int speechSelected;
    /** Domain Expansion: game time it can be used again, and until when the technique is burnt out afterwards. */
    public long domainReadyAt, burnoutUntil;
    /** Simple Domain: game time it can be raised again. */
    public long simpleReadyAt;
    /** Idle Death Gamble, not saved: Fever (0-100, raises the odds of the next gamble), when it last rose, and jackpot ticks left. */
    public transient float fever;
    public transient long feverAt;
    public transient int jackpotTicks;
    /** Not saved: a Concealment Barrier of theirs is active (their max cursed energy is 20% lower while it is). */
    public transient boolean concealing;
    /** Reverse Cursed Technique: understood (once, at death's door). */
    public boolean rctAwakened;
    /** Cooldowns for the G / V / B keys of the newer techniques (ticks). Not saved. */
    public transient int[] innateCd = new int[5];
    /** Blood Manipulation: Flowing Red Scale ticks left (negative: the crash afterwards). Not saved. */
    public transient int redScale;
    /** Blood Manipulation wind-ups in progress (ticks left). Not saved. */
    public transient int bloodCharge, supernova;
    /** Boogie Woogie: the thing marked to be swapped on B, and for how much longer. Not saved. */
    public transient net.minecraft.world.entity.Entity boogieMark;
    public transient int boogieMarkTicks;
    /** Cursed Spirit Manipulation: absorbed curses (CurseType ids, in the order taken) and the one picked on G. */
    public java.util.List<String> spirits = new java.util.ArrayList<>();
    public int spiritSel;
    /** Rebirth Seal: the three techniques on offer (Innate ordinals), fixed until one is taken (see Reroll). */
    public java.util.List<Integer> rerollChoices = new java.util.ArrayList<>();
    /** Not saved: an absorption or Uzumaki in progress. */
    public transient net.minecraft.world.entity.Entity absorbing;
    public transient int absorbTicks, uzumaki, spiritOutCache;
    /** Curses exorcised, by CurseType id. Geto's technique will draw on this. */
    public final java.util.Map<String, Integer> exorcised = new java.util.HashMap<>();

    // Not saved (resets on relog)
    public final int[] cooldowns = new int[Technique.values().length];
    public boolean fistCharged;
    public int fistTimer;
    public int takeoverTicks;
    /** Technique whose quick-time event is in progress, or -1. */
    public int qteTechnique = -1;
    public int qteTicks;
    public int purpleStage;
    public boolean charging;
    public int chargeTicks;
    public boolean qtePerfect;
    // Heavenly Restriction (body) state
    public boolean blowCharged;
    public int blowTimer;
    public boolean leaping;
    public int leapTicks;
    public int unshackledTicks;
    // Cursed tools
    public float dragonCharge;
    public long dragonChargeTick;
    /** Dragon-Bone parry prompt: open after a block, answered once by the client. */
    public boolean parryOpen;
    public long parryTick;
    public int parryAttacker = -1;
    public float parryAmount;
    /** Kashimo's Staff static stacks, and when the last one was added. */
    public int staticCharge;
    public long staticTick;
    /** Mei Mei's crows: when they're back for another Bird Strike. */
    public long crowsBackAt;
    public long noFallUntil;

    public boolean tamed(com.jacob.jjk.shadows.Shiki s) {
        return (shikiTamed & s.bit()) != 0;
    }

    public boolean lost(com.jacob.jjk.shadows.Shiki s) {
        return (shikiLost & s.bit()) != 0;
    }

    /** Become a Ten Shadows user: the Divine Dogs come tamed. */
    public void setInnate(Innate i) {
        innate = i;
        rolledInnate = true;
        if (i == Innate.TEN_SHADOWS && shikiTamed == 0) shikiTamed = com.jacob.jjk.shadows.Shiki.DOG_WHITE.bit() | com.jacob.jjk.shadows.Shiki.DOG_BLACK.bit();
    }

    public int totalExorcised() {
        int n = 0;
        for (int v : exorcised.values()) n += v;
        return n;
    }

    public int grade() {
        return Grades.fromXp(xp);
    }

    public float maxEnergy() {
        float max = switch (restriction) {
            case PHYSICAL -> 0;
            case CURSED -> Grades.maxEnergy(grade(), fingers) * 2.5f + com.jacob.jjk.curse.BossRewards.bonusEnergy(this);
            default -> Grades.maxEnergy(grade(), fingers) + com.jacob.jjk.curse.BossRewards.bonusEnergy(this);
        };
        return concealing ? max * (1 - com.jacob.jjk.world.Concealment.CE_PENALTY) : max;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        tag.putFloat("energy", energy);
        tag.putInt("xp", xp);
        tag.putInt("domainMastery", domainMastery);
        tag.putString("domainChoice", domainChoice);
        net.minecraft.nbt.ListTag beaten = new net.minecraft.nbt.ListTag();
        for (String b : bossesBeaten) beaten.add(net.minecraft.nbt.StringTag.valueOf(b));
        tag.put("bossesBeaten", beaten);
        tag.putLong("infinityReadyAt", infinityReadyAt);
        tag.putInt("fingers", fingers);
        tag.putBoolean("sixEyes", sixEyes);
        tag.putBoolean("rolledSixEyes", rolledSixEyes);
        tag.putInt("restriction", restriction.ordinal());
        tag.putBoolean("rolledRestriction", rolledRestriction);
        tag.putInt("innate", innate.ordinal());
        tag.putBoolean("rolledInnate", rolledInnate);
        tag.putInt("shikiTamed", shikiTamed);
        tag.putInt("shikiLost", shikiLost);
        tag.putInt("shikiSelected", shikiSelected);
        tag.putFloat("throat", throat);
        tag.putBoolean("voiceLost", voiceLost);
        tag.putInt("speechSelected", speechSelected);
        tag.putLong("domainReadyAt", domainReadyAt);
        tag.putLong("burnoutUntil", burnoutUntil);
        tag.putLong("simpleReadyAt", simpleReadyAt);
        tag.putBoolean("rctAwakened", rctAwakened);
        var sp = new net.minecraft.nbt.ListTag();
        for (String id : spirits) sp.add(net.minecraft.nbt.StringTag.valueOf(id));
        tag.put("spirits", sp);
        tag.putInt("spiritSel", spiritSel);
        tag.putIntArray("rerollChoices", rerollChoices);
        CompoundTag ex = new CompoundTag();
        exorcised.forEach(ex::putInt);
        tag.put("exorcised", ex);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        energy = tag.getFloat("energy");
        xp = tag.getInt("xp");
        domainMastery = tag.getInt("domainMastery");
        domainChoice = tag.getString("domainChoice");
        bossesBeaten.clear();
        for (net.minecraft.nbt.Tag t : tag.getList("bossesBeaten", net.minecraft.nbt.Tag.TAG_STRING)) bossesBeaten.add(com.jacob.jjk.curse.CurseType.currentId(t.getAsString()));
        infinityReadyAt = tag.getLong("infinityReadyAt");
        fingers = tag.getInt("fingers");
        sixEyes = tag.getBoolean("sixEyes");
        rolledSixEyes = tag.getBoolean("rolledSixEyes");
        restriction = Restriction.byId(tag.getInt("restriction"));
        rolledRestriction = tag.getBoolean("rolledRestriction");
        if (tag.contains("innate")) {
            innate = Innate.byId(tag.getInt("innate"));
            rolledInnate = tag.getBoolean("rolledInnate");
        } else {   // an existing sorcerer from before techniques were rolled: they keep Limitless
            innate = Innate.LIMITLESS;
            rolledInnate = true;
        }
        shikiTamed = tag.getInt("shikiTamed");
        shikiLost = tag.getInt("shikiLost");
        shikiSelected = tag.getInt("shikiSelected");
        throat = tag.getFloat("throat");
        voiceLost = tag.getBoolean("voiceLost");
        speechSelected = tag.getInt("speechSelected");
        domainReadyAt = tag.getLong("domainReadyAt");
        burnoutUntil = tag.getLong("burnoutUntil");
        simpleReadyAt = tag.getLong("simpleReadyAt");
        rctAwakened = tag.getBoolean("rctAwakened");
        spirits = new java.util.ArrayList<>();
        for (var t : tag.getList("spirits", net.minecraft.nbt.Tag.TAG_STRING)) spirits.add(com.jacob.jjk.curse.CurseType.currentId(t.getAsString()));
        spiritSel = tag.getInt("spiritSel");
        rerollChoices = new java.util.ArrayList<>();
        for (int i : tag.getIntArray("rerollChoices")) rerollChoices.add(i);
        exorcised.clear();
        CompoundTag ex = tag.getCompound("exorcised");
        for (String k : ex.getAllKeys()) exorcised.merge(com.jacob.jjk.curse.CurseType.currentId(k), ex.getInt(k), Integer::sum);
    }
}
