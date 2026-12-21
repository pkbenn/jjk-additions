package com.jacob.jjk.tool.last;

import com.jacob.jjk.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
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

/**
 * Gojo's blindfold. On someone with the Six Eyes it cuts the flood of information down to what matters: cursed energy
 * regenerates 50% faster and the Six Eyes readout reaches twice as far. On anyone else, it's just a blindfold: you can
 * barely see.
 */
public class GojoBlindfoldItem extends Item implements Equipable {
    public GojoBlindfoldItem(Properties p) {
        super(p.stacksTo(1));
    }

    public static boolean wearing(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.GOJO_BLINDFOLD.get());
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public Holder<SoundEvent> getEquipSound() {
        return com.jacob.jjk.registry.ModSounds.CLOTH;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var r = swapWithEquipmentSlot(this, level, player, hand);
        if (r.getResult().consumesAction() && !level.isClientSide) com.jacob.jjk.fx.Fx.on(player, com.jacob.jjk.fx.FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.BLINDFOLD_TIE);
        return r;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Worn on the head").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("With the Six Eyes: +50% cursed energy regen,").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("and the readout reaches twice as far.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Without them: you're blindfolded.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
