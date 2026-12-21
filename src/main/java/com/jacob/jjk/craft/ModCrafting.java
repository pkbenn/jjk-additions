package com.jacob.jjk.craft;

import com.jacob.jjk.JJKMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Cursed Workbench and its recipes. */
public final class ModCrafting {
    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, JJKMod.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, JJKMod.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<CursedRecipe>> TYPE =
            TYPES.register("cursed_crafting", () -> RecipeType.simple(JJKMod.id("cursed_crafting")));
    public static final DeferredHolder<RecipeSerializer<?>, CursedRecipe.Serializer> SHAPED =
            SERIALIZERS.register("cursed_shaped", () -> new CursedRecipe.Serializer(true));
    public static final DeferredHolder<RecipeSerializer<?>, CursedRecipe.Serializer> SHAPELESS =
            SERIALIZERS.register("cursed_shapeless", () -> new CursedRecipe.Serializer(false));

    public static final DeferredBlock<CursedWorkbenchBlock> WORKBENCH = com.jacob.jjk.registry.ModBlocks.BLOCKS.register("cursed_workbench",
            () -> new CursedWorkbenchBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.5f).sound(SoundType.WOOD)));
    public static final DeferredItem<BlockItem> WORKBENCH_ITEM = com.jacob.jjk.registry.ModItems.ITEMS.registerSimpleBlockItem("cursed_workbench", WORKBENCH, new Item.Properties());

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }

    /** Touch the class so the block and item are added to their registers before those are sealed. */
    public static void init() {}

    private ModCrafting() {}
}
