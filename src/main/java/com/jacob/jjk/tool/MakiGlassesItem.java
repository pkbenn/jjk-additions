package com.jacob.jjk.tool;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Maki's glasses: worn on the head. Let anyone see curses (and their cursed energy) even with no cursed energy of their own. */
public class MakiGlassesItem extends Item implements Equipable {
    public MakiGlassesItem(Properties props) {
        super(props.stacksTo(1));
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var r = swapWithEquipmentSlot(this, level, player, hand);
        if (r.getResult().consumesAction() && !level.isClientSide) com.jacob.jjk.fx.Fx.on(player, com.jacob.jjk.fx.FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.GLASSES_ON);
        return r;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Grade 4 Cursed Tool").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.literal("Worn: see curses even without cursed energy.").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Curses within 24 blocks show their cursed energy.").withStyle(ChatFormatting.GRAY));
    }
}
