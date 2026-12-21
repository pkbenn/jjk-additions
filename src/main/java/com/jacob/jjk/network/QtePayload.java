package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.sorcery.Qte;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: progress/result of a quick-time event. */
public record QtePayload(int technique, int action, int value) implements CustomPacketPayload {
    public static final int RESULT = 0;   // value: 0 = failed, 1 = good, 2 = perfect
    public static final int STAGE = 1;    // Hollow Purple stage reached: 1 Blue, 2 Red, 3 charging
    public static final int RELEASE = 2;  // Hollow Purple released

    public static final Type<QtePayload> TYPE = new Type<>(JJKMod.id("qte"));
    public static final StreamCodec<ByteBuf, QtePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QtePayload::technique,
            ByteBufCodecs.VAR_INT, QtePayload::action,
            ByteBufCodecs.VAR_INT, QtePayload::value,
            QtePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(QtePayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp) Qte.onClient(sp, p.technique(), p.action(), p.value());
        });
    }
}
