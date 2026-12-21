package com.jacob.jjk.sorcery;

import com.jacob.jjk.network.RerollPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Rerolling an innate technique with a Rebirth Seal.
 *
 * Using a seal shows three techniques, drawn by the same odds as the first-join roll (never the one you have). The three
 * are fixed once drawn: closing the screen and using a seal again shows the same three, so there's no peeking for a
 * better hand. Taking one spends the seal and costs a grade (XP drops to the start of the grade below), and everything
 * that belonged to the old technique goes with it: domain mastery, tamed shikigami, absorbed curses, a strained throat.
 * Grade milestones, fingers, boss boons, Six Eyes and Reverse Cursed Technique stay.
 */
public final class Reroll {
    public static final int CHOICES = 3;

    /** Can this player reroll right now? Null if so, otherwise why not. */
    public static String blocked(ServerPlayer p, SorcererData d) {
        if (d.restriction == Restriction.PHYSICAL) return "You were born without cursed energy: there's no technique to rewrite.";
        if (com.jacob.jjk.domain.Domains.owned(p) != null) return "Not while your domain is open.";
        if (com.jacob.jjk.cine.Cinematics.inCutscene(p)) return "Not now.";
        if (d.takeoverTicks > 0) return "Not while Sukuna is fighting you for your body.";
        return null;
    }

    /** What a player may be offered: not their own technique, and no Puppet Manipulation for the Six Eyes (its frail body would cost them the eyes). */
    static boolean offerable(Innate i, SorcererData d) {
        return i != d.innate && !(i == Innate.PUPPET_MANIPULATION && d.sixEyes);
    }

    /** Draws three different techniques, weighted like the first-join roll. */
    public static List<Innate> draw(SorcererData d, RandomSource r) {
        List<Innate> pool = new ArrayList<>();
        for (Innate i : Innate.values()) if (offerable(i, d)) pool.add(i);
        List<Innate> out = new ArrayList<>();
        while (out.size() < CHOICES && !pool.isEmpty()) {
            int total = 0;
            for (Innate i : pool) total += i.weight;
            int pick = r.nextInt(total);
            for (Innate i : pool) {
                if ((pick -= i.weight) < 0) {
                    out.add(i);
                    pool.remove(i);
                    break;
                }
            }
        }
        return out;
    }

    /** Right-clicked a seal: draw the hand (if there isn't one waiting) and show it. */
    public static void open(ServerPlayer p) {
        SorcererData d = Sorcery.data(p);
        String no = blocked(p, d);
        if (no != null) {
            p.displayClientMessage(Component.literal(no).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (d.rerollChoices.isEmpty()) {
            for (Innate i : draw(d, p.getRandom())) d.rerollChoices.add(i.ordinal());
        }
        if (!(p instanceof FakePlayer)) PacketDistributor.sendToPlayer(p, RerollPayload.of(d));
    }

    /** The seal to spend: the one in hand if there is one, otherwise the first in the inventory. */
    static ItemStack seal(ServerPlayer p) {
        for (var hand : net.minecraft.world.InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (s.is(com.jacob.jjk.registry.ModItems.REBIRTH_SEAL.get())) return s;
        }
        for (ItemStack s : p.getInventory().items) if (s.is(com.jacob.jjk.registry.ModItems.REBIRTH_SEAL.get())) return s;
        return ItemStack.EMPTY;
    }

    /** The client picked one. Checked against the hand the server drew; returns whether it went through. */
    public static boolean pick(ServerPlayer p, int ordinal) {
        SorcererData d = Sorcery.data(p);
        if (!d.rerollChoices.contains(ordinal)) return false;
        if (blocked(p, d) != null) return false;
        ItemStack s = seal(p);
        if (s.isEmpty() && !p.getAbilities().instabuild) {
            p.displayClientMessage(Component.literal("You need a Rebirth Seal.").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!p.getAbilities().instabuild) s.shrink(1);
        apply(p, d, Innate.byId(ordinal));
        return true;
    }

    /** Becomes the new technique, paying the price. */
    static void apply(ServerPlayer p, SorcererData d, Innate to) {
        Innate from = d.innate;
        // what the old technique left in the world
        com.jacob.jjk.innate.SpiritManipulation.recallAll(p, false);
        com.jacob.jjk.shadows.TenShadows.clear(p, "The shadows close with your old technique.");
        com.jacob.jjk.innate.PuppetManipulation.clear(p);
        d.infinity = false;
        // what belonged to it
        d.domainMastery = 0;
        d.shikiTamed = d.shikiLost = d.shikiSelected = 0;
        d.throat = 0;
        d.voiceLost = false;
        d.speechSelected = 0;
        d.spirits.clear();
        d.spiritSel = 0;
        java.util.Arrays.fill(d.innateCd, 0);
        d.redScale = d.bloodCharge = d.supernova = 0;
        // the price
        int grade = d.grade();
        d.xp = Grades.XP_REQUIRED[Math.max(0, grade - 1)];
        d.rerollChoices.clear();
        d.setInnate(to);
        HeavenlyBody.bindToInnate(p, d);   // Puppet Manipulation brings its frail body; leaving it takes the body away
        Sorcery.applyAttributes(p, d);
        d.energy = Math.min(d.energy, d.maxEnergy());
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.REBORN);
        Sorcery.sync(p);

        if (!(p instanceof FakePlayer)) {
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(to.displayName).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Your technique is rewritten").withStyle(ChatFormatting.WHITE)));
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.RCT_AWAKEN.get(), SoundSource.PLAYERS, 1.2f, 0.7f);
        com.jacob.jjk.fx.Fx.at(p.serverLevel(), com.jacob.jjk.fx.FxType.RCT_AWAKEN, p.position().add(0, 1, 0), net.minecraft.world.phys.Vec3.ZERO, 0, 48);
        if (d.restriction != Restriction.PHYSICAL)
            p.sendSystemMessage(Component.literal("Your innate technique: " + to.displayName + " (was " + from.displayName + "). You are now "
                    + Grades.NAMES[d.grade()] + ". Keys: R Divergent Fist, " + to.keys() + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private Reroll() {}
}
