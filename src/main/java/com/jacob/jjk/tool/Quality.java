package com.jacob.jjk.tool;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.Grades;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/**
 * JJK Additions loot: cursed tools are rarer (server config "loot"), and a cursed weapon rolls a grade and a quality
 * within that grade's damage range when it first enters the world. Both live on the item as the jjk:quality component;
 * the rolled damage is written into the item's own attribute modifiers, so it shows in the vanilla tooltip.
 * Fingers outside this mod's own structure chests are cut to fingerOtherChestRate in ModLoot.AddItemModifier (by loot table id).
 */
public final class Quality {
    public record Roll(int grade, float roll) {
        public static final Codec<Roll> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("grade").forGetter(Roll::grade),
                Codec.FLOAT.fieldOf("roll").forGetter(Roll::roll)).apply(i, Roll::new));
        public static final StreamCodec<ByteBuf, Roll> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Roll::grade, ByteBufCodecs.FLOAT, Roll::roll, Roll::new);
    }

    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, JJKMod.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Roll>> QUALITY =
            COMPONENTS.registerComponentType("quality", b -> b.persistent(Roll.CODEC).networkSynchronized(Roll.STREAM_CODEC));
    public static final TagKey<Item> CURSED_OBJECTS = ItemTags.create(JJKMod.id("cursed_objects"));

    /** A cursed tool (the cursed_objects tag) other than a finger: these are made rarer. */
    public static boolean cursedItem(ItemStack s) {
        return s.is(CURSED_OBJECTS) && !s.is(ModItems.SUKUNA_FINGER.get());
    }

    /** Cursed tools with a listed attack damage get a grade; tools whose power is an ability don't. */
    public static boolean gradeable(ItemStack s) {
        if (!cursedItem(s)) return false;
        for (ItemAttributeModifiers.Entry e : s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY).modifiers())
            if (e.attribute().is(Attributes.ATTACK_DAMAGE) && e.modifier().id().equals(Item.BASE_ATTACK_DAMAGE_ID)) return true;
        return false;
    }

    public static int pick(double[] weights, int minGrade, RandomSource r) {
        double total = 0;
        for (int g = minGrade; g < 5; g++) total += weights[g];
        if (total <= 0) return minGrade;
        double x = r.nextDouble() * total;
        for (int g = minGrade; g < 5; g++) {
            x -= weights[g];
            if (x < 0) return g;
        }
        return 4;
    }

    /** Rolls a grade and quality onto a cursed weapon that doesn't have one yet. Does nothing to anything else. */
    public static void grade(ItemStack s, double[] weights, int minGrade, RandomSource r) {
        if (s.has(QUALITY.get()) || !gradeable(s)) return;
        int g = pick(weights, minGrade, r);
        float roll = r.nextFloat();
        double lo = ServerConfig.grades(ServerConfig.Q_MIN)[g], hi = ServerConfig.grades(ServerConfig.Q_MAX)[g];
        double mult = lo + (hi - lo) * roll;
        List<ItemAttributeModifiers.Entry> out = new ArrayList<>();
        ItemAttributeModifiers mods = s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (ItemAttributeModifiers.Entry e : mods.modifiers()) {
            AttributeModifier m = e.modifier();
            if (e.attribute().is(Attributes.ATTACK_DAMAGE) && m.id().equals(Item.BASE_ATTACK_DAMAGE_ID))
                m = new AttributeModifier(m.id(), (m.amount() + 1) * mult - 1, m.operation());   // the listed damage counts the fist's 1
            out.add(new ItemAttributeModifiers.Entry(e.attribute(), m, e.slot()));
        }
        s.set(DataComponents.ATTRIBUTE_MODIFIERS, new ItemAttributeModifiers(out, mods.showInTooltip()));
        s.set(QUALITY.get(), new Roll(g, roll));
    }

    /** Crafted (or /give) cursed weapons have no grade: they roll one from craftedGradeWeights the moment they sit in an inventory. */
    public static void gradeInventory(net.minecraft.world.entity.player.Player p) {
        double[] w = null;
        for (ItemStack s : p.getInventory().items) {
            if (s.isEmpty() || s.has(QUALITY.get()) || !gradeable(s)) continue;
            if (w == null) w = ServerConfig.grades(ServerConfig.Q_CRAFT);
            grade(s, w, 0, p.getRandom());
        }
    }

    @EventBusSubscriber(modid = JJKMod.MODID)
    public static final class Crafted {
        @SubscribeEvent
        public static void onTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p && p.tickCount % 20 == 0) gradeInventory(p);
        }
    }

    public static boolean keepCursed(RandomSource r) {
        return r.nextDouble() < ServerConfig.get(ServerConfig.CURSED_ITEM_RATE, 0.75);
    }

    /** Runs after every other loot modifier (last in global_loot_modifiers.json); chests only. */
    public static class ChestModifier extends LootModifier {
        public static final MapCodec<ChestModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, ChestModifier::new));

        public ChestModifier(LootItemCondition[] conditions) {
            super(conditions);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
            // Only this mod's own structure chests: cursed tools in other chests come from jjk:add_item, which cuts and grades them itself.
            ResourceLocation id = ctx.getQueriedLootTableId();
            if (id == null || !id.getNamespace().equals(JJKMod.MODID) || !id.getPath().startsWith("chests/")) return loot;
            RandomSource r = ctx.getRandom();
            loot.removeIf(s -> cursedItem(s) && !keepCursed(r));
            for (ItemStack s : loot) grade(s, ServerConfig.grades(ServerConfig.Q_JJK), 0, r);
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }

    @EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
    public static final class Tooltip {
        private static final ChatFormatting[] COLORS = {ChatFormatting.GRAY, ChatFormatting.GREEN, ChatFormatting.AQUA, ChatFormatting.LIGHT_PURPLE, ChatFormatting.GOLD};

        @SubscribeEvent
        public static void onTooltip(ItemTooltipEvent event) {
            Roll q = event.getItemStack().get(QUALITY.get());
            if (q == null || q.grade() < 0 || q.grade() > 4) return;
            event.getToolTip().add(1, Component.literal("Quality: " + Grades.NAMES[q.grade()] + " (" + Math.round(q.roll() * 100) + "%)").withStyle(COLORS[q.grade()]));
        }
    }

    private Quality() {}
}
