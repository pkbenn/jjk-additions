package com.jacob.jjk.registry;

import com.jacob.jjk.JJKMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, JJKMod.MODID);

    /**
     * Stunned: can't move, jump, attack, use items or cast. Movement and jumping are zeroed through attributes so the
     * server enforces them; everything else is cancelled in sorcery/Stun. Mobs lose their AI for the duration.
     */
    public static final DeferredHolder<MobEffect, MobEffect> STUNNED = EFFECTS.register("stunned", () -> new Stunned()
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, JJKMod.id("stunned_speed"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.FLYING_SPEED, JJKMod.id("stunned_fly"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.JUMP_STRENGTH, JJKMod.id("stunned_jump"), -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    /** Bleeding: cut by Blood Manipulation. A little damage every second, and a trail of blood. */
    public static final DeferredHolder<MobEffect, MobEffect> BLEEDING = EFFECTS.register("bleeding", Bleeding::new);

    /** Transfigured: a soul being reshaped. Hurts every second; stacks (amplifier 0-2) from Idle Transfiguration. */
    public static final DeferredHolder<MobEffect, MobEffect> TRANSFIGURED = EFFECTS.register("transfigured", Transfigured::new);

    /** JJK Additions: the Kunekune got into your head. Left is right and forward is back (see StunClient). */
    public static final DeferredHolder<MobEffect, MobEffect> REVERSED = EFFECTS.register("reversed", () -> new MobEffect(MobEffectCategory.HARMFUL, 0xE8F0EC) {});

    /** JJK Additions: an arrow of the Marrow Archer's found you. Every curse hits you harder (see CurseScaling). */
    public static final DeferredHolder<MobEffect, MobEffect> MARROW_MARK = EFFECTS.register("marrow_mark", () -> new MobEffect(MobEffectCategory.HARMFUL, 0x96202C) {});

    /** JJK Additions: a Brood Mother's web round your hands: no techniques, no domain (see Sorcery.tryUse). */
    public static final DeferredHolder<MobEffect, MobEffect> WEBBED = EFFECTS.register("webbed", () -> new MobEffect(MobEffectCategory.HARMFUL, 0xE8E2CE) {});

    /** Corruption: what Calamity armour does to its wearer. Amplifier 0-2 = hungry, whispering, withering. */
    public static final DeferredHolder<MobEffect, MobEffect> CORRUPTION = EFFECTS.register("corruption",
            () -> new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x4A1060) {});

    public static final class Transfigured extends MobEffect {
        Transfigured() {
            super(MobEffectCategory.HARMFUL, 0x5FB8A8);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 20 == 0;
        }

        @Override
        public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity e, int amplifier) {
            if (!e.level().isClientSide) {
                e.invulnerableTime = 0;
                e.hurt(source(e, SOUL_BY), 0.5f * (amplifier + 1));   // 0.5 a second per stack
            }
            return true;
        }
    }

    public static final class Bleeding extends MobEffect {
        Bleeding() {
            super(MobEffectCategory.HARMFUL, 0x8A0E14);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 20 == 0;
        }

        @Override
        public boolean applyEffectTick(net.minecraft.world.entity.LivingEntity e, int amplifier) {
            if (!e.level().isClientSide) {
                e.invulnerableTime = 0;
                e.hurt(source(e, BLEED_BY), 1f);   // 1 a second; never stacks
                if (e.level() instanceof net.minecraft.server.level.ServerLevel sl)
                    com.jacob.jjk.fx.Fx.at(sl, com.jacob.jjk.fx.FxType.BLEED, e.getBoundingBox().getCenter(), net.minecraft.world.phys.Vec3.ZERO, e.getBbHeight() * 0.6f);
            }
            return true;
        }
    }

    /** Bleeding lasts 5s; a new cut resets it but doesn't stack. Transfigured lasts 6s; each new stack resets it. */
    public static final int BLEED_TICKS = 100, TRANSFIGURED_TICKS = 120, TRANSFIGURED_MAX = 2;
    /** Who caused the bleeding / the transfiguration, so the damage (and the kill) is theirs. */
    static final java.util.Map<net.minecraft.world.entity.LivingEntity, net.minecraft.world.entity.Entity> BLEED_BY = new java.util.WeakHashMap<>(),
            SOUL_BY = new java.util.WeakHashMap<>();

    /** Cut someone: Bleeding for 5s, reset if they're already bleeding. */
    public static void bleed(net.minecraft.world.entity.LivingEntity e, net.minecraft.world.entity.Entity by) {
        if (e.level().isClientSide) return;
        e.addEffect(new net.minecraft.world.effect.MobEffectInstance(BLEEDING, BLEED_TICKS, 0, false, true), by);
        if (by != null) BLEED_BY.put(e, by);
    }

    /** Reshape someone's soul: one more stack of Transfigured (three at most), and the 6s start over. Returns the stack level (0-2). */
    public static int transfigure(net.minecraft.world.entity.LivingEntity e, net.minecraft.world.entity.Entity by, int stacks) {
        var cur = e.getEffect(TRANSFIGURED);
        int lvl = Math.min(TRANSFIGURED_MAX, (cur == null ? -1 : cur.getAmplifier()) + stacks);
        e.removeEffect(TRANSFIGURED);   // so a same-level stack still restarts the timer
        e.addEffect(new net.minecraft.world.effect.MobEffectInstance(TRANSFIGURED, TRANSFIGURED_TICKS, lvl, false, true), by);
        if (by != null) SOUL_BY.put(e, by);
        return lvl;
    }

    static net.minecraft.world.damagesource.DamageSource source(net.minecraft.world.entity.LivingEntity e,
                                                                 java.util.Map<net.minecraft.world.entity.LivingEntity, net.minecraft.world.entity.Entity> by) {
        var who = by.get(e);
        return who != null && who.isAlive() ? com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(who, who)) : e.damageSources().magic();
    }

    public static final class Stunned extends MobEffect {
        Stunned() {
            super(MobEffectCategory.HARMFUL, 0xF2E36B);
        }
    }

    private ModEffects() {}
}
