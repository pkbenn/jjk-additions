package com.jacob.jjk.innate;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Idle Transfiguration: the soul shapes the body, and touching a soul reshapes it.
 * G: Soul Touch, a hand on whatever's in front of you. Soul damage (armour doesn't help) and a stack of Transfigured;
 *    a weakened mob with three stacks is reshaped outright and dies. Players are only ever hurt, never reshaped.
 * V: reshape your own soul: heal and shed what ails you.
 * B: Body Repel: spikes burst out of your body in every direction.
 */
public final class IdleTransfiguration {
    public static final double TOUCH_RANGE = 3.6;

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> touch(p, d);
            case 2 -> {
                if (!Tech.ready(p, d, 2, 30, 300, 1, "Self-Transfiguration")) return;
                p.heal(8 + d.grade() * 2);
                for (var e : new net.minecraft.core.Holder[]{MobEffects.POISON, MobEffects.WITHER, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS})
                    p.removeEffect(e);
                p.removeEffect(ModEffects.BLEEDING);
                p.removeEffect(ModEffects.TRANSFIGURED);
                p.setRemainingFireTicks(0);
                Tech.anim(p, AnimIds.SOUL_HEAL);
                Fx.on(p, FxType.SOUL_HEAL);
                Tech.sound(p, ModSounds.SOUL_HEAL.get(), 1.2f, 1f);
            }
            case 3 -> repel(p, d);
            default -> {}
        }
        Sorcery.sync(p);
    }

    static void touch(ServerPlayer p, SorcererData d) {
        LivingEntity t = Aim.entity(p, TOUCH_RANGE, 0.7, LivingEntity.class, e -> true);
        if (t == null) {
            Sorcery.bar(p, "Nothing in reach to touch", ChatFormatting.GRAY);
            return;
        }
        if (!Tech.ready(p, d, 1, 12, 16, 0, "Soul Touch")) return;
        Tech.anim(p, AnimIds.SOUL_TOUCH);
        Tech.sound(t, ModSounds.SOUL_TOUCH.get(), 1.2f, 0.9f + p.getRandom().nextFloat() * 0.2f);
        soulHit(p, t, 6 + d.grade(), 1);
    }

    /** Soul damage and a stack of Transfigured; a weakened mob at three stacks is reshaped and dies. */
    public static void soulHit(ServerPlayer p, LivingEntity t, float dmg, int stacks) {
        t.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg);
        int lvl = ModEffects.transfigure(t, p, stacks);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, lvl, false, false));
        Fx.onDir(t, FxType.SOUL_TOUCH, t.position().subtract(p.position()), 10 + lvl * 6);
        boolean boss = t.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || (t instanceof com.jacob.jjk.curse.CurseEntity c && c.curseType().isSpecial()) || t instanceof com.jacob.jjk.shadows.MahoragaEntity;
        if (lvl >= 2 && !(t instanceof Player) && !boss && t.isAlive() && t.getHealth() <= t.getMaxHealth() * 0.5f) reshape(p, t);
    }

    static void reshape(ServerPlayer p, LivingEntity t) {
        if (t.level() instanceof ServerLevel sl) Fx.at(sl, FxType.RESHAPE, t.position(), Vec3.ZERO, t.getBbHeight());
        Tech.sound(t, ModSounds.RESHAPE.get(), 1.4f, 1f);
        t.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), Math.max(1000, t.getHealth() * 5));
        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Its soul is reshaped. Nothing of it is left.").withStyle(ChatFormatting.DARK_AQUA), true);
    }

    public static List<LivingEntity> repel(ServerPlayer p, SorcererData d) {
        if (!Tech.ready(p, d, 3, 25, 120, 0, "Body Repel")) return List.of();
        List<LivingEntity> hit = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4.2, 1.5, 4.2),
                e -> Aim.valid(p, e) && e.distanceTo(p) <= 4.5);
        for (LivingEntity e : hit) {
            Vec3 out = e.position().subtract(p.position()).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize();
            soulHit(p, e, 8 * com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade()), 1);
            e.setDeltaMovement(e.getDeltaMovement().add(out.scale(0.9)).add(0, 0.35, 0));
            e.hurtMarked = true;
        }
        Tech.anim(p, AnimIds.BODY_REPEL);
        Fx.on(p, FxType.BODY_REPEL);
        Tech.sound(p, ModSounds.BODY_REPEL.get(), 1.5f, 1f);
        Sorcery.sync(p);
        return hit;
    }

    private IdleTransfiguration() {}
}
