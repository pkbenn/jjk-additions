package com.jacob.jjk.innate;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** Shared bits for the innate techniques: cooldown and cost checks, sounds, animations. */
final class Tech {
    /** Ready to use slot (cooldown done, grade high enough, enough cursed energy)? Pays the energy and sets the cooldown if so. */
    static boolean ready(ServerPlayer p, SorcererData d, int slot, float ce, int cooldown, int minGrade, String name) {
        if (d.grade() < minGrade) {
            Sorcery.bar(p, name + " needs " + Grades.NAMES[minGrade], ChatFormatting.GRAY);
            return false;
        }
        if (d.innateCd[slot] > 0) {
            Sorcery.bar(p, String.format("%s ready in %.1fs", name, d.innateCd[slot] / 20f), ChatFormatting.GRAY);
            return false;
        }
        float cost = ce * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return false;
        }
        d.energy -= cost;
        d.innateCd[slot] = cooldown;
        return true;
    }

    static void anim(ServerPlayer p, int id) {
        Fx.on(p, FxType.CAST_ANIM, id);
    }

    static void sound(Entity at, SoundEvent s, float vol, float pitch) {
        at.level().playSound(null, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    private Tech() {}
}
