package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.sorcery.Sorcery;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: "I pressed the key for technique N". The server checks everything else. */
public record TechniquePayload(int technique) implements CustomPacketPayload {
    public static final Type<TechniquePayload> TYPE = new Type<>(JJKMod.id("technique"));
    public static final StreamCodec<ByteBuf, TechniquePayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(TechniquePayload::new, TechniquePayload::technique);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TechniquePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer p) {
                com.jacob.jjk.protect.JoinProtection.end(p);   // using a technique ends join protection
                Sorcery.tryUse(p, payload.technique());
            }
        });
    }
}
