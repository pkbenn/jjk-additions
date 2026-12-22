package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JJK Additions: every way a curse can hold a player (coffin, coils, jaws, claws, cloth), and every way out. The rule is
 * that one player alone can always escape: a rhythm of quick-time beats, retried until it works or the hold runs out.
 * A teammate can also hit them loose, and hurting the curse enough makes it let go.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Snares {
    static final ResourceLocation ROOT = JJKMod.id("snared");

    static final class Snare {
        final CurseEntity by;
        final ServerPlayer who;
        final String how;
        final boolean root, carry;
        final double perSecond;
        final Runnable freed, failed;
        final int beats;
        final float health;
        int left, promptIn = 5, beat, hits, age, asked;

        Snare(CurseEntity by, ServerPlayer who, String how, int ticks, boolean root, boolean carry, double perSecond, Runnable freed, Runnable failed) {
            this.by = by;
            this.who = who;
            this.how = how;
            this.left = ticks;
            this.root = root;
            this.carry = carry;
            this.perSecond = perSecond;
            this.freed = freed;
            this.failed = failed;
            this.beats = Math.max(1, (int) Math.round(CurseNumbers.get("traps.beats")));
            this.health = by.getHealth();
        }
    }

    private static final Map<UUID, Snare> HELD = new HashMap<>();
    private static final Map<UUID, Long> GRACE = new HashMap<>();

    /**
     * Take hold of someone. False if it can't be done (not a player, already held, only just got out): the curse should
     * fall back to a plain hit. root: they can't walk. carry: they ride on the curse. perSecond: damage while held.
     * Exactly one of freed (got out) or failed (time ran out) runs.
     */
    public static boolean hold(CurseEntity by, LivingEntity target, String how, int ticks, boolean root, boolean carry, double perSecond, Runnable freed, Runnable failed) {
        if (!(target instanceof ServerPlayer p) || !p.isAlive() || p.isCreative() || p.isSpectator() || HELD.containsKey(p.getUUID()) || holding(by) != null) return false;
        if (p.level().getGameTime() < GRACE.getOrDefault(p.getUUID(), Long.MIN_VALUE) || com.jacob.jjk.protect.JoinProtection.isProtected(p)) return false;
        if (carry) {
            p.stopRiding();
            if (!p.startRiding(by, true)) return false;
        }
        HELD.put(p.getUUID(), new Snare(by, p, how, ticks, root, carry, perSecond, freed, failed));
        if (root) {
            pin(p, Attributes.MOVEMENT_SPEED);
            pin(p, Attributes.JUMP_STRENGTH);
        }
        Sorcery.title(p, Component.empty(), Component.literal(how).withStyle(ChatFormatting.RED));
        return true;
    }

    private static void pin(ServerPlayer p, Holder<Attribute> a) {
        var i = p.getAttribute(a);
        if (i != null) i.addOrUpdateTransientModifier(new AttributeModifier(ROOT, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Who this curse is holding, or null. */
    public static ServerPlayer holding(CurseEntity by) {
        for (Snare s : HELD.values()) if (s.by == by) return s.who;
        return null;
    }

    public static boolean held(Entity e) {
        return HELD.containsKey(e.getUUID());
    }

    /** One beat of the escape, judged on the player's client like every other rhythm here. False if nothing holds them. */
    public static boolean beat(ServerPlayer p, int index, int quality) {
        Snare s = HELD.get(p.getUUID());
        if (s == null) return false;
        if (s.promptIn > 0) return true;   // (an answer to a prompt that's already over)
        if (quality <= 0 || index != s.beat) {
            s.beat = 0;
            s.promptIn = 20;
            p.invulnerableTime = 0;
            if (p.getHealth() > 4) p.hurt(JjkDamage.technique(s.by, s.by), (float) CurseNumbers.get("traps.missDamage"));
        } else if (++s.beat >= s.beats) end(s, true);
        return true;
    }

    /** Let go. free: they got out (the curse's freed action runs); otherwise the hold ran its course. */
    private static void end(Snare s, boolean free) {
        if (HELD.remove(s.who.getUUID()) == null) return;
        GRACE.put(s.who.getUUID(), s.who.level().getGameTime() + Math.round(CurseNumbers.get("traps.graceSeconds") * 20));
        for (Holder<Attribute> a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            var i = s.who.getAttribute(a);
            if (i != null) i.removeModifier(ROOT);
        }
        if (s.who.getVehicle() == s.by) s.who.stopRiding();
        if (s.who.connection != null) Fx.only(s.who, FxType.SEAL_PROMPT, s.who.position(), Vec3.ZERO, 0);   // close the prompt
        (free ? s.freed : s.failed).run();
    }

    public static void release(Entity who) {
        Snare s = HELD.get(who.getUUID());
        if (s != null) end(s, true);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        tick();
    }

    public static void tick() {
        for (Snare s : List.copyOf(HELD.values())) {
            boolean gone = !s.by.isAlive() || s.by.isRemoved() || s.by.isSealed() || s.by.level() != s.who.level() || !s.who.isAlive() || s.who.isRemoved()
                    || s.who.isCreative() || s.who.isSpectator() || s.health - s.by.getHealth() >= s.by.getMaxHealth() * CurseNumbers.get("traps.breakShare")
                    || !s.carry && s.by.distanceToSqr(s.who) > 32 * 32;
            if (gone) {
                end(s, true);
                continue;
            }
            if (--s.left <= 0) {
                end(s, false);
                continue;
            }
            s.who.resetFallDistance();
            if (++s.age % 20 == 0 && s.perSecond > 0 && s.who.getHealth() > 4) {   // being held never finishes anyone off by itself
                s.who.invulnerableTime = 0;
                s.who.hurt(JjkDamage.technique(s.by, s.by), (float) s.perSecond);
            }
            if (s.promptIn == 0 && ++s.asked > 60 + s.beats * CurseNumbers.get("traps.beatTicks")) s.promptIn = 1;   // no answer at all: ask again
            if (HELD.get(s.who.getUUID()) == s && s.promptIn > 0 && --s.promptIn == 0) {
                s.beat = 0;
                s.asked = 0;
                Fx.only(s.who, FxType.SEAL_PROMPT, s.who.position(), new Vec3(s.beats, CurseNumbers.get("traps.beatTicks"), s.who.getRandom().nextInt(1 << 20)), 0);
            }
        }
    }

    /** Teammates punch you loose; the blow itself does nothing to you. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(AttackEntityEvent event) {
        Snare s = HELD.get(event.getTarget().getUUID());
        if (s == null || event.getEntity().level().isClientSide || event.getEntity() == s.who) return;
        event.setCanceled(true);
        if (++s.hits >= CurseNumbers.get("traps.teammateHits")) end(s, true);
    }

    /** Sneaking doesn't get you out of a curse's jaws. */
    @SubscribeEvent
    public static void onDismount(EntityMountEvent event) {
        if (!event.isDismounting() || event.getLevel().isClientSide()) return;
        Snare s = HELD.get(event.getEntityMounting().getUUID());
        if (s != null && s.carry && event.getEntityBeingMounted() == s.by && s.by.isAlive() && !s.by.isRemoved() && s.who.isAlive()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide) release(event.getEntity());
    }

    /** Before the game stores the player: leaving mid-hold must not take the curse out of the world with them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        release(event.getEntity());
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        HELD.clear();
        GRACE.clear();
    }

    private Snares() {}
}
