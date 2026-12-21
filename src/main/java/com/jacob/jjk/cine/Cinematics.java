package com.jacob.jjk.cine;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Cutscenes and impact frames, server side.
 *
 * A cutscene takes over a player's camera for a moment (the client does the camera work: see client.cine). For it to
 * be fair in a fight, everyone in it is held: they can't move, attack, use items or techniques, and nothing can hurt
 * them (and they can't hurt anyone) until it ends. Nobody outside it can hit them either. Cutscenes are short (about
 * three seconds) and only for Domain Expansion; ordinary hits get impact frames instead, which don't stop anyone.
 *
 * Server config: cinematics.domainCutscenes turns cutscenes off (and with them the hold). Players can turn the camera
 * work off for themselves in the client config; the hold still applies to them, so it stays fair.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Cinematics {
    /** Length of the domain opening cutscene, in ticks: the barrier closing, then the arrival inside. */
    public static final int DOMAIN_TICKS = 62;
    static final ResourceLocation HOLD = JJKMod.id("cutscene_hold");
    /** Who is in a cutscene, and until which game tick. */
    static final Map<UUID, Long> IN = new HashMap<>();

    private Cinematics() {}

    public static boolean enabled() {
        try {
            return com.jacob.jjk.config.ServerConfig.DOMAIN_CUTSCENES.get();
        } catch (IllegalStateException e) {   // (config not loaded yet)
            return true;
        }
    }

    static long now(Entity e) {
        return e.level().getServer() == null ? 0 : e.level().getServer().overworld().getGameTime();
    }

    public static boolean inCutscene(Entity e) {
        Long until = IN.get(e.getUUID());
        return until != null && until > now(e);
    }

    /**
     * A domain opens: the caster (if a player) and every player about to be caught in it get the opening cutscene.
     * casterId is the caster's entity id (the client frames the shot on it); open = a Perfected domain with no barrier.
     */
    public static void domainOpening(LivingEntity caster, Collection<ServerPlayer> viewers, int typeOrdinal, boolean open) {
        if (!enabled() || viewers.isEmpty()) return;
        for (ServerPlayer p : viewers) {
            if (p instanceof net.neoforged.neoforge.common.util.FakePlayer) {   // (no client, no cutscene: other mods' machines, the self-test)
                LAST_VIEWERS.add(p.getUUID());
                continue;
            }
            hold(p, DOMAIN_TICKS);
            Fx.only(p, FxType.CUTSCENE_DOMAIN, caster.position(), new Vec3(caster.getId(), typeOrdinal, open ? 1 : 0), p == caster ? 1 : 0);
        }
    }

    static void hold(ServerPlayer p, int ticks) {
        IN.put(p.getUUID(), now(p) + ticks);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        var jump = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (speed != null && !speed.hasModifier(HOLD)) speed.addTransientModifier(new AttributeModifier(HOLD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if (jump != null && !jump.hasModifier(HOLD)) jump.addTransientModifier(new AttributeModifier(HOLD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    static void release(Player p) {
        IN.remove(p.getUUID());
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        var jump = p.getAttribute(Attributes.JUMP_STRENGTH);
        if (speed != null) speed.removeModifier(HOLD);
        if (jump != null) jump.removeModifier(HOLD);
    }

    /** Test hooks: fake players who would have been shown a cutscene, and holding/releasing one directly. */
    public static final java.util.Set<UUID> LAST_VIEWERS = new java.util.HashSet<>();

    public static void holdForTest(ServerPlayer p, int ticks) {
        hold(p, ticks);
    }

    public static void releaseForTest(ServerPlayer p) {
        release(p);
    }

    /** A signature moment: an impact frame for everyone near enough to see it. strength 0-1. */
    public static void impact(ServerLevel level, Vec3 at, float strength) {
        Fx.at(level, FxType.IMPACT_FRAME, at, Vec3.ZERO, strength, 40);
    }

    // ---------------------------------------------------------------- the hold

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Long until = IN.get(p.getUUID());
        if (until == null) {
            var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && speed.hasModifier(HOLD)) release(p);   // (left over from a crash or a relog)
            return;
        }
        if (until <= now(p)) release(p);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (inCutscene(event.getEntity())) {   // nothing touches someone in a cutscene
            event.setCanceled(true);
            return;
        }
        Entity by = com.jacob.jjk.sorcery.JjkDamage.credit(event.getSource().getEntity());
        if (by != null && inCutscene(by)) event.setCanceled(true);   // and they can't touch anyone
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (inCutscene(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (inCutscene(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (inCutscene(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        release(event.getEntity());
    }
}
