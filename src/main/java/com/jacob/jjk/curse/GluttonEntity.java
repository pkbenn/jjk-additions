package com.jacob.jjk.curse;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Grade 2: a bloated curse that is mostly mouth. Slow, tanky, and slams the ground around it. */
public class GluttonEntity extends CurseEntity {
    public GluttonEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.GLUTTON;
    }

    @Override
    protected java.util.List<String> abilityAnims() {
        return java.util.List.of("slam");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 28);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(2, new SlamGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
    }

    /** Every few seconds, if its target is close, it stomps: damage and knockback to everything nearby. */
    class SlamGoal extends Goal {
        int cooldown = 60;
        int windup;

        SlamGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (--cooldown > 0 || isSealed()) return false;
            LivingEntity t = getTarget();
            return t != null && t.isAlive() && distanceToSqr(t) < 20 && onGround();
        }

        @Override
        public void start() {
            windup = 15;
            telegraph(getTarget(), 15);
            getNavigation().stop();
            playAction("slam");
            setDeltaMovement(getDeltaMovement().add(0, 0.55, 0)); // hop up before crashing down
        }

        @Override
        public boolean canContinueToUse() {
            return windup > 0 && !isSealed();   // unravelled or sealed mid-hop: the slam never lands
        }

        @Override
        public void stop() {
            if (windup > 0) cooldown = 60;
            windup = 0;
        }

        @Override
        public void tick() {
            if (--windup > 0) return;
            if (!(level() instanceof ServerLevel sl)) return;
            sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.GLUTTON_BURST.get(), SoundSource.HOSTILE, 1.5f, 1f);
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getX(), getY() + 0.2, getZ(), 80, 2.2, 0.2, 2.2, 0.15);
            sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 3, 1.5, 0.2, 1.5, 0);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.5, 1.5, 4.5), e -> e != GluttonEntity.this && !(e instanceof CurseEntity))) {
                e.hurt(damageSources().mobAttack(GluttonEntity.this), 8);
                Vec3 push = e.position().subtract(position()).normalize().scale(1.2).add(0, 0.6, 0);
                e.setDeltaMovement(push);
                e.hurtMarked = true;
            }
            cooldown = 100 + random.nextInt(60);
        }
    }
}
