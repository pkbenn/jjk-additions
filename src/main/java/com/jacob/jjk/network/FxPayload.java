package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: play a visual effect. */
public record FxPayload(int fx, double x, double y, double z, float dx, float dy, float dz, float param, int entityId)
        implements CustomPacketPayload {

    public static final Type<FxPayload> TYPE = new Type<>(JJKMod.id("fx"));
    public static final StreamCodec<FriendlyByteBuf, FxPayload> STREAM_CODEC = StreamCodec.of(FxPayload::write, FxPayload::read);

    public Vec3 pos() {
        return new Vec3(x, y, z);
    }

    public Vec3 dir() {
        return new Vec3(dx, dy, dz);
    }

    private static void write(FriendlyByteBuf buf, FxPayload p) {
        buf.writeVarInt(p.fx);
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeFloat(p.dx);
        buf.writeFloat(p.dy);
        buf.writeFloat(p.dz);
        buf.writeFloat(p.param);
        buf.writeVarInt(p.entityId + 1);
    }

    private static FxPayload read(FriendlyByteBuf buf) {
        return new FxPayload(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readVarInt() - 1);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> Fx.clientHandler.accept(payload));
    }
}
