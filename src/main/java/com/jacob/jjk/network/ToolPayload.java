package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.tool.ToolEvents;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: a cursed tool action that needed client input (QTE results: Ratio, parry, Resonance beats). */
public record ToolPayload(int action, int entityId, int value) implements CustomPacketPayload {
    public static final int RATIO = 0; // value: 0 = miss, 1 = good, 2 = perfect (7:3)
    public static final int PARRY = 1; // entityId = attacker, value = quality
    public static final int RESONANCE_BEAT = 2; // entityId = beat index, value = quality
    public static final int UNRAVEL = 3; // entityId = the curse, value = quality
    public static final int RATIO_AIM = 4; // entityId = target (-1 = cancelled)
    public static final int BREAK_BEAT = 5; // Break the Seal: entityId = beat index, value = quality
    public static final int REINFORCE = 6; // holder tightening the seal: value = quality
    public static final int REACH = 7; // Idle Death Gamble: the ball dropped for a reach, value = quality
    public static final int SWING = 8; // a cursed weapon swung at the air (hits are seen on the server already)
    public static final int DODGE = 9; // value = (forward + 1) * 3 + (left + 1) from the movement keys held
    public static final int INFINITY = 11; // the Infinity key
    public static final int REROLL = 12; // Rebirth Seal: value = the Innate ordinal picked
    public static final int SPIRIT_RELEASE = 13; // release wheel: value = the CurseType ordinal
    public static final int SPIRIT_MASS = 14; // hold V: value 1 start, 0 cancel, 2 finish
    public static final int RESIST = 10; // fighting Sukuna for the body: value = presses since the last packet

    public static final Type<ToolPayload> TYPE = new Type<>(JJKMod.id("tool"));
    public static final StreamCodec<ByteBuf, ToolPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ToolPayload::action,
            ByteBufCodecs.VAR_INT, ToolPayload::entityId,
            ByteBufCodecs.VAR_INT, ToolPayload::value,
            ToolPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ToolPayload p, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || (com.jacob.jjk.sorcery.Stun.isStunned(sp) && p.action() != RESIST)) return;   // dazed: no answers
            switch (p.action()) {
                case RATIO -> ToolEvents.ratio(sp, p.entityId(), p.value());
                case PARRY -> ToolEvents.parry(sp, p.entityId(), p.value());
                case RESONANCE_BEAT -> ToolEvents.resonanceBeat(sp, p.entityId(), p.value());
                case UNRAVEL -> com.jacob.jjk.tool.BatchThree.unravel(sp, p.entityId(), p.value());
                case RATIO_AIM -> ToolEvents.ratioAim(sp, p.entityId());
                case BREAK_BEAT -> {
                    if (!com.jacob.jjk.curse.Snares.beat(sp, p.entityId(), p.value())) com.jacob.jjk.prison.PrisonRealm.breakBeat(sp, p.entityId(), p.value());
                }
                case REINFORCE -> com.jacob.jjk.prison.PrisonRealm.reinforce(sp, p.value());
                case REACH -> com.jacob.jjk.innate.IdleDeathGamble.answer(sp, p.value());
                case SWING -> com.jacob.jjk.tool.ToolSwings.swing(sp);
                case DODGE -> com.jacob.jjk.sorcery.Dodge.dodge(sp, p.value());
                case RESIST -> com.jacob.jjk.sukuna.Takeover.resist(sp, p.value());
                case INFINITY -> com.jacob.jjk.sorcery.Infinity.toggle(sp);
                case REROLL -> com.jacob.jjk.sorcery.Reroll.pick(sp, p.value());
                case SPIRIT_RELEASE -> com.jacob.jjk.innate.SpiritManipulation.releaseType(sp, p.value());
                case SPIRIT_MASS -> com.jacob.jjk.innate.SpiritManipulation.mass(sp, p.value());
                default -> {}
            }
        });
    }
}
