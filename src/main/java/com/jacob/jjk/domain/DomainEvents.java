package com.jacob.jjk.domain;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.registry.ModBlocks;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.Set;

@EventBusSubscriber(modid = JJKMod.MODID)
public final class DomainEvents {
    static {
        com.jacob.jjk.prison.PrisonRealm.DISTRACTIONS.add(DomainEffects::struck);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        Domains.tick(event.getServer());
        if (event.getServer().getTickCount() % 20 == 0)
            for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) DomainSync.send(p);
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        Domains.clear();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Domains.onLogin(sp);
            DomainSync.send(sp);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sp.getPersistentData().remove(Domains.RETURN_TAG);
    }

    /** A solid hit breaks the hand sign. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && Domains.onHurt(event.getEntity(), event.getNewDamage())
                && !(event.getEntity() instanceof net.minecraft.world.entity.player.Player)
                && event.getSource().getEntity() instanceof net.minecraft.server.level.ServerPlayer by)
            com.jacob.jjk.quest.Milestones.grant(by, com.jacob.jjk.quest.Milestones.CURSE_SIGN_BROKEN);
    }

    /** No leaving a domain's space by any portal or teleport but its own collapse, and no getting in uninvited. */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (Domains.transferring) return;
        Entity e = event.getEntity();
        if (e.level().dimension() == Domains.DIM && Domains.inside(e) != null) {
            event.setCanceled(true);
            return;
        }
        if (event.getDimension() == Domains.DIM && !(e instanceof ServerPlayer sp && sp.hasPermissions(2))) event.setCanceled(true);
    }

    static boolean builder(Player p) {
        return p.isCreative() && p.hasPermissions(2);
    }

    /** Nobody breaks a barrier block outright, not even in creative: it only comes down when the domain does. */
    @SubscribeEvent
    public static void onBreakBarrier(BlockEvent.BreakEvent event) {
        if (event.getState().is(ModBlocks.DOMAIN_BARRIER.get())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel l && l.dimension() == Domains.DIM && !builder(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel l && l.dimension() == Domains.DIM && !(event.getEntity() instanceof Player p && builder(p))) event.setCanceled(true);
    }

    /** Punching the barrier from outside chips at it. */
    @SubscribeEvent
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(ModBlocks.DOMAIN_BARRIER.get())) return;
        Domains.Active a = Domains.barrierAt(event.getLevel(), event.getPos());
        if (a != null && event.getEntity() instanceof ServerPlayer sp) {
            var d = Sorcery.data(sp);
            Domains.hitBarrier(a, sp, event.getPos(), (2 + d.grade() * 1.5f) * (d.fistCharged ? 3 : 1));
        }
    }

    /** Explosions against it hit hard, but don't blow holes in it. Nothing blows up the inside of a domain either. */
    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel l)) return;
        if (l.dimension() == Domains.DIM) {
            event.getAffectedBlocks().clear();
            return;
        }
        Set<Domains.Active> hit = new HashSet<>();
        BlockPos first = null;
        for (var it = event.getAffectedBlocks().iterator(); it.hasNext(); ) {
            BlockPos b = it.next();
            if (!l.getBlockState(b).is(ModBlocks.DOMAIN_BARRIER.get())) continue;
            it.remove();
            Domains.Active a = Domains.barrierAt(l, b);
            if (a != null && hit.add(a)) first = b;
        }
        for (Domains.Active a : hit) Domains.hitBarrier(a, null, first, 12 + event.getExplosion().radius() * 3);
    }

    @SubscribeEvent
    public static void onProjectile(ProjectileImpactEvent event) {
        HitResult r = event.getRayTraceResult();
        if (!(r instanceof BlockHitResult br) || !(event.getEntity().level() instanceof ServerLevel l)) return;
        if (!l.getBlockState(br.getBlockPos()).is(ModBlocks.DOMAIN_BARRIER.get())) return;
        Domains.Active a = Domains.barrierAt(l, br.getBlockPos());
        if (a != null) Domains.hitBarrier(a, null, br.getBlockPos(), 3);
    }

    private DomainEvents() {}
}
