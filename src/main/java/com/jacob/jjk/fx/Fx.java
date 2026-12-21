package com.jacob.jjk.fx;

import com.jacob.jjk.network.FxPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.function.Consumer;

/** Server-side entry point: tells nearby clients to play an effect. All the visuals live in client/fx/ClientFx. */
public final class Fx {
    private static final double RANGE = 128;

    /** Set by the client at startup. Stays a no-op on a dedicated server, so no client classes are ever loaded there. */
    public static Consumer<FxPayload> clientHandler = p -> {};

    public static void at(ServerLevel level, FxType type, Vec3 pos, Vec3 dir, float param) {
        at(level, type, pos, dir, param, RANGE);
    }

    /** For the few effects big enough to be seen from far off (Hollow Purple): send them further than usual. */
    public static void at(ServerLevel level, FxType type, Vec3 pos, Vec3 dir, float param, double range) {
        FxPayload payload = new FxPayload(type.ordinal(), pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z, param, -1);
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, range, payload);
    }

    public static void at(ServerLevel level, FxType type, Vec3 pos) {
        at(level, type, pos, Vec3.ZERO, 0);
    }

    public static void on(Entity entity, FxType type, float param) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        Vec3 pos = entity.position();
        Vec3 look = entity.getLookAngle();
        FxPayload payload = new FxPayload(type.ordinal(), pos.x, pos.y, pos.z, (float) look.x, (float) look.y, (float) look.z, param, entity.getId());
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, RANGE, payload);
    }

    /** An effect attached to an entity, with a direction of our choosing instead of where it's looking. */
    public static void onDir(Entity entity, FxType type, Vec3 dir, float param) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        Vec3 pos = entity.position();
        FxPayload payload = new FxPayload(type.ordinal(), pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z, param, entity.getId());
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, RANGE, payload);
    }

    public static void on(Entity entity, FxType type) {
        on(entity, type, 0);
    }

    /** Send an effect to one player only (prompts and status that nobody else should see). */
    public static void only(net.minecraft.server.level.ServerPlayer player, FxType type, Vec3 pos, Vec3 dir, float param) {
        PacketDistributor.sendToPlayer(player, new FxPayload(type.ordinal(), pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z, param, player.getId()));
    }

    private Fx() {}
}
