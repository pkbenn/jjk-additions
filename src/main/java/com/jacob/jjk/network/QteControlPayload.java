package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/** Server -> client: open (START) or force-close (STOP) the quick-time event screen. */
public record QteControlPayload(int action, int technique) implements CustomPacketPayload {
    public static final int START = 0;
    public static final int STOP = 1;

    /** Set by the client at startup; stays a no-op on dedicated servers. */
    public static Consumer<QteControlPayload> clientHandler = p -> {};

    public static final Type<QteControlPayload> TYPE = new Type<>(JJKMod.id("qte_control"));
    public static final StreamCodec<ByteBuf, QteControlPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QteControlPayload::action,
            ByteBufCodecs.VAR_INT, QteControlPayload::technique,
            QteControlPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(QteControlPayload p, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(p));
    }
}
