package com.jacob.jjk.tool.last;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** A Veil talisman: right-click to drop a curtain over the area around you. Used up on use. */
public class VeilTalismanItem extends Item {
    public static final int COOLDOWN = 400;

    public VeilTalismanItem(Properties p) {
        super(p.stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            if (sl.dimension() == com.jacob.jjk.prison.PrisonRealm.DIM) return InteractionResultHolder.fail(stack);
            for (VeilEntity v : sl.getEntitiesOfClass(VeilEntity.class, sp.getBoundingBox().inflate(VeilEntity.RADIUS * 2))) {
                if (VeilEntity.inside(sp, v)) {
                    sp.displayClientMessage(Component.literal("A veil is already down here.").withStyle(ChatFormatting.GRAY), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
            VeilEntity v = ModEntities.VEIL.get().create(sl);
            if (v == null) return InteractionResultHolder.fail(stack);
            v.moveTo(sp.getX(), sp.getY(), sp.getZ());
            sl.addFreshEntity(v);
            Fx.at(sl, FxType.VEIL_DROP, sp.position(), Vec3.ZERO, VeilEntity.RADIUS);
            Fx.on(sp, FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.VEIL_RAISE);   // the talisman held high
            sl.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.VEIL_DROP.get(), SoundSource.PLAYERS, 2.5f, 1f);
            sp.displayClientMessage(Component.literal("Emerge from the darkness, darker than black. Purify the impure.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
            sp.getCooldowns().addCooldown(this, COOLDOWN);
            if (!sp.getAbilities().instabuild) stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Grade 3 Cursed Tool (talisman)").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Right-click: drop a Veil, 14 blocks around you, for 60s.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Curses inside can't leave. Ordinary mobs can't get in.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Used up on use.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
