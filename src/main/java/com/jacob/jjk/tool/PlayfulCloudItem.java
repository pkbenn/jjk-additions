package com.jacob.jjk.tool;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Playful Cloud: right-click spins it around you in a whirlwind of blows. */
public class PlayfulCloudItem extends CursedToolItem {
    public static final int COOLDOWN = 100;
    /** Its own weight; everything the wielder adds on top is doubled again by the Cloud (see ToolEvents.strength). */
    public static final int CLOUD_DAMAGE = 9;

    public PlayfulCloudItem(Properties props) {
        super(props, CLOUD_DAMAGE, 1.6, "Special Grade",
                "No technique of its own: hits as hard as you are strong.",
                "Right-click: Whirlwind, five spinning hits around you.");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) ToolEvents.whirlwind(sp);
        player.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
