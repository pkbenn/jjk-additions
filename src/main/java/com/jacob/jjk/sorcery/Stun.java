package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Stuns: a hard stop. A stunned player can't move, jump, attack, use items, cast or answer QTEs (the camera still
 * turns); a stunned mob or curse stands still and its abilities are cut off. Stuns don't chain: once one wears off the
 * target can't be stunned again for 2s, and another within 10s only lasts half as long.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Stun {
    public static final int IMMUNE_AFTER = 40;
    public static final int DIMINISH_WINDOW = 200;

    private record State(long end, long immuneUntil) {}

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Map<UUID, LivingEntity> ACTIVE = new HashMap<>();

    public static boolean isStunned(Entity e) {
        return e instanceof LivingEntity l && l.hasEffect(ModEffects.STUNNED);
    }

    /** Try to stun. Returns the ticks actually applied (0 if it was resisted). */
    public static int apply(LivingEntity target, int ticks, Entity source) {
        if (target.level().isClientSide || !target.isAlive() || ticks <= 0) return 0;
        if (target instanceof net.minecraft.world.entity.player.Player pl && (pl.isCreative() || pl.isSpectator())) return 0;
        if (isStunned(target)) return 0;
        long now = target.level().getGameTime();
        State st = STATES.get(target.getUUID());
        if (st != null && now < st.immuneUntil) {
            Fx.on(target, FxType.STUN_RESIST);
            return 0;
        }
        if (st != null && now - st.end < DIMINISH_WINDOW) ticks = Math.max(10, ticks / 2);
        target.addEffect(new MobEffectInstance(ModEffects.STUNNED, ticks, 0, false, false, true), source);
        STATES.put(target.getUUID(), new State(now + ticks, now + ticks + IMMUNE_AFTER));
        ACTIVE.put(target.getUUID(), target);
        interrupt(target);
        Fx.on(target, FxType.STUN, ticks);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.STUN.get(),
                SoundSource.PLAYERS, 1f, 0.95f + target.getRandom().nextFloat() * 0.1f);
        if (target instanceof ServerPlayer sp) Sorcery.bar(sp, "STUNNED", ChatFormatting.YELLOW);
        return ticks;
    }

    /** Whatever the target was doing stops: items in use, QTEs, prompts, curse wind-ups, mob pathing. */
    private static void interrupt(LivingEntity target) {
        if (target.isUsingItem()) target.stopUsingItem();
        if (target instanceof ServerPlayer sp) {
            Qte.interrupt(sp);
            SorcererData d = Sorcery.data(sp);
            d.parryOpen = false;
            d.fistCharged = false;
            Fx.on(sp, FxType.CAST_ANIM, -1);
        }
        if (target instanceof CurseEntity c) c.interruptAbility();
        if (target instanceof Mob m) m.getNavigation().stop();
    }

    /** Server tick: hold stunned mobs in place, and forget expired stuns. */
    public static void tick() {
        for (Iterator<Map.Entry<UUID, LivingEntity>> it = ACTIVE.entrySet().iterator(); it.hasNext(); ) {
            LivingEntity e = it.next().getValue();
            if (e.isRemoved() || !e.isAlive() || !isStunned(e)) {
                it.remove();
                continue;
            }
            if (e instanceof Mob m) {
                m.getNavigation().stop();
                Vec3 v = m.getDeltaMovement();
                if (m.onGround() || m.isNoGravity()) m.setDeltaMovement(v.x * 0.2, m.isNoGravity() ? 0 : v.y, v.z * 0.2);
            }
        }
        if (STATES.size() > 512) {   // drop long-finished entries so the map can't grow forever
            STATES.entrySet().removeIf(en -> !ACTIVE.containsKey(en.getKey()) && STATES.size() > 256);
        }
    }

    public static void clear() {
        STATES.clear();
        ACTIVE.clear();
    }

    // ---------------------------------------------------------------- what a stun blocks

    @SubscribeEvent
    public static void onIncoming(LivingIncomingDamageEvent event) {
        Entity src = event.getSource().getEntity();
        if (src != null && src == event.getSource().getDirectEntity() && isStunned(src)) event.setCanceled(true);   // no melee while dazed
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLeftBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (isStunned(event.getEntity())) event.setNewSpeed(0);
    }

    @SubscribeEvent
    public static void onStartUsing(LivingEntityUseItemEvent.Start event) {
        if (isStunned(event.getEntity())) event.setCanceled(true);
    }

    private Stun() {}
}
