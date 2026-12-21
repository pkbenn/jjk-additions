package com.jacob.jjk.craft;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/**
 * A recipe that only the Cursed Workbench knows. It's written exactly like a vanilla shaped or shapeless recipe
 * (type jjk:cursed_shaped / jjk:cursed_shapeless) and matches the same way; it just isn't a crafting-table recipe.
 */
public record CursedRecipe(CraftingRecipe inner, boolean shaped) implements Recipe<CraftingInput> {
    @Override
    public boolean matches(CraftingInput input, Level level) {
        return inner.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return inner.assemble(input, registries);
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return inner.canCraftInDimensions(w, h);
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return inner.getResultItem(registries);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return inner.getRemainingItems(input);
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return inner.getIngredients();
    }

    @Override
    public boolean isSpecial() {
        return true;   // keeps it out of the vanilla recipe book, which can't show it anyway
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModCrafting.WORKBENCH_ITEM.get());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return shaped ? ModCrafting.SHAPED.get() : ModCrafting.SHAPELESS.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModCrafting.TYPE.get();
    }

    /** Reads and writes the inner vanilla recipe with vanilla's own codecs. */
    public static final class Serializer implements RecipeSerializer<CursedRecipe> {
        private final MapCodec<CursedRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, CursedRecipe> stream;

        public Serializer(boolean shaped) {
            if (shaped) {
                RecipeSerializer<ShapedRecipe> v = RecipeSerializer.SHAPED_RECIPE;
                codec = v.codec().xmap(r -> new CursedRecipe(r, true), r -> (ShapedRecipe) r.inner());
                stream = v.streamCodec().map(r -> new CursedRecipe(r, true), r -> (ShapedRecipe) r.inner());
            } else {
                RecipeSerializer<ShapelessRecipe> v = RecipeSerializer.SHAPELESS_RECIPE;
                codec = v.codec().xmap(r -> new CursedRecipe(r, false), r -> (ShapelessRecipe) r.inner());
                stream = v.streamCodec().map(r -> new CursedRecipe(r, false), r -> (ShapelessRecipe) r.inner());
            }
        }

        @Override
        public MapCodec<CursedRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CursedRecipe> streamCodec() {
            return stream;
        }
    }
}
