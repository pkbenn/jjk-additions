package com.jacob.jjk.tool.last;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.List;

/**
 * Toji's Inventory Curse: a tamed storage curse that swallows your gear and spits it back up. Right-click to open its
 * 27 slots. What's inside travels with the worm (drop it, and everything in it goes with it).
 */
public class InventoryCurseItem extends Item {
    public static final int SIZE = 27;

    public InventoryCurseItem(Properties p) {
        super(p.stacksTo(1).component(DataComponents.CONTAINER, ItemContainerContents.EMPTY));
    }

    /** Things that can't go inside: another worm, shulker boxes, bundles. Nothing nests. */
    public static boolean canStore(ItemStack s) {
        if (s.getItem() instanceof InventoryCurseItem || s.getItem() instanceof BundleItem) return false;
        return !(s.getItem() instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock);
    }

    /** Tucked away: carried, but not coiled around you where everyone can see it. */
    public static boolean tucked(ItemStack s) {
        var data = s.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean("tucked");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {   // sneak + use: let it coil around you, or tuck it away
            if (player instanceof ServerPlayer sp) {
                boolean t = !tucked(stack);
                net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean("tucked", t));
                sp.displayClientMessage(Component.literal(t ? "You tuck the worm away." : "The worm coils around you.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
                level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.WORM_CLOSE.get(), SoundSource.PLAYERS, 0.8f, t ? 0.8f : 1.1f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(new SimpleMenuProvider((id, inv, pl) -> new WormMenu(id, inv, stack, hand), Component.translatable("item.jjk.inventory_curse")));
            Fx.on(sp, FxType.WORM, 1);
            Fx.on(sp, FxType.CAST_ANIM, AnimIds.WORM_OPEN);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.WORM_OPEN.get(), SoundSource.PLAYERS, 1f, 0.95f + level.random.nextFloat() * 0.1f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Grade 2 Cursed Spirit (tamed)").withStyle(ChatFormatting.DARK_PURPLE));
        tip.add(Component.literal("Right-click: it opens wide. 27 slots of storage.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal(tucked(stack) ? "Tucked away (sneak + right-click to wear it)" : "Coils around you while you carry it (sneak + right-click to tuck it away)").withStyle(ChatFormatting.DARK_GRAY));
        int count = 0;
        for (ItemStack s : stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems()) count++;
        tip.add(Component.literal(count == 0 ? "Empty" : "Holding " + count + " stack" + (count == 1 ? "" : "s")).withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * The worm's insides, opened on the server. The client shows a plain 9x3 chest screen (same slot layout).
     * Dupe-proofing: the worm's own slot can't be clicked, swapped or thrown while it's open; the menu closes the
     * moment that exact stack isn't in your hand; and contents are written back to the stack every tick and on close.
     */
    public static class WormMenu extends AbstractContainerMenu {
        final ItemStack worm;
        final InteractionHand hand;
        final SimpleContainer box;
        final int lockedSlot;   // menu slot index holding the worm itself (-1 if it's in the offhand)
        final int heldHotbar;   // hotbar index of the worm, for number-key swaps (40 = offhand)
        final Player player;
        private boolean dirty;

        public WormMenu(int id, Inventory inv, ItemStack worm, InteractionHand hand) {
            super(MenuType.GENERIC_9x3, id);
            this.worm = worm;
            this.hand = hand;
            this.player = inv.player;
            this.box = new SimpleContainer(SIZE) {
                @Override
                public boolean canPlaceItem(int slot, ItemStack s) {
                    return canStore(s);
                }

                @Override
                public void setChanged() {
                    super.setChanged();
                    dirty = true;
                }
            };
            NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            worm.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
            for (int i = 0; i < SIZE; i++) box.setItem(i, items.get(i));
            dirty = false;
            for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) {
                addSlot(new Slot(box, c + r * 9, 8 + c * 18, 18 + r * 18) {
                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return canStore(s);
                    }
                });
            }
            heldHotbar = hand == InteractionHand.OFF_HAND ? 40 : inv.selected;
            int locked = -1;
            for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            for (int c = 0; c < 9; c++) {
                boolean isWorm = hand == InteractionHand.MAIN_HAND && c == inv.selected;
                if (isWorm) locked = slots.size();
                addSlot(isWorm ? new Slot(inv, c, 8 + c * 18, 142) {
                    @Override
                    public boolean mayPickup(Player p) {
                        return false;
                    }

                    @Override
                    public boolean mayPlace(ItemStack s) {
                        return false;
                    }
                } : new Slot(inv, c, 8 + c * 18, 142));
            }
            lockedSlot = locked;
        }

        @Override
        public void clicked(int slotId, int button, ClickType type, Player player) {
            if (!stillValid(player)) return;   // the worm left your hand: nothing more goes in or out
            if (slotId == lockedSlot && lockedSlot >= 0) return;
            if (type == ClickType.SWAP && button == heldHotbar) return;   // number key / F onto the worm's own slot
            super.clicked(slotId, button, type, player);
            save();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            Slot slot = slots.get(index);
            if (!slot.hasItem() || index == lockedSlot) return ItemStack.EMPTY;
            ItemStack s = slot.getItem(), copy = s.copy();
            if (index < SIZE) {
                if (!moveItemStackTo(s, SIZE, slots.size(), true)) return ItemStack.EMPTY;
            } else {
                if (!canStore(s) || !moveItemStackTo(s, 0, SIZE, false)) return ItemStack.EMPTY;
            }
            if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            return copy;
        }

        @Override
        public boolean stillValid(Player player) {
            return player.isAlive() && player.getItemInHand(hand) == worm;
        }

        @Override
        public void broadcastChanges() {
            super.broadcastChanges();
            save();
        }

        void save() {
            if (!dirty || (player != null && player.getItemInHand(hand) != worm)) return;
            dirty = false;
            NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
            for (int i = 0; i < SIZE; i++) items.set(i, box.getItem(i).copy());
            worm.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        }

        @Override
        public void removed(Player player) {
            dirty = true;
            save();   // only writes if the worm is still the one in hand
            super.removed(player);
            if (player instanceof ServerPlayer sp) {
                Fx.on(sp, FxType.WORM, 0);
                sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), ModSounds.WORM_CLOSE.get(), SoundSource.PLAYERS, 0.9f, 1f);
            }
        }

        public int lockedSlotForTest() {
            return lockedSlot;
        }

        public Container box() {
            return box;
        }
    }
}
