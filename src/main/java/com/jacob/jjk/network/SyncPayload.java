package com.jacob.jjk.network;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.ClientData;
import com.jacob.jjk.sorcery.SorcererData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server -> client: the player's sorcerer stats, for the HUD. */
public record SyncPayload(float energy, float maxEnergy, int xp, int fingers, boolean sixEyes,
                          boolean fistCharged, int takeoverTicks, int[] cooldowns, int restriction, boolean blowCharged, float dragonCharge,
                          int innate, int shikiTamed, int shikiLost, int shikiSelected, int shikiOut,
                          float throat, boolean voiceLost, int speechSelected, int[] innateCd, int redScale, boolean marked,
                          int[] spirits, int spiritSel, int spiritOut, int uzumaki, float fever, int jackpot, int domainMastery, boolean infinity, int infinityCd, int domain) implements CustomPacketPayload {

    public static final Type<SyncPayload> TYPE = new Type<>(JJKMod.id("sync"));
    public static final StreamCodec<FriendlyByteBuf, SyncPayload> STREAM_CODEC = StreamCodec.of(SyncPayload::write, SyncPayload::read);

    public static SyncPayload from(SorcererData d) {
        return from(d, 0);
    }

    /** now = the server's game time, for the cooldowns sent as ticks left. */
    public static SyncPayload from(SorcererData d, long now) {
        return new SyncPayload(d.energy, d.maxEnergy(), d.xp, d.fingers, d.sixEyes, d.fistCharged, d.takeoverTicks, d.cooldowns.clone(), d.restriction.ordinal(), d.blowCharged, d.dragonCharge,
                d.innate.ordinal(), d.shikiTamed, d.shikiLost, d.shikiSelected, d.shikiOut,
                d.throat, d.voiceLost, d.speechSelected, d.innateCd.clone(), d.redScale, com.jacob.jjk.innate.BoogieWoogie.hasMark(d),
                com.jacob.jjk.innate.SpiritManipulation.ordinals(d), d.spiritSel, com.jacob.jjk.innate.SpiritManipulation.outCount(d), d.uzumaki, d.fever, d.jackpotTicks, d.domainMastery, d.infinity, (int) Math.max(0, Math.min(Integer.MAX_VALUE, d.infinityReadyAt - now)),
                ordinalOr(com.jacob.jjk.domain.DomainType.of(d)));
    }

    static int ordinalOr(com.jacob.jjk.domain.DomainType t) {
        return t == null ? -1 : t.ordinal();
    }

    private static void write(FriendlyByteBuf buf, SyncPayload p) {
        buf.writeFloat(p.energy);
        buf.writeFloat(p.maxEnergy);
        buf.writeVarInt(p.xp);
        buf.writeVarInt(p.fingers);
        buf.writeBoolean(p.sixEyes);
        buf.writeBoolean(p.fistCharged);
        buf.writeVarInt(p.takeoverTicks);
        buf.writeVarIntArray(p.cooldowns);
        buf.writeVarInt(p.restriction);
        buf.writeBoolean(p.blowCharged);
        buf.writeFloat(p.dragonCharge);
        buf.writeVarInt(p.innate);
        buf.writeVarInt(p.shikiTamed);
        buf.writeVarInt(p.shikiLost);
        buf.writeVarInt(p.shikiSelected);
        buf.writeVarInt(p.shikiOut);
        buf.writeFloat(p.throat);
        buf.writeBoolean(p.voiceLost);
        buf.writeVarInt(p.speechSelected);
        buf.writeVarIntArray(p.innateCd);
        buf.writeVarInt(p.redScale);
        buf.writeBoolean(p.marked);
        buf.writeVarIntArray(p.spirits);
        buf.writeVarInt(p.spiritSel);
        buf.writeVarInt(p.spiritOut);
        buf.writeVarInt(p.uzumaki);
        buf.writeFloat(p.fever);
        buf.writeVarInt(p.jackpot);
        buf.writeVarInt(p.domainMastery);
        buf.writeBoolean(p.infinity);
        buf.writeVarInt(p.infinityCd);
        buf.writeVarInt(p.domain + 1);
    }

    private static SyncPayload read(FriendlyByteBuf buf) {
        return new SyncPayload(buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarIntArray(), buf.readVarInt(), buf.readBoolean(), buf.readFloat(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readFloat(), buf.readBoolean(), buf.readVarInt(), buf.readVarIntArray(), buf.readVarInt(), buf.readBoolean(),
                buf.readVarIntArray(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt() - 1);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientData.update(payload));
    }
}
