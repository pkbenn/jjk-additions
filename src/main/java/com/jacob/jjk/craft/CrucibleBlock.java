package com.jacob.jjk.craft;

import com.jacob.jjk.sorcery.Sorcery;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The Cursed Crucible's block: a heavy basin. All the logic is in Crucible; this routes clicks to it. */
public class CrucibleBlock extends BaseEntityBlock {
    public static final MapCodec<CrucibleBlock> CODEC = simpleCodec(CrucibleBlock::new);
    public static final BooleanProperty LIT = BooleanProperty.create("lit");
    static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15), Block.box(2, 3, 2, 14, 11, 14));

    public CrucibleBlock(Properties props) {
        super(props);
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrucibleBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    /** With an item: set it in (if it can be infused), or feed it curse remains. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (!be.held.isEmpty()) {
            if (Crucible.fuel(stack) > 0 && Crucible.feed(sp, be, stack)) return ItemInteractionResult.CONSUME;
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;   // anything else in hand: same as an empty hand (pour, or take it out)
        }
        if (Crucible.recipe(level, stack).isEmpty()) {
            if (Crucible.fuel(stack) == 0 && level.getGameTime() - be.takenAt > 30) Sorcery.bar(sp, "That can't be infused", ChatFormatting.GRAY);
            return ItemInteractionResult.CONSUME;
        }
        be.held = stack.split(1);
        be.progress = 0;
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1f, 0.6f);
        Crucible.recipe(level, be.held).ifPresent(r -> Sorcery.bar(sp, "Needs " + r.value().energy() + " cursed energy - hold right-click on it with an empty hand", ChatFormatting.DARK_PURPLE));
        be.changed();
        return ItemInteractionResult.CONSUME;
    }

    /** Empty-handed: pour your energy in (hold it), or take the item out (sneak). */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CrucibleBlockEntity be) || be.held.isEmpty()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ServerPlayer sp = (ServerPlayer) player;
        if (player.isShiftKeyDown() || Crucible.recipe(level, be.held).isEmpty()) {   // a finished item has no recipe left: take it
            if (!player.getInventory().add(be.held)) player.drop(be.held, false);
            be.held = ItemStack.EMPTY;
            be.progress = 0;
            be.takenAt = level.getGameTime();
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1f, 0.6f);
            be.changed();
            return InteractionResult.CONSUME;
        }
        Crucible.pour(sp, be);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CrucibleBlockEntity be && !be.held.isEmpty())
            Block.popResource(level, pos, be.held);
        super.onRemove(state, level, pos, next, moved);
    }
}
