package com.jacob.jjk.sukuna;

import com.jacob.jjk.armor.CursedArmor;
import com.jacob.jjk.config.ServerConfig;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * Sukuna's altar (still registered as finger_altar, so placed ones survive). JJK Additions: it takes no fingers. Lay
 * down each offering() in order; the last starts the ritual, and a few seconds later he takes form on top of it.
 * Sneak with an empty hand to take back what you've offered (before the last).
 */
public class FingerAltarBlock extends Block {
    public static final IntegerProperty FINGERS = IntegerProperty.create("fingers", 0, AltarEvents.OFFERING);
    public static final BooleanProperty BURNING = BooleanProperty.create("burning");
    static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);
    public static final int RITUAL_TICKS = 100;

    public FingerAltarBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FINGERS, 0).setValue(BURNING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FINGERS, BURNING);
    }

    @Override
    protected VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(BURNING)) return ItemInteractionResult.CONSUME;
        ItemStack need = offering(Math.min(state.getValue(FINGERS), AltarEvents.OFFERING - 1));
        if (!stack.is(need.getItem())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (stack.getCount() < need.getCount() || CurseType.SUKUNA.id.equals(stack.get(Respawns.REMNANT_OF.get()))) {
            ask(player, state.getValue(FINGERS));
            return ItemInteractionResult.CONSUME;
        }
        int n = state.getValue(FINGERS) + 1;
        if (!player.getAbilities().instabuild) stack.shrink(need.getCount());
        level.setBlock(pos, state.setValue(FINGERS, n), 3);
        level.playSound(null, pos, ModSounds.ALTAR_OFFER.get(), SoundSource.BLOCKS, 1.4f, 0.8f + n * 0.08f);
        if (n >= AltarEvents.OFFERING) begin((ServerLevel) level, pos, player);
        else ask(player, n);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(BURNING)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int n = state.getValue(FINGERS);
        if (!player.isShiftKeyDown() || n == 0) {
            ask(player, n);
            return InteractionResult.CONSUME;
        }
        for (int i = 0; i < n; i++) player.getInventory().placeItemBackInInventory(offering(i));
        level.setBlock(pos, state.setValue(FINGERS, 0), 3);
        return InteractionResult.CONSUME;
    }

    /** What the altar wants next: common curse materials, then a Cursed Remnant of any Special Grade but Sukuna himself
     *  (last, so it's never handed back blank, and so his own drops can't call him again). */
    public static ItemStack offering(int step) {
        return switch (step) {
            case 0 -> new ItemStack(CursedArmor.CHITIN_SHARD.get(), ServerConfig.get(ServerConfig.ALTAR_CHITIN, 16));
            case 1 -> new ItemStack(CursedArmor.SINEW.get(), ServerConfig.get(ServerConfig.ALTAR_SINEW, 12));
            case 2 -> new ItemStack(CursedArmor.BONE.get(), ServerConfig.get(ServerConfig.ALTAR_BONE, 8));
            case 3 -> new ItemStack(CursedArmor.CORE.get(), ServerConfig.get(ServerConfig.ALTAR_CORES, 2));
            default -> new ItemStack(Respawns.REMNANT.get());
        };
    }

    static void ask(Player player, int step) {
        if (!(player instanceof ServerPlayer sp) || step >= AltarEvents.OFFERING) return;
        ItemStack need = offering(step);
        Sorcery.bar(sp, "The altar wants " + need.getCount() + "x " + need.getHoverName().getString()
                + (step == AltarEvents.OFFERING - 1 ? " from any Special Grade but Sukuna" : "") + " (" + (step + 1) + " of " + AltarEvents.OFFERING + ")", ChatFormatting.DARK_RED);
    }

    /** The last offering: the altar burns through the offering, and he comes. */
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
            level.setBlock(pos, level.getBlockState(pos).setValue(FINGERS, 0).setValue(BURNING, false), 3);
            SukunaEntity.fromRitual(level, top.add(0, 0, 3));
        });
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
        int n = state.getValue(FINGERS);
        if (n == 0) return;
        for (int i = 0; i < (state.getValue(BURNING) ? 6 : n); i++)
            level.addParticle(new DustParticleOptions(new Vector3f(0.75f, 0.05f, 0.1f), 1.2f), pos.getX() + 0.2 + r.nextDouble() * 0.6,
                    pos.getY() + 0.8, pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0.05, 0);
    }
}
