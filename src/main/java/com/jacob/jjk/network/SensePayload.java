package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What a player senses right now: entity ids with what each is (CeSense kinds), and containers holding a finger. */
public record SensePayload(int[] ids, int[] kinds, long[] blocks) implements CustomPacketPayload {
    public static final Type<SensePayload> TYPE = new Type<>(JJKMod.id("sense"));
    public static final StreamCodec<FriendlyByteBuf, SensePayload> STREAM_CODEC = StreamCodec.of(SensePayload::write, SensePayload::read);

    private static void write(FriendlyByteBuf buf, SensePayload p) {
        buf.writeVarIntArray(p.ids);
        buf.writeVarIntArray(p.kinds);
        buf.writeLongArray(p.blocks);
    }

    private static SensePayload read(FriendlyByteBuf buf) {
        return new SensePayload(buf.readVarIntArray(), buf.readVarIntArray(), buf.readLongArray());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SensePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> com.jacob.jjk.client.SenseClient.update(payload));
    }
}
