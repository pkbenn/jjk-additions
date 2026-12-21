package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.sorcery.SorcererData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.function.Consumer;

/** Server -> client: open the Rebirth Seal screen with the techniques on offer and what taking one costs. */
public record RerollPayload(List<Integer> choices, int current, int grade, int mastery) implements CustomPacketPayload {
    public static Consumer<RerollPayload> clientHandler = p -> {};

    public static final Type<RerollPayload> TYPE = new Type<>(JJKMod.id("reroll"));
    public static final StreamCodec<ByteBuf, RerollPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(8)), RerollPayload::choices,
            ByteBufCodecs.VAR_INT, RerollPayload::current,
            ByteBufCodecs.VAR_INT, RerollPayload::grade,
            ByteBufCodecs.VAR_INT, RerollPayload::mastery,
            RerollPayload::new);

    public static RerollPayload of(SorcererData d) {
        return new RerollPayload(List.copyOf(d.rerollChoices), d.innate.ordinal(), d.grade(), d.domainMastery);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RerollPayload p, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(p));
    }
}
