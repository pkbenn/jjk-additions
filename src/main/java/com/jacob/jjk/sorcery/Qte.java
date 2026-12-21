package com.jacob.jjk.sorcery;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.network.QteControlPayload;
import com.jacob.jjk.network.QtePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Server side of the quick-time events. Blue, Red and Hollow Purple only go off if the player passes their QTE
 * (the QTE itself runs on the client in QteScreen). A failed QTE fizzles: it still costs energy and a short cooldown.
 */
public final class Qte {
    /** Give up on a QTE the client never finished (e.g. it crashed). */
    private static final int TIMEOUT = 20 * 30;
    private static final int FIZZLE_COOLDOWN = 40;
    private static final int PURPLE_FIZZLE_COOLDOWN = 200;
    /** Cursed energy per second spent while Hollow Purple is charging. */
    private static final float PURPLE_DRAIN = 12f;

    /** Called by Sorcery.tryUse once the technique passed all checks. */
    public static void begin(ServerPlayer p, SorcererData d, Technique t) {
        d.qteTechnique = t.ordinal();
        d.qteTicks = 0;
        d.purpleStage = 0;
        d.charging = false;
        d.chargeTicks = 0;
        d.qtePerfect = false;
        PacketDistributor.sendToPlayer(p, new QteControlPayload(QteControlPayload.START, t.ordinal()));
        com.jacob.jjk.fx.Fx.on(p, com.jacob.jjk.fx.FxType.QTE_FOCUS, t.ordinal());   // everyone sees you gathering it
    }

    public static void onClient(ServerPlayer p, int technique, int action, int value) {
        SorcererData d = Sorcery.data(p);
        if (d.qteTechnique != technique) return;
        Technique t = Technique.byId(technique);
        if (t == null) return;

        switch (action) {
            case QtePayload.RESULT -> {
                if (value <= 0) {
                    fizzle(p, d, t);
                } else if (t != Technique.HOLLOW_PURPLE) {
                    succeed(p, d, t, value >= 2);
                } else {
                    d.qtePerfect |= value >= 2; // Purple: the Red stage can be perfect
                }
            }
            case QtePayload.STAGE -> {
                if (t != Technique.HOLLOW_PURPLE || value <= d.purpleStage || value > 3) return;
                d.purpleStage = value;
                Fx.on(p, FxType.PURPLE_STAGE, value);
                if (value == 1) Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.PURPLE_STAGE1.get(), 1f, 1f);
                if (value == 2) Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.PURPLE_STAGE2.get(), 1f, 1f);
                if (value == 3) {
                    float cost = (t.cost * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes));
                    if (d.energy < cost) {
                        Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
                        fizzle(p, d, t);
                        return;
                    }
                    d.energy -= cost;
                    d.charging = true;
                    d.chargeTicks = 0;
                    Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.PURPLE_READY.get(), 1.2f, 1f);
                }
            }
            case QtePayload.RELEASE -> {
                if (t == Technique.HOLLOW_PURPLE && d.charging) releasePurple(p, d);
            }
        }
        Sorcery.sync(p);
    }

    /** Per-player tick while a QTE or a Purple charge is running. */
    public static void tick(ServerPlayer p, SorcererData d) {
        if (d.qteTechnique < 0) return;
        Technique t = Technique.byId(d.qteTechnique);
        if (t == null) {
            clear(d);
            return;
        }
        if (++d.qteTicks > TIMEOUT || d.takeoverTicks > 0) {
            fizzle(p, d, t);
            stopScreen(p);
            return;
        }
        if (d.charging) {
            d.chargeTicks++;
            d.energy -= PURPLE_DRAIN * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes) / 20f;
            if (d.chargeTicks % 10 == 0) {
                float f = PurpleScale.fraction(d.chargeTicks);
                Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.PURPLE_LOOP.get(), 0.6f + f, 0.85f + f * 0.3f); // the QTE screen shows the charge itself
            }
            if (d.energy <= 0 || d.chargeTicks >= PurpleScale.MAX_CHARGE) {
                d.energy = Math.max(0, d.energy);
                releasePurple(p, d);
                stopScreen(p);
            }
        }
    }

    private static void succeed(ServerPlayer p, SorcererData d, Technique t, boolean perfect) {
        float cost = (t.cost * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes));
        clear(d);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        d.energy -= cost;
        d.cooldowns[t.ordinal()] = t.cooldown;
        if (perfect) Sorcery.bar(p, "PERFECT " + t.displayName, ChatFormatting.GOLD);
        switch (t) {
            case BLUE -> Sorcery.castBlue(p, d, perfect);
            case RED -> Sorcery.castRed(p, d, perfect);
            default -> {}
        }
    }

    private static void releasePurple(ServerPlayer p, SorcererData d) {
        int charge = d.chargeTicks;
        boolean perfect = d.qtePerfect;
        clear(d);
        Technique t = Technique.HOLLOW_PURPLE;
        d.cooldowns[t.ordinal()] = t.cooldown;
        Fx.on(p, FxType.PURPLE_END, 1);
        Sorcery.castPurple(p, perfect ? Math.min(PurpleScale.MAX_CHARGE, charge + 20) : charge);
    }

    /** A failed QTE. Hollow Purple that fails while charging collapses in the caster's hands. */
    public static void fizzle(ServerPlayer p, SorcererData d, Technique t) {
        boolean collapse = t == Technique.HOLLOW_PURPLE && d.charging;
        clear(d);
        ServerLevel level = (ServerLevel) p.level();
        if (collapse) {
            d.cooldowns[t.ordinal()] = PURPLE_FIZZLE_COOLDOWN;
            Fx.on(p, FxType.PURPLE_END, 2);
            p.hurt(level.damageSources().magic(), 6f);
            Vec3 back = p.getLookAngle().scale(-1.6).add(0, 0.5, 0);
            p.setDeltaMovement(back);
            p.hurtMarked = true;
            Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.PURPLE_COLLAPSE.get(), 1.2f, 1f);
            Sorcery.title(p, Component.empty(), Component.literal("Hollow Purple collapsed!").withStyle(ChatFormatting.DARK_PURPLE));
        } else {
            float cost = (t.cost * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes)) * 0.5f;
            d.energy = Math.max(0, d.energy - cost);
            d.cooldowns[t.ordinal()] = t == Technique.HOLLOW_PURPLE ? PURPLE_FIZZLE_COOLDOWN / 2 : FIZZLE_COOLDOWN;
            if (t == Technique.HOLLOW_PURPLE) Fx.on(p, FxType.PURPLE_END, 0);
            Fx.on(p, FxType.FIZZLE);
            Sorcery.playSound(p, com.jacob.jjk.registry.ModSounds.FIZZLE.get(), 0.9f, 1f);
            Sorcery.bar(p, t.displayName + " fizzled...", ChatFormatting.GRAY);
        }
        Sorcery.sync(p);
    }

    /** Knocked out of a QTE (stunned, sealed): it fizzles and the screen closes. */
    public static void interrupt(ServerPlayer p) {
        SorcererData d = Sorcery.data(p);
        if (d.qteTechnique < 0) return;
        Technique t = Technique.byId(d.qteTechnique);
        if (t == null) clear(d); else fizzle(p, d, t);
        stopScreen(p);
    }

    private static void clear(SorcererData d) {
        d.qteTechnique = -1;
        d.qteTicks = 0;
        d.purpleStage = 0;
        d.charging = false;
        d.chargeTicks = 0;
        d.qtePerfect = false;
    }

    private static void stopScreen(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, new QteControlPayload(QteControlPayload.STOP, -1));
        com.jacob.jjk.fx.Fx.on(p, com.jacob.jjk.fx.FxType.QTE_FOCUS, -1);
    }

    private Qte() {}
}
