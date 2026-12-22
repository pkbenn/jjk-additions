package com.jacob.jjk.sukuna;

import com.jacob.jjk.JJKMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Finger Altar's registration, and what happens when a vessel dies with Sukuna loose. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class AltarEvents {
    /** Offerings it takes to call him (FingerAltarBlock.offering). */
    public static final int OFFERING = 5;

    public static final DeferredBlock<FingerAltarBlock> ALTAR = com.jacob.jjk.registry.ModBlocks.BLOCKS.register("finger_altar",
            () -> new FingerAltarBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4f, 1200f).sound(SoundType.BONE_BLOCK)
                    .noOcclusion().lightLevel(s -> s.getValue(FingerAltarBlock.BURNING) ? 12 : s.getValue(FingerAltarBlock.FINGERS) > 0 ? 4 : 0)));
    public static final DeferredItem<BlockItem> ALTAR_ITEM = com.jacob.jjk.registry.ModItems.ITEMS.registerSimpleBlockItem("finger_altar", ALTAR,
            new Item.Properties().rarity(Rarity.EPIC));

    /** Touch the class so the altar is added to the registers before they're sealed. */
    public static void init() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) SukunaEntity.onVesselDied(p);
    }

    private AltarEvents() {}
}
