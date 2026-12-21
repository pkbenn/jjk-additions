package com.jacob.jjk.prison;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.registry.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Keeps prisoners in (and safe, and still), and lets things out when the cube is lost. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class PrisonEvents {
    static boolean jailed(Entity e) {
        return e instanceof ServerPlayer sp && sp.level().dimension() == PrisonRealm.DIM && PrisonRealm.isPrisoner(sp);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        PrisonRealm.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        PrisonRealm.clear();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) PrisonRealm.onLogin(sp);
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) PrisonRealm.onDeath(sp);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) PrisonRealm.onRespawn(sp);
    }

    /**
     * Changing dimension: portals (nether, end, and any modded portal or warp door), cross-dimension ender pearls,
     * /tp and /execute in, and other mods' dimension teleports all go through this. A prisoner can't leave, and no one
     * else gets in except an operator (to look around) or the Prison Realm itself.
     */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (PrisonRealm.transferring) return;
        Entity e = event.getEntity();
        if (e instanceof ServerPlayer sp && PrisonRealm.isPrisoner(sp)) {
            event.setCanceled(true);
            return;
        }
        if (event.getDimension() == PrisonRealm.DIM && !(e instanceof ServerPlayer sp && sp.hasPermissions(2))) event.setCanceled(true);
    }

    /** Teleports that stay in the same dimension: ender pearls, chorus fruit, /tp, /spreadplayers, and mods that fire it. */
    @SubscribeEvent
    public static void onTeleport(net.neoforged.neoforge.event.entity.EntityTeleportEvent event) {
        if (!PrisonRealm.transferring && event.getEntity() instanceof ServerPlayer sp && PrisonRealm.isPrisoner(sp)) event.setCanceled(true);
    }

    /** No mounting anything in there (a mount or vehicle could carry them through a wall or a portal). */
    @SubscribeEvent
    public static void onMount(net.neoforged.neoforge.event.entity.EntityMountEvent event) {
        if (event.isMounting() && jailed(event.getEntityMounting())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLeftBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseEntityAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    /** Eating, drinking, drawing a bow, charging a modded item: none of it starts. */
    @SubscribeEvent
    public static void onStartUsing(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Start event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (jailed(event.getEntity())) event.setNewSpeed(0);
    }

    /** Nothing in the realm can be broken, by anyone or anything. Explosions included. */
    @SubscribeEvent
    public static void onExplode(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension() == PrisonRealm.DIM) event.getAffectedBlocks().clear();
    }

    @SubscribeEvent
    public static void onAnyBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level l && l.dimension() == PrisonRealm.DIM && !event.getPlayer().isCreative()) event.setCanceled(true);
    }

    /** No portal can be lit in the realm. */
    @SubscribeEvent
    public static void onPortal(BlockEvent.PortalSpawnEvent event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level l && l.dimension() == PrisonRealm.DIM) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        if (jailed(event.getEntity()) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (jailed(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (jailed(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onDrop(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
        if (jailed(event.getPlayer())) {   // nothing leaves your hands in there
            event.getPlayer().getInventory().add(event.getEntity().getItem());
            event.setCanceled(true);
        }
    }

    /** A dropped cube that's destroyed (lava, void, despawning) lets its prisoner out. Picked up or unloaded: nothing. */
    @SubscribeEvent
    public static void onItemGone(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity ie) || !(event.getLevel() instanceof ServerLevel sl)) return;
        var reason = ie.getRemovalReason();
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        var stack = ie.getItem();
        if (stack.isEmpty() || !stack.is(ModItems.PRISON_REALM.get()) || !PrisonRealm.occupied(stack)) return;
        PrisonRealm.cubeDestroyed(sl, stack, ie.position());
    }

    private PrisonEvents() {}
}
