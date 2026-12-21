package com.jacob.jjk.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * One block of a Domain Expansion's barrier. It checks on itself every two seconds and vanishes if the domain it
 * belongs to is gone, so a crash or restart mid-domain never leaves a dome standing in the world.
 */
public class DomainBarrierBlock extends Block {
    public static final IntegerProperty TYPE = IntegerProperty.create("type", 0, DomainType.values().length - 1);
    static final int CHECK = 40;

    public DomainBarrierBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(TYPE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(TYPE);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos, this, CHECK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Domains.barrierAt(level, pos) == null) level.removeBlock(pos, false);
        else level.scheduleTick(pos, this, CHECK);
    }
}
