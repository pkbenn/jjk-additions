package com.jacob.jjk.world;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.registry.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Worldgen registrations: the cursed site structure, its piece, and the seal's block entity. */
public final class ModWorld {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, JJKMod.MODID);
    public static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, JJKMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, JJKMod.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<CursedSite>> CURSED_SITE =
            STRUCTURE_TYPES.register("cursed_site", () -> () -> CursedSite.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> CURSED_SITE_PIECE =
            PIECES.register("cursed_site", () -> CursedSitePiece::new);
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CurseSealBlockEntity>> CURSE_SEAL =
            BLOCK_ENTITIES.register("curse_seal", () -> BlockEntityType.Builder.of(CurseSealBlockEntity::new, ModBlocks.CURSE_SEAL.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConcealmentBarrierBlockEntity>> CONCEALMENT_BARRIER =
            BLOCK_ENTITIES.register("concealment_barrier", () -> BlockEntityType.Builder.of(ConcealmentBarrierBlockEntity::new, ModBlocks.CONCEALMENT_BARRIER.get()).build(null));

    public static void register(IEventBus bus) {
        STRUCTURE_TYPES.register(bus);
        PIECES.register(bus);
        BLOCK_ENTITIES.register(bus);
    }

    private ModWorld() {}
}
