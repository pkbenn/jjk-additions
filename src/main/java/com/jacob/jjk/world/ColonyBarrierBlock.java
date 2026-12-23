package com.jacob.jjk.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** JJK Additions: a barrier you can see through. OPEN marks its doorway while it lets people pass: nothing there to see, touch or break. */
public class ColonyBarrierBlock extends TransparentBlock {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");

    public ColonyBarrierBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState s) {
        return s.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return s.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected boolean skipRendering(BlockState s, BlockState by, Direction d) {
        return by.is(this) && !by.getValue(OPEN) || super.skipRendering(s, by, d);
    }
}
