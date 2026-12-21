package com.jacob.jjk.craft;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * A Cursed Crucible recipe (type jjk:infusion): one item, finished by pouring cursed energy into it.
 * {"type": "jjk:infusion", "ingredient": {...}, "energy": 120, "min_grade": 1, "result": {"id": ..., "count": 1}}
 * min_grade is a grade index (0 = Grade 4 ... 4 = Special Grade): a weaker sorcerer can't hold it steady.
 */
public record InfusionRecipe(Ingredient ingredient, int energy, int minGrade, ItemStack result) implements Recipe<SingleRecipeInput> {
    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public net.minecraft.core.NonNullList<Ingredient> getIngredients() {
        return net.minecraft.core.NonNullList.of(Ingredient.EMPTY, ingredient);
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(Crucible.ITEM.get());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Crucible.SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Crucible.TYPE.get();
    }

    public static final class Serializer implements RecipeSerializer<InfusionRecipe> {
        static final MapCodec<InfusionRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(InfusionRecipe::ingredient),
                com.mojang.serialization.Codec.INT.fieldOf("energy").forGetter(InfusionRecipe::energy),
                com.mojang.serialization.Codec.INT.optionalFieldOf("min_grade", 0).forGetter(InfusionRecipe::minGrade),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(InfusionRecipe::result)
        ).apply(i, InfusionRecipe::new));
        static final StreamCodec<RegistryFriendlyByteBuf, InfusionRecipe> STREAM = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, InfusionRecipe::ingredient,
                ByteBufCodecs.VAR_INT, InfusionRecipe::energy,
                ByteBufCodecs.VAR_INT, InfusionRecipe::minGrade,
                ItemStack.STREAM_CODEC, InfusionRecipe::result,
                InfusionRecipe::new);

        @Override
        public MapCodec<InfusionRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, InfusionRecipe> streamCodec() {
            return STREAM;
        }
    }
}
