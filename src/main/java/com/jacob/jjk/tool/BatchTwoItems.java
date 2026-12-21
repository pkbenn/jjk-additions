package com.jacob.jjk.tool;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.Restriction;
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
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;

/** The second batch of cursed tools. Their server logic lives in ToolEvents. */
public final class BatchTwoItems {

    /** Split Soul Katana: hold right-click to take a quick-draw stance, release as the ring closes to cut through everything in front of you. */
    public static class SplitSoulKatana extends ChargedToolItem {
        public static final int RING_TICKS = 16, COOLDOWN = 60;

        public SplitSoulKatana(Properties p) {
            super(p, 14, 1.6, "Special Grade", "Cuts the soul: ignores armor, and stops", "curses from regenerating for 10s.",
                    "Hold right-click: Quick Draw. Release as the", "ring closes for a perfect cut (2x damage).");
        }

        @Override
        protected void onStart(Player p) {
            Fx.on(p, FxType.CAST_ANIM, 13);
            if (!p.level().isClientSide) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.QUICKDRAW_READY.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
        }

        @Override
        protected void onRelease(Player p, int held) {
            if (p instanceof ServerPlayer sp) ToolEvents.quickDraw(sp, held);
            p.getCooldowns().addCooldown(this, COOLDOWN);
        }
    }

    /** Chain of a Thousand Miles: right-click throws it. Mobs get yanked to you; blocks pull you to them. */
    public static class Chain extends CursedToolItem {
        public static final double RANGE = 20;

        public Chain(Properties p) {
            super(p, 8, 2.0, "Special Grade", "Right-click: throw. Hooks a mob and drags it", "to you, or hooks a block and reels you in.",
                    "With the Inverted Spear in your off hand,", "the throw carries the spear: seals at range.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer sp) {
                boolean spear = sp.getOffhandItem().is(ModItems.INVERTED_SPEAR.get());
                ToolEvents.chainThrow(sp, spear);
                sp.getCooldowns().addCooldown(this, spear ? 100 : 30);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    /** Dragon-Bone: hold right-click to guard. Blocked force charges the blade; the next hit releases it all. */
    public static class DragonBone extends ChargedToolItem {
        public static final float MAX_CHARGE = 60;

        public DragonBone(Properties p) {
            super(p, 13, 1.2, "Grade 1", "Hold right-click: guard (blocks 70%).", "Blocked force charges the blade, and your",
                    "next hit releases it all as a shockwave.", "Parry: left-click as the gold ring closes.");
        }

        @Override
        public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.BLOCK;
        }

        @Override
        public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
            return ItemAbilities.DEFAULT_SHIELD_ACTIONS.contains(ability);
        }
    }

    /** Yuta's Katana: channels the wielder's cursed energy. Hits cost energy and hit harder; hold right-click to fire a slash. */
    public static class YutaKatana extends ChargedToolItem {
        public static final int MIN_CHARGE = 10, FULL_CHARGE = 40;

        public YutaKatana(Properties p) {
            super(p, 11, 1.6, "Grade 1", "Hits spend 4 cursed energy for +5 damage.", "Hold right-click, release: a flying slash",
                    "of cursed energy (15 blocks). Needs cursed energy.");
        }

        @Override
        protected boolean canStart(Player p) {
            if (Sorcery.data(p).restriction == Restriction.PHYSICAL) {
                if (p.level().isClientSide) p.displayClientMessage(Component.literal("You have no cursed energy to channel.").withStyle(ChatFormatting.GRAY), true);
                return false;
            }
            return true;
        }

        @Override
        protected void onStart(Player p) {
            Fx.on(p, FxType.CAST_ANIM, 17);
            if (!p.level().isClientSide) p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.KATANA_CHARGE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1f);
        }

        @Override
        protected void onRelease(Player p, int held) {
            if (p instanceof ServerPlayer sp) ToolEvents.ceSlash(sp, held);
        }
    }

    /** Nobara's Hammer & Nails: right-click throws nails; hitting a nailed target drives them home. */
    public static class Hammer extends CursedToolItem {
        public Hammer(Properties p) {
            super(p, 9, 1.4, "Grade 2", "Right-click: throw three nails.", "Hit a nailed target with the hammer to drive",
                    "them in. A Straw Doll resonates with every nail.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer sp) ToolEvents.throwNails(sp);
            player.getCooldowns().addCooldown(this, 30);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    /** Straw Doll: right-click to strike it. Every target carrying your nails within 30 blocks takes the blow (Resonance). */
    public static class StrawDoll extends Item {
        public StrawDoll(Properties p) {
            super(p.stacksTo(16));
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer sp) {
                int hit = ToolEvents.resonance(sp);
                if (hit < 0) return InteractionResultHolder.fail(stack);
                if (hit == 0) {
                    sp.displayClientMessage(Component.literal("Nothing carries your nails.").withStyle(ChatFormatting.GRAY), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (!sp.getAbilities().instabuild) stack.shrink(1);
                sp.getCooldowns().addCooldown(this, 60);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.literal("Right-click: Resonance. Every target with").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("your nails in it (30 blocks) takes the blow.").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("Strike in rhythm, one beat per nail:").withStyle(ChatFormatting.DARK_RED));
            tooltip.add(Component.literal("perfect beats hit harder, misses barely land.").withStyle(ChatFormatting.DARK_RED));
        }
    }

    private BatchTwoItems() {}
}
