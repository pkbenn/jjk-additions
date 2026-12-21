package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Grade 3: a floating mass of eyes trailing tentacles. Keeps its distance and stares you down. */
public class HundredEyeEntity extends CurseEntity {
    private int gazeCooldown = 50;
    private int gazeCharge;

    public HundredEyeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
    }

    @Override
    public CurseType curseType() {
        return CurseType.HUNDRED_EYE;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("gaze");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 34 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new KeepDistanceGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity t = getTarget();
        if (!validTarget(t)) {
            gazeCharge = 0;
            return;
        }
        if (gazeCharge > 0) {
            getLookControl().setLookAt(t, 30, 30);
            if (--gazeCharge == 0 && hasLineOfSight(t)) gaze(t);
        } else if (--gazeCooldown <= 0 && distanceToSqr(t) < 256 && hasLineOfSight(t)) {
            gazeCharge = 16;
            telegraph(t, 16);
            gazeCooldown = 70 + random.nextInt(30);
            playAction("gaze");
            playSound(com.jacob.jjk.registry.ModSounds.EYE_CHARGE.get(), 1f, 1f);
        }
        if (distanceToSqr(t) < 6 && tickCount % 25 == 0) doHurtTarget(t);
    }

    /** The stare lands: hurts, and marks the target (glowing) so it can't hide. */
    public void gaze(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 eye = getEyePosition();
        Vec3 to = t.getEyePosition().subtract(eye);
        Fx.at(sl, FxType.GAZE_BEAM, eye, to.normalize(), (float) to.length());
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.EYE_BEAM.get(), SoundSource.HOSTILE, 1.2f, 1f);
        t.hurt(com.jacob.jjk.sorcery.JjkDamage.technique(this, this), 5);
        t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0), this);
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 0), this);
    }

    /** Hover a few blocks away from the target, above head height. */
    class KeepDistanceGoal extends Goal {
        KeepDistanceGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return validTarget(getTarget());
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null || tickCount % 10 != 0) return;
            Vec3 away = position().subtract(t.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
            Vec3 want = t.position().add(away.normalize().scale(6.5)).add(0, 2.5, 0);
            getMoveControl().setWantedPosition(want.x, want.y, want.z, 1.0);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    protected void onSealed() {
        gazeCharge = 0;
    }

    /** Released by its master, it can be ridden: right-click it with an empty hand. */
    @Override
    protected boolean rideable() {
        return isServantClient();
    }

    @Override
    protected double rideSpeed() {
        return 0.6;
    }
}
