package com.jacob.jjk.protect;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.curse.CurseEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * JJK Additions join protection (server config "protection"). A player who logs in can't be hurt, can't hurt anything
 * (summons included), isn't targeted by curses and can't pick things up, until the earliest of: their client says it
 * has loaded (+1 s), they move a block sideways, attack, use an item or technique, open a container, or the 15 s cap.
 * Held in memory only and checked by cancelling damage, so nothing can stay stuck after a crash. Not on respawn or
 * dimension change. Trading damage with a Special Grade tags a player; logging out tagged means no protection on a
 * rejoin within 5 minutes.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class JoinProtection {
    record State(long until, Vec3 start) {}

    static final Map<UUID, State> PROTECTED = new HashMap<>();
    static final Map<UUID, Long> TAGGED = new HashMap<>();        // server tick the combat tag runs out
    static final Map<UUID, Long> NO_PROTECT = new HashMap<>();    // wall clock ms until which a rejoin gets no protection

    static long now(Entity e) {
        return e.getServer() == null ? 0 : e.getServer().getTickCount();
    }

    static int ticks(net.neoforged.neoforge.common.ModConfigSpec.DoubleValue seconds, double fallback) {
        return (int) Math.round(ServerConfig.get(seconds, fallback) * 20);
    }

    public static boolean isProtected(Entity e) {
        return e instanceof Player p && isProtected(p, now(p));
    }

    public static boolean isProtected(Player p, long now) {
        State s = PROTECTED.get(p.getUUID());
        return s != null && now < s.until;
    }

    public static boolean isTagged(Player p) {
        Long t = TAGGED.get(p.getUUID());
        return t != null && now(p) < t;
    }

    /** Login: protection, unless they logged out mid-fight within the last few minutes. */
    public static void login(ServerPlayer p, long now) {
        Long until = NO_PROTECT.remove(p.getUUID());
        if (until != null && System.currentTimeMillis() < until) {
            p.sendSystemMessage(Component.literal("You logged out mid-fight: no join protection this time.").withStyle(ChatFormatting.RED));
            return;
        }
        PROTECTED.put(p.getUUID(), new State(now + ticks(ServerConfig.JOIN_PROTECTION_CAP, 15), p.position()));
    }

    public static void logout(ServerPlayer p) {
        PROTECTED.remove(p.getUUID());
        if (isTagged(p))
            NO_PROTECT.put(p.getUUID(), System.currentTimeMillis() + (long) (ServerConfig.get(ServerConfig.RELOG_NO_PROTECT_MINUTES, 5) * 60_000));
        TAGGED.remove(p.getUUID());
    }

    /** The client finished loading: a short grace, then protection ends (never later than the cap). */
    public static void loaded(Player p, long now) {
        State s = PROTECTED.get(p.getUUID());
        if (s == null) return;
        long at = now + ticks(ServerConfig.JOIN_LOADED_GRACE, 1);
        if (at < s.until) PROTECTED.put(p.getUUID(), new State(at, s.start));
    }

    public static void end(Player p) {
        if (PROTECTED.remove(p.getUUID()) != null && p instanceof ServerPlayer sp && !(sp instanceof FakePlayer))
            sp.displayClientMessage(Component.literal("Join protection ended").withStyle(ChatFormatting.GRAY), true);
    }

    /** Ends it on the cap, or a block of sideways movement. */
    public static void tick(Player p, long now) {
        State s = PROTECTED.get(p.getUUID());
        if (s == null) return;
        double dx = p.getX() - s.start.x, dz = p.getZ() - s.start.z;
        double move = ServerConfig.get(ServerConfig.JOIN_MOVE_BLOCKS, 1.0);
        if (now >= s.until || dx * dx + dz * dz > move * move) end(p);
    }

    public static void tag(Player p) {
        TAGGED.put(p.getUUID(), now(p) + ticks(ServerConfig.COMBAT_TAG_SECONDS, 30));
    }

    /** The player behind an attacker: itself, a summon's master, or a projectile's shooter (one level of each). */
    public static Player ownerOf(Entity e) {
        for (int i = 0; i < 3 && e != null; i++) {
            if (e instanceof Player p) return p;
            if (e instanceof CurseEntity c) e = c.master();
            else if (e instanceof com.jacob.jjk.shadows.ShikigamiEntity s) e = s.owner();
            else if (e instanceof com.jacob.jjk.puppet.PuppetEntity pe) e = pe.owner();
            else if (e instanceof OwnableEntity o) e = o.getOwner();
            else if (e instanceof TraceableEntity t) e = t.getOwner();
            else return null;
        }
        return null;
    }

    /** Should this hit be cancelled? Protected victims take nothing but void and /kill; protected players deal nothing. */
    public static boolean blocks(LivingEntity victim, DamageSource src) {
        if (isProtected(victim) && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        return isProtected(ownerOf(src.getEntity())) || isProtected(ownerOf(src.getDirectEntity()));
    }

    static boolean special(Entity e) {
        return e instanceof CurseEntity c && !c.isServant() && c.curseType().isSpecial();
    }

    // ------------------------------------------------------------------ events

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) login(p, now(p));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) logout(p);
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) tick(p, now(p));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (blocks(event.getEntity(), event.getSource())) event.setCanceled(true);
    }

    /** Combat tag: a Special Grade hurt a player, or a player (or their summon) hurt a Special Grade. */
    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        Entity by = event.getSource().getEntity();
        if (event.getEntity() instanceof Player p && (special(by) || special(event.getSource().getDirectEntity()))) tag(p);
        if (special(event.getEntity())) {
            Player p = ownerOf(by);
            if (p != null) tag(p);
        }
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof CurseEntity && isProtected(event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (isProtected(event.getPlayer())) event.setCanPickup(TriState.FALSE);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        end(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        end(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        end(event.getEntity());
    }

    @SubscribeEvent
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        end(event.getEntity());
    }

    @SubscribeEvent
    public static void onContainer(PlayerContainerEvent.Open event) {
        end(event.getEntity());
    }

    // ------------------------------------------------------------------ "my client has loaded"

    public record LoadedPayload() implements CustomPacketPayload {
        public static final Type<LoadedPayload> TYPE = new Type<>(JJKMod.id("loaded"));
        public static final StreamCodec<ByteBuf, LoadedPayload> STREAM_CODEC = StreamCodec.unit(new LoadedPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(LoadedPayload p, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer sp) loaded(sp, now(sp));
            });
        }
    }

    @EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
    public static final class Client {
        static boolean sent;

        @SubscribeEvent
        public static void onLogin(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
            sent = false;
        }

        @SubscribeEvent
        public static void onTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (sent || mc.player == null || mc.level == null || mc.player.tickCount < 2
                    || mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) return;
            sent = true;
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new LoadedPayload());
        }
    }

    private JoinProtection() {}
}
