package com.jacob.jjk.registry;

import com.jacob.jjk.JJKMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The walls of the Prison Realm. All of it is alive, and none of it can be broken. */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(JJKMod.MODID);

    private static BlockBehaviour.Properties flesh(MapColor color, int light) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(-1.0f, 3600000.0f).noLootTable()
                .sound(SoundType.HONEY_BLOCK).instrument(NoteBlockInstrument.BASEDRUM).pushReaction(PushReaction.BLOCK)
                .isValidSpawn((s, l, p, e) -> false).lightLevel(s -> light);
    }

    public static final DeferredBlock<Block> FLESH = BLOCKS.register("prison_flesh", () -> new Block(flesh(MapColor.COLOR_RED, 0)));
    public static final DeferredBlock<Block> FLESH_DARK = BLOCKS.register("prison_flesh_dark", () -> new Block(flesh(MapColor.CRIMSON_NYLIUM, 0)));
    public static final DeferredBlock<Block> VEIN = BLOCKS.register("prison_vein", () -> new Block(flesh(MapColor.COLOR_RED, 6)));
    public static final DeferredBlock<Block> BONE = BLOCKS.register("prison_bone", () -> new Block(flesh(MapColor.SAND, 0).sound(SoundType.BONE_BLOCK)));
    public static final DeferredBlock<Block> PUSTULE = BLOCKS.register("prison_pustule", () -> new Block(flesh(MapColor.COLOR_ORANGE, 10)));
    /** The wall a Domain Expansion throws up in the world. Unbreakable by hand; it's broken by damaging the domain. */
    public static final DeferredBlock<com.jacob.jjk.domain.DomainBarrierBlock> DOMAIN_BARRIER = BLOCKS.register("domain_barrier",
            () -> new com.jacob.jjk.domain.DomainBarrierBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0f, 3600000.0f)
                    .noLootTable().sound(SoundType.GLASS).pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, e) -> false).lightLevel(s -> 3)));
    /** The talisman holding a cursed site's curses down. It can't be broken while it holds. */
    public static final DeferredBlock<com.jacob.jjk.world.CurseSealBlock> CURSE_SEAL = BLOCKS.register("curse_seal",
            () -> new com.jacob.jjk.world.CurseSealBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(-1.0f, 3600000.0f)
                    .noLootTable().noCollission().sound(SoundType.WOOD).pushReaction(PushReaction.BLOCK).lightLevel(s -> 6).noOcclusion()));
    /** JJK Additions: the Colony Barrier's shell. Its doorway stands open until someone is inside. */
    public static final DeferredBlock<com.jacob.jjk.world.ColonyBarrierBlock> COLONY_BARRIER = BLOCKS.register("colony_barrier",
            () -> new com.jacob.jjk.world.ColonyBarrierBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(-1.0f, 3600000.0f)
                    .noLootTable().sound(SoundType.GLASS).pushReaction(PushReaction.BLOCK).noOcclusion().isValidSpawn((s, l, p, e) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).lightLevel(s -> 6)));
    /** A warded stone that hides the cursed energy around it while its owner is near. */
    public static final DeferredBlock<com.jacob.jjk.world.ConcealmentBarrierBlock> CONCEALMENT_BARRIER = BLOCKS.register("concealment_barrier",
            () -> new com.jacob.jjk.world.ConcealmentBarrierBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(4.0f, 9.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_BRICKS).pushReaction(PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(com.jacob.jjk.world.ConcealmentBarrierBlock.LIT) ? 5 : 0)));
    public static final DeferredBlock<Eye> EYE = BLOCKS.register("prison_eye", () -> new Eye(flesh(MapColor.SNOW, 3)));

    /** An eye set into the wall. The iris is drawn separately so it can follow whoever is inside. */
    public static class Eye extends DirectionalBlock {
        public static final MapCodec<Eye> CODEC = simpleCodec(Eye::new);

        public Eye(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends DirectionalBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(FACING, ctx.getNearestLookingDirection().getOpposite());
        }
    }

    private ModBlocks() {}
}
