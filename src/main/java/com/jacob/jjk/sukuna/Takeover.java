package com.jacob.jjk.sukuna;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sukuna taking the vessel's body. For up to 20 seconds he moves it and fights with it: blinking to whoever is
 * nearest (friend or foe, he doesn't care) and cutting them down with Dismantle and Cleave. The vessel can't walk,
 * swing or cast; all they can do is fight him for control (mash jump). Enough of that and he lets go early.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Takeover {
    public static final int TICKS = 400;
    static final ResourceLocation HOLD = JJKMod.id("takeover_hold");
    /** Presses needed to throw him off: more the more of him you've eaten. */
    public static int needed(SorcererData d) {
        return Math.min(50, 26 + d.fingers);
    }

    static final Map<UUID, Integer> RESIST = new HashMap<>();
    static final Map<UUID, Integer> TARGET = new HashMap<>();
    static final Map<UUID, Long> LAST_PRESS = new HashMap<>();

    private Takeover() {}

    public static void start(ServerPlayer p, SorcererData d) {
        d.takeoverTicks = TICKS;
        RESIST.put(p.getUUID(), 0);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, TICKS, 2, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, TICKS, 1, false, false));
        hold(p, true);
        if (p.isUsingItem()) p.stopUsingItem();
        Sorcery.title(p, Component.literal("Sukuna has taken control").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.literal("Know your place, fool.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.TAKEOVER.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.4f, 1f);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SUKUNA_LAUGH.get(), net.minecraft.sounds.SoundSource.HOSTILE, 1.2f, 1.05f);
        Fx.on(p, FxType.TAKEOVER_START);
        for (ServerPlayer o : p.serverLevel().getPlayers(o -> o != p && o.distanceTo(p) < 32))
            Sorcery.bar(o, "Sukuna has taken " + p.getGameProfile().getName() + "'s body - keep away!", ChatFormatting.DARK_RED);
        Sorcery.sync(p);
    }

    /** No walking, no jumping: the body isn't theirs. */
    static void hold(ServerPlayer p, boolean on) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        var jump = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (on) {
            if (speed != null && !speed.hasModifier(HOLD)) speed.addTransientModifier(new AttributeModifier(HOLD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            if (jump != null && !jump.hasModifier(HOLD)) jump.addTransientModifier(new AttributeModifier(HOLD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else {
            if (speed != null) speed.removeModifier(HOLD);
            if (jump != null) jump.removeModifier(HOLD);
        }
    }

    public static boolean possessed(Player p) {
        return p instanceof ServerPlayer sp && Sorcery.data(sp).takeoverTicks > 0;
    }

    /** Who Sukuna goes for: whoever's nearest and alive, anyone at all. */
    static LivingEntity prey(ServerPlayer p) {
        LivingEntity best = null;
        double bd = 16 * 16;
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), e -> e != p && e.isAlive() && !(e instanceof ArmorStand)
                && !(e instanceof Player o && (o.isCreative() || o.isSpectator())) && !e.isInvulnerable())) {
            double d = e.distanceToSqr(p);
            if (d < bd) {
                bd = d;
                best = e;
            }
        }
        return best;
    }

    /** Every tick while he has the body. */
    public static void tick(ServerPlayer p, SorcererData d) {
        d.takeoverTicks--;
        if (d.takeoverTicks % 4 == 0) Fx.on(p, FxType.TAKEOVER_AURA);
        hold(p, true);
        int t = TICKS - d.takeoverTicks;
        if (p.isInWater() || p.isInLava()) p.setDeltaMovement(p.getDeltaMovement().x, Math.max(p.getDeltaMovement().y, 0.12), p.getDeltaMovement().z); if (p.isInWater() || p.isInLava()) p.hurtMarked = true;   // he won't drown in his own vessel
        LivingEntity prey = t > 20 ? prey(p) : null;   // a second to settle into the body first
        if (prey != null) {
            Integer was = TARGET.put(p.getUUID(), prey.getId());
            if (was == null || was != prey.getId() || d.takeoverTicks % 10 == 0)
                Fx.only(p, FxType.TAKEOVER_LOOK, p.position(), new Vec3(prey.getId(), 0, 0), 0);
            double dist = prey.distanceTo(p);
            float power = 5 + d.fingers * 0.35f;
            if (d.takeoverTicks % 30 == 0 && dist > 5) Shrine.flashStep(p, prey, 2.2);
            if (d.takeoverTicks % 16 == 0 || t == 21) {   // the first strike as soon as he's settled in
                p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
                if (prey.distanceTo(p) <= 3.5) Shrine.cleave(p, prey, power, 0.06f);
                else Shrine.dismantle(p, prey, power);
            }
        }
        if (d.takeoverTicks <= 0) end(p, d, false);
    }

    /** The vessel fighting him: called with the presses they made since the last packet. */
    public static void resist(ServerPlayer p, int presses) {
        SorcererData d = Sorcery.data(p);
        if (d.takeoverTicks <= 0 || presses <= 0) return;
        long now = p.level().getGameTime();
        Long last = LAST_PRESS.put(p.getUUID(), now);
        presses = Math.min(presses, last != null && now - last < 2 ? 1 : 2);   // no faster than a person can mash
        int r = RESIST.merge(p.getUUID(), presses, Integer::sum);
        int need = com.jacob.jjk.curse.BossRewards.carrying(p, com.jacob.jjk.curse.BossRewards.BEARERS_SHACKLE) ? needed(d) * 3 / 4 : needed(d);
        Fx.only(p, FxType.TAKEOVER_RESIST, p.position(), Vec3.ZERO, Math.min(1f, r / (float) need));
        if (r >= need) {
            end(p, d, true);
            com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.TAKEOVER_RESISTED);
        }
    }

    public static void end(ServerPlayer p, SorcererData d, boolean thrownOff) {
        d.takeoverTicks = 0;
        RESIST.remove(p.getUUID());
        TARGET.remove(p.getUUID());
        hold(p, false);
        p.removeEffect(MobEffects.DAMAGE_BOOST);
        p.removeEffect(MobEffects.DAMAGE_RESISTANCE);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, false, true));
        p.sendSystemMessage(Component.literal(thrownOff ? "You force Sukuna back down." : "Sukuna loses interest and lets you have your body back... for now.")
                .withStyle(thrownOff ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        Fx.only(p, FxType.TAKEOVER_RESIST, p.position(), Vec3.ZERO, -1);
        Sorcery.sync(p);
    }

    /** Logging in mid-takeover (or after a crash): the hold mustn't stick. */
    public static void clean(ServerPlayer p) {
        if (Sorcery.data(p).takeoverTicks > 0) return;
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.hasModifier(HOLD)) hold(p, false);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (possessed(event.getEntity())) event.setCanceled(true);   // the swings are his, not yours
    }

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (possessed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (possessed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) clean(sp);
    }
}
