package com.jacob.jjk.registry;

import com.jacob.jjk.JJKMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModLoot {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, JJKMod.MODID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<AddItemModifier>> ADD_ITEM =
            LOOT_MODIFIERS.register("add_item", () -> AddItemModifier.CODEC);

    /** JJK Additions: rarer cursed tools, fewer fingers outside our own chests, graded cursed weapons. */
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<com.jacob.jjk.tool.Quality.ChestModifier>> CURSED_LOOT =
            LOOT_MODIFIERS.register("cursed_loot", () -> com.jacob.jjk.tool.Quality.ChestModifier.CODEC);

    /** Adds an item to any loot table matched by the JSON conditions (used for fingers in structure chests). */
    public static class AddItemModifier extends LootModifier {
        public static final MapCodec<AddItemModifier> CODEC = RecordCodecBuilder.mapCodec(inst -> codecStart(inst)
                .and(BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(m -> m.item))
                .and(Codec.INT.optionalFieldOf("count", 1).forGetter(m -> m.count))
                .apply(inst, AddItemModifier::new));

        private final Item item;
        private final int count;

        public AddItemModifier(LootItemCondition[] conditions, Item item, int count) {
            super(conditions);
            this.item = item;
            this.count = count;
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            loot.add(new ItemStack(item, count));
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }

    private ModLoot() {}
}
