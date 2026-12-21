package com.jacob.jjk.tool.last;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class MomoBroomItem extends Item {
    public MomoBroomItem(Properties p) {
        super(p.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && !BroomEntity.mount(sp, stack)) return InteractionResultHolder.fail(stack);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Momo's broom").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Right-click to get on. Hold forward to fly where you look.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Costs 3 cursed energy a second in the air; out of energy,").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("you can only glide down. Sneak to get off.").withStyle(ChatFormatting.GRAY));
    }
}
