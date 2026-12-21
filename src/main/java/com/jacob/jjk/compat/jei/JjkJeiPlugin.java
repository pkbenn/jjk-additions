package com.jacob.jjk.compat.jei;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.craft.CursedRecipe;
import com.jacob.jjk.craft.CursedWorkbenchBlock;
import com.jacob.jjk.craft.ModCrafting;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;

import java.util.List;
import java.util.Optional;

/** Shows the Cursed Workbench's recipes in JEI, and lets its + button fill the workbench's grid. Loaded only by JEI. */
@JeiPlugin
public class JjkJeiPlugin implements IModPlugin {
    public static final RecipeType<RecipeHolder<CursedRecipe>> CURSED =
            RecipeType.createRecipeHolderType(JJKMod.id("cursed_crafting"));
    public static final RecipeType<RecipeHolder<com.jacob.jjk.craft.InfusionRecipe>> INFUSION =
            RecipeType.createRecipeHolderType(JJKMod.id("infusion"));

    /** The container id of the crafting screen most recently opened by a Cursed Workbench (it uses the crafting
     *  table's menu, so the screen's title at opening time is the only way to tell them apart). */
    static volatile int workbenchMenu = Integer.MIN_VALUE;
    private static boolean listening;

    public JjkJeiPlugin() {
        if (listening) return;
        listening = true;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ScreenEvent.Opening e) -> {
            if (e.getNewScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s
                    && s.getTitle().getString().equals(CursedWorkbenchBlock.TITLE.getString()))
                workbenchMenu = s.getMenu().containerId;
        });
    }

    @Override
    public ResourceLocation getPluginUid() {
        return JJKMod.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration reg) {
        reg.addRecipeCategories(new Category(reg.getJeiHelpers().getGuiHelper()), new InfusionCategory(reg.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration reg) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        reg.addRecipes(CURSED, List.copyOf(level.getRecipeManager().getAllRecipesFor(ModCrafting.TYPE.get())));
        reg.addRecipes(INFUSION, List.copyOf(level.getRecipeManager().getAllRecipesFor(com.jacob.jjk.craft.Crucible.TYPE.get())));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        ItemStack bench = new ItemStack(ModCrafting.WORKBENCH_ITEM.get());
        reg.addRecipeCatalyst(bench, CURSED, RecipeTypes.CRAFTING);   // it crafts everything a crafting table does, too
        reg.addRecipeCatalyst(new ItemStack(com.jacob.jjk.craft.Crucible.ITEM.get()), INFUSION);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration reg) {
        IRecipeTransferHandlerHelper h = reg.getTransferHelper();
        var basic = h.createUnregisteredRecipeTransferHandler(h.createBasicRecipeTransferInfo(CraftingMenu.class, MenuType.CRAFTING, CURSED, 1, 9, 10, 36));
        reg.addRecipeTransferHandler(new OnlyAtWorkbench(basic, h), CURSED);
    }

    /** The workbench uses the crafting table's menu, so JEI can't tell them apart by type: match the open menu's id. */
    record OnlyAtWorkbench(IRecipeTransferHandler<CraftingMenu, RecipeHolder<CursedRecipe>> inner, IRecipeTransferHandlerHelper helper)
            implements IRecipeTransferHandler<CraftingMenu, RecipeHolder<CursedRecipe>> {
        @Override
        public Class<? extends CraftingMenu> getContainerClass() {
            return CraftingMenu.class;
        }

        @Override
        public Optional<MenuType<CraftingMenu>> getMenuType() {
            return Optional.of(MenuType.CRAFTING);
        }

        @Override
        public RecipeType<RecipeHolder<CursedRecipe>> getRecipeType() {
            return CURSED;
        }

        @Override
        public IRecipeTransferError transferRecipe(CraftingMenu menu, RecipeHolder<CursedRecipe> recipe, IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer) {
            if (menu.containerId != workbenchMenu)
                return helper.createUserErrorWithTooltip(Component.translatable("jei.jjk.needs_workbench"));
            return inner.transferRecipe(menu, recipe, slots, player, max, doTransfer);
        }
    }

    /** A 3x3 grid, an arrow, the result: the crafting table's layout, under the workbench's name. */
    static final class Category implements IRecipeCategory<RecipeHolder<CursedRecipe>> {
        private final IDrawable icon;
        private final IDrawableStatic arrow;
        private final ICraftingGridHelper grid;

        Category(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(ModCrafting.WORKBENCH_ITEM.get()));
            arrow = gui.getRecipeArrow();
            grid = gui.createCraftingGridHelper();
        }

        @Override
        public RecipeType<RecipeHolder<CursedRecipe>> getRecipeType() {
            return CURSED;
        }

        @Override
        public Component getTitle() {
            return CursedWorkbenchBlock.TITLE;
        }

        @Override
        public int getWidth() {
            return 116;
        }

        @Override
        public int getHeight() {
            return 54;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, RecipeHolder<CursedRecipe> holder, IFocusGroup focuses) {
            CursedRecipe r = holder.value();
            var level = Minecraft.getInstance().level;
            ItemStack out = level == null ? ItemStack.EMPTY : r.getResultItem(level.registryAccess());
            int w = 0, h = 0;
            if (r.inner() instanceof ShapedRecipe s) {
                w = s.getWidth();
                h = s.getHeight();
            } else b.setShapeless();
            grid.createAndSetIngredients(b, r.getIngredients(), w, h);
            grid.createAndSetOutputs(b, List.of(out));
        }

        @Override
        public void draw(RecipeHolder<CursedRecipe> recipe, IRecipeSlotsView slots, GuiGraphics g, double mx, double my) {
            arrow.draw(g, 61, 19);
        }
    }

    /** The Cursed Crucible: the item, an arrow, what it becomes; how much cursed energy it takes and from what grade. */
    static final class InfusionCategory implements IRecipeCategory<RecipeHolder<com.jacob.jjk.craft.InfusionRecipe>> {
        private final IDrawable icon;
        private final IDrawableStatic arrow;
        private final IDrawableStatic slot;

        InfusionCategory(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(com.jacob.jjk.craft.Crucible.ITEM.get()));
            arrow = gui.getRecipeArrow();
            slot = gui.getSlotDrawable();
        }

        @Override
        public RecipeType<RecipeHolder<com.jacob.jjk.craft.InfusionRecipe>> getRecipeType() {
            return INFUSION;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei.jjk.infusion");
        }

        @Override
        public int getWidth() {
            return 120;
        }

        @Override
        public int getHeight() {
            return 44;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, RecipeHolder<com.jacob.jjk.craft.InfusionRecipe> holder, IFocusGroup focuses) {
            var r = holder.value();
            b.addSlot(mezz.jei.api.recipe.RecipeIngredientRole.INPUT, 19, 5).addIngredients(r.ingredient());
            b.addSlot(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, 83, 5).addItemStack(r.result());
        }

        @Override
        public void draw(RecipeHolder<com.jacob.jjk.craft.InfusionRecipe> recipe, IRecipeSlotsView slots, GuiGraphics g, double mx, double my) {
            slot.draw(g, 18, 4);
            slot.draw(g, 82, 4);
            arrow.draw(g, 46, 5);
            var r = recipe.value();
            var font = Minecraft.getInstance().font;
            String e = r.energy() + " cursed energy";
            String gr = com.jacob.jjk.sorcery.Grades.NAMES[Math.max(0, Math.min(4, r.minGrade()))] + " or higher";
            g.drawString(font, e, (getWidth() - font.width(e)) / 2, 26, 0xFF6A2C9A, false);
            g.drawString(font, gr, (getWidth() - font.width(gr)) / 2, 35, 0xFF555555, false);
        }
    }
}
