package com.jacob.jjk.shadows;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.EnumSet;

/**
 * One of Rabbit Escape's swarm. Each is weak, but together they mill around their summoner and draw the attention
 * of anything hunting them; a crowd of them tangles an enemy player's feet. Losing rabbits costs nothing for good.
 */
public class RabbitEscapeEntity extends ShikigamiEntity {
    public static final int SWARM = 6;

    public RabbitEscapeEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attrs() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.MOVEMENT_SPEED, 0.42)
                .add(Attributes.ATTACK_DAMAGE, 1).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    public Shiki kind() {
        return Shiki.RABBITS;
    }

    @Override
    protected boolean canRun() {
        return true;
    }

    @Override
    protected int riseTicks() {
        return 14;
    }

    @Override
    protected double followDistance() {
        return 3;
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(7, new MillGoal());
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || wild || owner == null || tickCount % 10 != 0) return;
        // draw the attention of whatever is hunting the summoner
        for (Mob m : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(10), m -> m instanceof Enemy && m.isAlive() && m.getTarget() == owner)) {
            if (random.nextFloat() < 0.35f) m.setTarget(this);
        }
        // a crowd of rabbits at an enemy player's feet slows them down
        if (getTarget() instanceof Player p && p.distanceToSqr(this) < 6
                && level().getEntitiesOfClass(RabbitEscapeEntity.class, p.getBoundingBox().inflate(2.5), r -> r.owner == owner && !r.wild).size() >= 3) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, true));
        }
        if (random.nextInt(8) == 0) playSound(ModSounds.RABBIT_SQUEAK.get(), 0.6f, 0.9f + random.nextFloat() * 0.3f);
    }

    /** With nothing to fight, scamper about near the summoner. */
    class MillGoal extends Goal {
        MillGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !wild && owner != null && getTarget() == null && random.nextInt(15) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return !getNavigation().isDone();
        }

        @Override
        public void start() {
            double a = random.nextDouble() * Math.PI * 2, r = 1.5 + random.nextDouble() * 2.5;
            getNavigation().moveTo(owner.getX() + Math.cos(a) * r, owner.getY(), owner.getZ() + Math.sin(a) * r, 1.3);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.RABBIT_SQUEAK.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModSounds.RABBIT_SQUEAK.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.RABBIT_SQUEAK.get();
    }
}
