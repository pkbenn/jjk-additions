package com.jacob.jjk.craft;

import net.minecraft.core.NonNullList;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * The crafting table's menu with the cursed recipes added. On the client this is just a vanilla crafting screen
 * (the menu type is the crafting table's, so no screen of our own is needed): the server works out the result.
 * Cursed recipes are checked first, then ordinary crafting.
 */
public class CursedWorkbenchMenu extends CraftingMenu {
    private final ContainerLevelAccess access;
    private final Player player;
    private final CraftingContainer grid;
    private final ResultContainer result;
    private boolean placing;

    public CursedWorkbenchMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(id, inv, access);
        this.access = access;
        this.player = inv.player;
        this.grid = (CraftingContainer) getSlot(1).container;
        this.result = (ResultContainer) getSlot(0).container;
        // swap the result slot for one that knows what a cursed recipe leaves behind
        CursedResultSlot slot = new CursedResultSlot(player, grid, result, 124, 35);
        slot.index = 0;
        slots.set(0, slot);
    }

    /** What the grid makes right now, if anything: a cursed recipe first, then an ordinary one. */
    public static Optional<RecipeHolder<?>> find(Level level, CraftingInput in) {
        var rm = level.getRecipeManager();
        Optional<RecipeHolder<CursedRecipe>> cursed = rm.getRecipeFor(ModCrafting.TYPE.get(), in, level);
        if (cursed.isPresent()) return Optional.of(cursed.get());
        Optional<RecipeHolder<CraftingRecipe>> plain = rm.getRecipeFor(RecipeType.CRAFTING, in, level);
        return plain.map(h -> h);
    }

    private void refresh() {
        access.execute((level, pos) -> {
            if (level.isClientSide || !(player instanceof ServerPlayer sp)) return;
            CraftingInput in = grid.asCraftInput();
            ItemStack out = ItemStack.EMPTY;
            Optional<RecipeHolder<?>> found = find(level, in);
            if (found.isPresent() && result.setRecipeUsed(level, sp, found.get())) {
                ItemStack made = found.get().value() instanceof CursedRecipe c ? c.assemble(in, level.registryAccess())
                        : ((CraftingRecipe) found.get().value()).assemble(in, level.registryAccess());
                if (made.isItemEnabled(level.enabledFeatures())) out = made;
            }
            result.setItem(0, out);
            setRemoteSlot(0, out);
            sp.connection.send(new ClientboundContainerSetSlotPacket(containerId, incrementStateId(), 0, out));
        });
    }

    @Override
    public void slotsChanged(Container container) {
        if (!placing) refresh();
    }

    @Override
    public void beginPlacingRecipe() {
        placing = true;
    }

    @Override
    public void finishPlacingRecipe(RecipeHolder<CraftingRecipe> recipe) {
        placing = false;
        refresh();
    }

    @Override
    public boolean stillValid(Player p) {
        return stillValid(access, p, ModCrafting.WORKBENCH.get());
    }

    /** The vanilla result slot asks only crafting-table recipes what's left in the grid, and for anything else
     *  it would hand the ingredients back. This one asks the recipe that was actually made. */
    static final class CursedResultSlot extends ResultSlot {
        private final CraftingContainer grid;
        private final Player owner;

        CursedResultSlot(Player player, CraftingContainer grid, Container result, int x, int y) {
            super(player, grid, result, 0, x, y);
            this.grid = grid;
            this.owner = player;
        }

        @Override
        public void onTake(Player p, ItemStack taken) {
            checkTakeAchievements(taken);
            CraftingInput.Positioned pos = grid.asPositionedCraftInput();
            CraftingInput in = pos.input();
            int left = pos.left(), top = pos.top();
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(p);
            NonNullList<ItemStack> rest = find(p.level(), in).map(h -> h.value() instanceof CursedRecipe c ? c.getRemainingItems(in)
                    : ((CraftingRecipe) h.value()).getRemainingItems(in)).orElseGet(() -> NonNullList.withSize(in.size(), ItemStack.EMPTY));
            net.neoforged.neoforge.common.CommonHooks.setCraftingPlayer(null);
            for (int y = 0; y < in.height(); y++) {
                for (int x = 0; x < in.width(); x++) {
                    int slot = x + left + (y + top) * grid.getWidth();
                    ItemStack here = grid.getItem(slot);
                    ItemStack back = rest.get(x + y * in.width());
                    if (!here.isEmpty()) {
                        grid.removeItem(slot, 1);
                        here = grid.getItem(slot);
                    }
                    if (back.isEmpty()) continue;
                    if (here.isEmpty()) grid.setItem(slot, back);
                    else if (ItemStack.isSameItemSameComponents(here, back)) {
                        back.grow(here.getCount());
                        grid.setItem(slot, back);
                    } else if (!owner.getInventory().add(back)) owner.drop(back, false);
                }
            }
        }
    }
}
