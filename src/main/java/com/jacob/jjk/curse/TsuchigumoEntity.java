package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 1: an earth spider with a pale demon mask. Climbs walls and pins prey with webs. */
public class TsuchigumoEntity extends CurseEntity {
    private static final EntityDataAccessor<Boolean> CLIMBING = SynchedEntityData.defineId(TsuchigumoEntity.class, EntityDataSerializers.BOOLEAN);
    private int webCooldown = 60;
    private int webWindup;

    public TsuchigumoEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.TSUCHIGUMO;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("web");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 140 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CLIMBING, false);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return entityData.get(CLIMBING);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) entityData.set(CLIMBING, horizontalCollision);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity t = getTarget();
        if (webWindup > 0) {
            if (--webWindup == 0 && validTarget(t)) shootWeb(t);
            return;
        }
        if (--webCooldown <= 0 && validTarget(t) && hasLineOfSight(t)) {
            double d = distanceToSqr(t);
            if (d > 9 && d < 256) {
                webWindup = 10;
                telegraph(t, 10);
                webCooldown = 80 + random.nextInt(40);
                playAction("web");
            }
        }
    }

    /** Web shot: slows hard and spins a cobweb at the target's feet for a few seconds. */
    public void shootWeb(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 from = position().add(0, getBbHeight() * 0.7, 0);
        Vec3 to = t.position().add(0, t.getBbHeight() * 0.4, 0).subtract(from);
        Fx.at(sl, FxType.WEB_SHOT, from, to.normalize(), (float) to.length());
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.WEB_SHOT.get(), SoundSource.HOSTILE, 1.2f, 1f);
        t.hurt(damageSources().mobAttack(this), 3);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), this);
        BlockPos feet = t.blockPosition();
        if (sl.getBlockState(feet).isAir()) {
            sl.setBlockAndUpdate(feet, Blocks.COBWEB.defaultBlockState());
            CurseTasks.later(sl, 80, () -> {
                if (sl.getBlockState(feet).is(Blocks.COBWEB)) sl.removeBlock(feet, false);
            });
        }
    }

    @Override
    protected void onSealed() {
        webWindup = 0;
    }
}
