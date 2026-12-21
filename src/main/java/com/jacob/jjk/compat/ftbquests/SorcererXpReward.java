package com.jacob.jjk.compat.ftbquests;

import com.jacob.jjk.sorcery.Sorcery;
import dev.architectury.networking.NetworkManager;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftbquests.net.NotifyRewardMessage;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** FTB Quests reward "jjk:sorcerer_xp": grade XP (the mod's own, not vanilla experience). */
public class SorcererXpReward extends Reward {
    private int xp;

    public SorcererXpReward(long id, Quest quest) {
        super(id, quest);
        xp = 10;
    }

    @Override
    public RewardType getType() {
        return FtbQuestsCompat.SORCERER_XP;
    }

    @Override
    public void writeData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.writeData(nbt, provider);
        nbt.putInt("xp", xp);
    }

    @Override
    public void readData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.readData(nbt, provider);
        xp = nbt.getInt("xp");
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeVarInt(xp);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        xp = buffer.readVarInt();
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addInt("xp", xp, v -> xp = v, 10, 1, 100000).setNameKey("jjk.ftbquests.sorcerer_xp");
    }

    @Override
    public boolean claim(ServerPlayer player, boolean notify) {
        Sorcery.addXp(player, Sorcery.data(player), xp);
        Sorcery.sync(player);
        if (notify) NetworkManager.sendToPlayer(player, new NotifyRewardMessage(id, getAltTitle(), Color4I.empty(), disableRewardScreenBlur));
        return true;
    }

    @Override
    public MutableComponent getAltTitle() {
        return Component.translatable("jjk.ftbquests.sorcerer_xp").append(": ").append(Component.literal("+" + xp).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public String getButtonText() {
        return "+" + xp;
    }
}
