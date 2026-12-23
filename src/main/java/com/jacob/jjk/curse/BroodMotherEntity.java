package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Grade 2, in a spider's body: it hangs from the cave ceiling until someone walks under it. Its webs tie your hands: no techniques. */
public class BroodMotherEntity extends CursedMob {
    private static final EntityDataAccessor<Boolean> DATA_HANGING = SynchedEntityData.defineId(BroodMotherEntity.class, EntityDataSerializers.BOOLEAN);
    private boolean falling;

    public BroodMotherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.BROOD_MOTHER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(300, 18, 0.32, 2, 24);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HANGING, false);
    }

    @Override
    protected void registerGoals() {
        waitFor(this::below);
        goalSelector.addGoal(1, new Hang());
        goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4f));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    // ---------------------------------------------------------------- the ceiling

    public boolean hanging() {
        return entityData.get(DATA_HANGING);
    }

    /** Off the ceiling it's just a big spider: it goes for anyone close. */
    public boolean below(Player p) {
        if (!hanging()) return distanceTo(p) < 12;
        return p.getY() < getY() && p.position().subtract(position()).horizontalDistance() <= n("dropBlocks");
    }

    /** Up to the ceiling right above, if there is one worth waiting on. */
    public boolean climb(LevelReader level) {
        BlockPos.MutableBlockPos at = blockPosition().mutable();
        for (int up = 0; up < n("ceilingBlocks"); up++) {
            at.move(0, 1, 0);
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
                if (!level.getFluidState(at).isEmpty()) return false;
                continue;
            }
            double y = at.getY() + level.getBlockState(at).getCollisionShape(level, at).min(net.minecraft.core.Direction.Axis.Y) - getBbHeight() - 0.01;
            if (y - getY() < 2 || !level.noCollision(this, getBoundingBox().move(0, y - getY(), 0))) return false;
            setPos(getX(), y, getZ());
            entityData.set(DATA_HANGING, true);
            setNoGravity(true);
            return true;
        }
        return false;
    }

    private void letGo() {
        entityData.set(DATA_HANGING, false);
        setNoGravity(false);
        falling = true;
    }

    class Hang extends Goal {
        Hang() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return hanging();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        climb(level);
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (hanging()) {
            setDeltaMovement(Vec3.ZERO);
            if (!concealed() || tickCount % 20 == 0 && level().noCollision(this, getBoundingBox().move(0, 0.2, 0))) letGo();   // (or someone mined its ceiling)
        } else if (falling && onGround()) {
            falling = false;
            if (!concealed()) {
                hitRound(position(), 2, 1.5, n("landDamage"), 0.3);
                sl().sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 16, 0.8, 0.1, 0.8, 0.05);
            }
        } else if (concealed() && !isServant() && onGround() && tickCount % 100 == 0) climb(level());   // nobody about: back up
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    // ---------------------------------------------------------------- walls and webs

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new WallClimberNavigation(this, level);
    }

    @Override
    public boolean onClimbable() {
        return horizontalCollision && !falling;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("web", 14, seconds("webCooldown"), 3, 16, ModSounds.WEB_SHOT, this::web));
    }

    /** Thrown at where they stood 0.4 s ago. */
    private void web(LivingEntity t) {
        line(getEyePosition(), aimed(t).add(0, t.getBbHeight() * 0.6, 0), ParticleTypes.ITEM_COBWEB, 0.4);
        if (sidestepped(t) || !hasLineOfSight(t) || !hit(t, n("webDamage"))) return;
        t.addEffect(new MobEffectInstance(ModEffects.WEBBED, seconds("webSeconds")));
    }

    @Override
    protected boolean busy() {
        return hanging() || falling || super.busy();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Hanging", hanging());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_HANGING, tag.getBoolean("Hanging"));
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }
}
