package com.jacob.jjk.item;

import com.jacob.jjk.client.ClientData;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

public class SukunaFingerItem extends Item {
    public static final int MAX_FINGERS = 20;

    public SukunaFingerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int fingers = level.isClientSide ? ClientData.fingers : Sorcery.data(player).fingers;
        if (fingers >= MAX_FINGERS) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.literal("Your body cannot hold any more of Sukuna.").withStyle(ChatFormatting.DARK_RED), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (!level.isClientSide) com.jacob.jjk.fx.Fx.on(player, com.jacob.jjk.fx.FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.FINGER_EAT);
        return InteractionResultHolder.consume(stack);
    }

    /** Thought better of it: the hand comes down. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity e, int left) {
        if (!level.isClientSide) com.jacob.jjk.fx.Fx.on(e, com.jacob.jjk.fx.FxType.CAST_ANIM, -1);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            SorcererData data = Sorcery.data(player);
            if (data.fingers < MAX_FINGERS) {
                Sorcery.eatFinger(player, data);
                stack.consume(1, player);
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 40;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.EAT;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("A Special Grade cursed object.").withStyle(ChatFormatting.DARK_RED));
        tooltip.add(Component.literal("Eat to gain power... if you can contain him.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
