package com.jacob.jjk.sukuna;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.world.Respawns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Sukuna's altar (still registered as finger_altar, so placed ones survive). JJK Additions: it takes no fingers. Use his
 * Summoning Talisman on it and the ritual starts; a few seconds later he takes form on top of it.
 */
public class FingerAltarBlock extends Block {
    public static final BooleanProperty BURNING = BooleanProperty.create("burning");
    static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);
    public static final int RITUAL_TICKS = 100;

    public FingerAltarBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(BURNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BURNING);
    }

    @Override
    protected VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (Respawns.calls(stack) != CurseType.SUKUNA) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(BURNING)) return ItemInteractionResult.CONSUME;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        String why = level.getDifficulty() == Difficulty.PEACEFUL ? "Nothing answers on Peaceful."
                : level.getEntitiesOfClass(CurseEntity.class, new AABB(pos).inflate(64), c -> c.isAlive() && c.curseType() == CurseType.SUKUNA).isEmpty() ? null : "Ryomen Sukuna is still here.";
        if (why != null) {
            tell(player, why);
            return ItemInteractionResult.CONSUME;
        }
        stack.consume(1, player);
        level.playSound(null, pos, ModSounds.ALTAR_OFFER.get(), SoundSource.BLOCKS, 1.4f, 1.2f);
        begin((ServerLevel) level, pos, player);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(BURNING)) return InteractionResult.PASS;
        if (!level.isClientSide) tell(player, "The altar waits for Sukuna's Summoning Talisman");
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void tell(Player player, String what) {
        if (player instanceof ServerPlayer sp) Sorcery.bar(sp, what, ChatFormatting.DARK_RED);
    }

    /** The altar burns through the talisman, and he comes. */
    static void begin(ServerLevel level, BlockPos pos, Player by) {
        level.setBlock(pos, level.getBlockState(pos).setValue(BURNING, true), 3);
        com.jacob.jjk.quest.Milestones.grant(by, com.jacob.jjk.quest.Milestones.ALTAR_RITUAL);
        Vec3 top = Vec3.atBottomCenterOf(pos.above());
        Fx.at(level, FxType.ALTAR_RITUAL, top, Vec3.ZERO, RITUAL_TICKS, 96);
        level.playSound(null, pos, ModSounds.ALTAR_RITUAL.get(), SoundSource.HOSTILE, 4f, 1f);
        for (ServerPlayer o : level.getPlayers(o -> o.distanceToSqr(top) < 64 * 64))
            Sorcery.bar(o, "The altar burns through its offering. Something is coming.", ChatFormatting.DARK_RED);
        CurseTasks.later(level, RITUAL_TICKS, () -> {
            if (!(level.getBlockState(pos).getBlock() instanceof FingerAltarBlock)) return;   // broken mid-ritual: nothing comes
            level.setBlock(pos, level.getBlockState(pos).setValue(BURNING, false), 3);
            SukunaEntity.fromRitual(level, top.add(0, 0, 3));
        });
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        if (!state.getValue(BURNING)) return;
        for (int i = 0; i < 6; i++)
            level.addParticle(new DustParticleOptions(new Vector3f(0.75f, 0.05f, 0.1f), 1.2f), pos.getX() + 0.2 + r.nextDouble() * 0.6,
                    pos.getY() + 0.8, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.05, 0);
    }
}
