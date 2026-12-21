package com.jacob.jjk.prison;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Prison Realm: a small cube of something that was once alive. Right-click someone within 4 blocks to open its
 * gate on them. Holding a prisoner: right-click to reinforce the seal when they fight it, sneak + right-click to open.
 */
public class PrisonCubeItem extends Item {
    public PrisonCubeItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            PrisonRealm.cubeId(stack);
            if (!PrisonRealm.occupied(stack)) PrisonRealm.tryOpenGate(sp, stack);
            else if (sp.isShiftKeyDown()) PrisonRealm.open(sp, stack);
            else PrisonRealm.tryReinforce(sp, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level instanceof ServerLevel sl) PrisonRealm.cubeTick(sl, stack, entity, entity.position());
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (entity.level() instanceof ServerLevel sl) PrisonRealm.cubeTick(sl, stack, null, entity.position());
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        CompoundTag d = PrisonRealm.data(stack);
        if (d.contains("kind")) {
            tip.add(Component.literal("Holding: " + d.getString("name")).withStyle(ChatFormatting.DARK_RED));
            tip.add(Component.literal(d.getBoolean("special") ? "Special Grade - sealed until released or it breaks free" : "Released 5 minutes after sealing")
                    .withStyle(ChatFormatting.GRAY));
            int prog = d.getInt("progress");
            if (prog > 0) tip.add(Component.literal("Cracked " + prog + "/3 - right-click to reinforce").withStyle(ChatFormatting.RED));
            tip.add(Component.literal("Sneak + right-click: open").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tip.add(Component.literal("Special Grade cursed object").withStyle(ChatFormatting.DARK_PURPLE));
            tip.add(Component.literal("Right-click someone within 4 blocks to open the gate.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("It only seals while they're distracted:").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("stunned, in a QTE, or their technique sealed.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("3s of that within 8s, and they're sealed.").withStyle(ChatFormatting.GRAY));
        }
    }
}
