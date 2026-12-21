package com.jacob.jjk.tool;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** A cursed tool you hold right-click with (charge, stance or guard) and release. */
public abstract class ChargedToolItem extends CursedToolItem {
    protected ChargedToolItem(Properties props, double damage, double speed, String grade, String... lines) {
        super(props, damage, speed, grade, lines);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    /** Return false to refuse starting (e.g. no cursed energy). Server and client. */
    protected boolean canStart(Player player) {
        return true;
    }

    /** Server side, when the hold begins. */
    protected void onStart(Player player) {}

    /** Server side, on release, with how many ticks it was held. */
    protected void onRelease(Player player, int heldTicks) {}

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !canStart(player)) return InteractionResultHolder.fail(stack);
        player.startUsingItem(hand);
        if (!level.isClientSide) onStart(player);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!level.isClientSide && entity instanceof Player p) onRelease(p, getUseDuration(stack, entity) - timeLeft);
    }
}
