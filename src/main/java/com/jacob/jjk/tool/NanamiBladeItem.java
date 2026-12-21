package com.jacob.jjk.tool;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Nanami's blunt blade: right-click a target to apply the Ratio technique. A quick-time event: strike when the
 * marker crosses the 7:3 point of the target for a critical hit.
 */
public class NanamiBladeItem extends CursedToolItem {
    public static final int COOLDOWN = 120;
    public static final double REACH = 5;
    /** Client-only: opens the Ratio QTE on whatever the player is looking at. Set by the client setup. */
    public static Runnable clientOpenRatio = () -> {};

    public NanamiBladeItem(Properties props) {
        super(props, 12, 1.0, "Grade 1",
                "Right-click a target: Ratio. Strike its 7:3 point",
                "for a critical hit (3x damage).");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) clientOpenRatio.run();
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
