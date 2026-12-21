package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: the domain you're in (type -1 if none), and your own domain timers, for the HUD. */
public record DomainPayload(int domain, int left, float barrier, String owner, int burnout, int domainCd, int simpleCd, boolean simple, int rct)
        implements CustomPacketPayload {
    public static final Type<DomainPayload> TYPE = new Type<>(JJKMod.id("domain"));
    public static final StreamCodec<FriendlyByteBuf, DomainPayload> STREAM_CODEC = StreamCodec.of(DomainPayload::write, DomainPayload::read);

    private static void write(FriendlyByteBuf b, DomainPayload p) {
        b.writeVarInt(p.domain + 1);
        b.writeVarInt(p.left);
        b.writeFloat(p.barrier);
        b.writeUtf(p.owner, 64);
        b.writeVarInt(p.burnout);
        b.writeVarInt(p.domainCd);
        b.writeVarInt(p.simpleCd);
        b.writeBoolean(p.simple);
        b.writeVarInt(p.rct);
    }

    private static DomainPayload read(FriendlyByteBuf b) {
        return new DomainPayload(b.readVarInt() - 1, b.readVarInt(), b.readFloat(), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DomainPayload p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.jacob.jjk.client.ClientDomain.update(p));
    }
}
