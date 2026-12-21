package com.jacob.jjk.curse;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Grade 2: a woman in a kimono whose neck stretches impossibly far. Bites from several blocks away. */
public class RokurokubiEntity extends CurseEntity {
    public static final double LASH_RANGE = 6.5;
    private int lashCooldown = 20;
    private int lashWindup;

    public RokurokubiEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.ROKUROKUBI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 75 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ARMOR, 3)
                .add(Attributes.FOLLOW_RANGE, 36);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new LashGoal());
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
    }

    /** Neck lash: the head shoots out and bites. Damage lands when the animation reaches full stretch. */
    public void lash(LivingEntity t) {
        playAction("attack");
        lashWindup = 8;
        telegraph(t, 8);
        lashCooldown = 28 + random.nextInt(12);
        playSound(com.jacob.jjk.registry.ModSounds.NECK_LUNGE.get(), 1.2f, 1f);
    }

    public void lashHit(LivingEntity t) {
        if (!validTarget(t) || distanceTo(t) > LASH_RANGE + 0.5 || !hasLineOfSight(t)) return;
        t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        Vec3 pull = position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(0.5);
        t.setDeltaMovement(t.getDeltaMovement().add(pull.x, 0.2, pull.z));
        t.hurtMarked = true;
        if (level() instanceof ServerLevel sl) sl.playSound(null, t.getX(), t.getY(), t.getZ(), com.jacob.jjk.registry.ModSounds.NECK_BITE.get(), SoundSource.HOSTILE, 1.2f, 1f);
    }

    class LashGoal extends Goal {
        LashGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return validTarget(getTarget());
        }

        @Override
        public void stop() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            double d = distanceTo(t);
            if (lashWindup > 0) {
                getNavigation().stop();
                if (isSealed()) {
                    lashWindup = 0;
                    return;
                }
                if (--lashWindup == 0) lashHit(t);
                return;
            }
            if (d > LASH_RANGE - 1.5) getNavigation().moveTo(t, 1.0);
            else getNavigation().stop();
            if (--lashCooldown <= 0 && d <= LASH_RANGE && hasLineOfSight(t) && !isSealed()) lash(t);
        }
    }
}
