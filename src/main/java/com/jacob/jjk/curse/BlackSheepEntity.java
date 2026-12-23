package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/** Grade 4: one of the flock isn't a sheep, and takes it badly when anyone hurts or shears its neighbours. */
@EventBusSubscriber(modid = JJKMod.MODID)
public class BlackSheepEntity extends CursedMob {
    public BlackSheepEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.BLACK_SHEEP;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(32, 5, 0.3, 0, 16);
    }

    @Override
    public boolean disguised() {
        return true;
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {
        waitFor(p -> false);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(4, new TemptGoal(this, 0.8, s -> s.is(ItemTags.SHEEP_FOOD), false) {
            @Override
            public boolean canUse() {
                return concealed() && super.canUse();
            }
        });
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.75));
    }

    /** Sheep never despawn, so this one doesn't either. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        setPersistenceRequired();
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    /** Someone hurt or sheared a sheep here. */
    public static void alert(LivingEntity sheep, Player by) {
        if (sheep.level().isClientSide) return;
        for (BlackSheepEntity b : sheep.level().getEntitiesOfClass(BlackSheepEntity.class, sheep.getBoundingBox().inflate(CurseNumbers.get("black_sheep.reactBlocks"))))
            if (b.concealed() && !b.isServant() && b.validTarget(by)) b.setTarget(by);
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Sheep s && event.getSource().getEntity() instanceof Player p) alert(s, p);
    }

    @SubscribeEvent
    public static void onShear(PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget() instanceof Sheep s && event.getItemStack().canPerformAction(ItemAbilities.SHEARS_HARVEST) && s.readyForShearing()) alert(s, event.getEntity());
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (!concealed() || !p.getItemInHand(hand).canPerformAction(ItemAbilities.SHEARS_HARVEST)) return super.mobInteract(p, hand);
        if (!level().isClientSide) {
            reveal();
            if (validTarget(p)) setTarget(p);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.SHEEP_AMBIENT;
    }

    @Override
    public int getAmbientSoundInterval() {
        return concealed() ? 120 : super.getAmbientSoundInterval();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.SHEEP_STEP, 0.15f, 1);
    }
}
