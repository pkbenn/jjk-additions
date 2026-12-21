package com.jacob.jjk.tool.last;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Inumaki's throat medicine: drink to get half your cursed energy back and every technique off cooldown. */
public class ThroatMedicineItem extends Item {
    public static final int COOLDOWN = 1200, DRINK_TICKS = 24;
    public static final float RESTORE = 0.5f;

    public ThroatMedicineItem(Properties p) {
        super(p.stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) com.jacob.jjk.fx.Fx.on(player, FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.MEDICINE_DRINK);
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    /** Stopped drinking early: lower the bottle. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity e, int left) {
        if (!level.isClientSide) Fx.on(e, FxType.CAST_ANIM, -1);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity e) {
        return DRINK_TICKS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
        if (e instanceof ServerPlayer sp) drink(sp);
        if (!(e instanceof Player p && p.getAbilities().instabuild)) stack.shrink(1);
        return stack;
    }

    public static void drink(ServerPlayer sp) {
        SorcererData d = Sorcery.data(sp);
        float max = d.maxEnergy();
        d.energy = Math.min(max, d.energy + max * RESTORE);
        java.util.Arrays.fill(d.cooldowns, 0);
        java.util.Arrays.fill(d.innateCd, 0);
        com.jacob.jjk.innate.CursedSpeech.soothe(d);   // what it's really for
        sp.getCooldowns().addCooldown(com.jacob.jjk.registry.ModItems.THROAT_MEDICINE.get(), COOLDOWN);
        Fx.on(sp, FxType.MEDICINE);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.MEDICINE.get(), SoundSource.PLAYERS, 1f, 1f);
        Sorcery.bar(sp, max > 0 ? "Cursed energy restored. Techniques ready." : "Techniques ready.", ChatFormatting.AQUA);
        Sorcery.sync(sp);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Consumable").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Drink: restore 50% of your cursed energy,").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("and every technique comes off cooldown.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Soothes a throat strained by Cursed Speech.").withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.add(Component.literal("Once a minute.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
