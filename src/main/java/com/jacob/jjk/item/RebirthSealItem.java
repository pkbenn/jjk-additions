package com.jacob.jjk.item;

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

/** The Rebirth Seal (bound) rewrites its user's innate technique; the unbound one has to go through a Cursed Crucible first. */
public class RebirthSealItem extends Item {
    final boolean bound;

    public RebirthSealItem(Properties properties, boolean bound) {
        super(properties);
        this.bound = bound;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!bound) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer sp) com.jacob.jjk.sorcery.Reroll.open(sp);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return bound;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        if (!bound) {
            tip.add(Component.literal("Bind it in a Cursed Crucible (Grade 1, 1500 cursed energy)").withStyle(ChatFormatting.GRAY));
            return;
        }
        tip.add(Component.literal("Use: rewrite your innate technique").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.literal("Choose one of three. Costs a grade, and your").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("domain mastery, shikigami and absorbed curses.").withStyle(ChatFormatting.GRAY));
    }
}
