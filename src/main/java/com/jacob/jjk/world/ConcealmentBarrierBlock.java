package com.jacob.jjk.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A Concealment Barrier: a warded stone that, while its owner is near, hides every source of cursed energy around it
 * from anyone sensing from further off. See {@link Concealment}. Its seal glows while it's active.
 */
public class ConcealmentBarrierBlock extends BaseEntityBlock {
    public static final MapCodec<ConcealmentBarrierBlock> CODEC = simpleCodec(ConcealmentBarrierBlock::new);
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    public ConcealmentBarrierBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConcealmentBarrierBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p && level.getBlockEntity(pos) instanceof ConcealmentBarrierBlockEntity be) {
            be.setOwner(p);
            if (level instanceof ServerLevel sl) Concealment.refresh(sl.getServer());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        boolean gone = !newState.is(this);
        super.onRemove(state, level, pos, newState, moved);
        if (gone && level instanceof ServerLevel sl) {   // broken: the effect ends at once
            Concealment.unloaded(level, pos);
            Concealment.refresh(sl.getServer());
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof ConcealmentBarrierBlockEntity be) {
            boolean on = Concealment.isActive(level.dimension(), pos);
            player.displayClientMessage(Component.literal("Concealment Barrier (" + (be.ownerName().isEmpty() ? "no owner" : be.ownerName()) + "): ")
                    .withStyle(ChatFormatting.DARK_AQUA)
                    .append(Component.literal(on ? "active" : "dormant").withStyle(on ? ChatFormatting.AQUA : ChatFormatting.GRAY)), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext ctx, java.util.List<Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(Component.literal("While you're within 24 blocks, hides all cursed").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("energy within 24 blocks from sensing outside it.").withStyle(ChatFormatting.GRAY));
        tip.add(Component.literal("Costs 20% of your max cursed energy while active.").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.literal("Always hides Sukuna's Fingers stored nearby.").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Light or dim the seal (only if the block is still there). */
    static void setLit(ServerLevel level, BlockPos pos, boolean on) {
        if (level == null || !level.isLoaded(pos)) return;
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof ConcealmentBarrierBlock && s.getValue(LIT) != on) level.setBlock(pos, s.setValue(LIT, on), 3);
    }
}
