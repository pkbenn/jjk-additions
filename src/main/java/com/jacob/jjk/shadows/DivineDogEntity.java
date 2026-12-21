package com.jacob.jjk.shadows;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Divine Dogs (white, black) and Totality: fast melee hunters that pounce on whatever threatens their summoner. */
public class DivineDogEntity extends ShikigamiEntity {
    private final Shiki kind;
    private int pounceCd;

    public DivineDogEntity(EntityType<? extends PathfinderMob> type, Level level, Shiki kind) {
        super(type, level);
        this.kind = kind;
    }

    public static AttributeSupplier.Builder dog() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    public static AttributeSupplier.Builder totality() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.ARMOR, 6).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    public Shiki kind() {
        return kind;
    }

    @Override
    protected boolean canRun() {
        return true;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("howl", "pounce");
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(1, new PounceGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.45, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (pounceCd > 0) pounceCd--;
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        playSound(ModSounds.DOG_BITE.get(), 1f, kind == Shiki.TOTALITY ? 0.7f : 1f);
        return super.doHurtTarget(target);
    }

    /** Close the gap in one bound when the target is a few blocks off. */
    class PounceGoal extends Goal {
        PounceGoal() {
            setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            if (t == null || !usable(t) || pounceCd > 0 || !onGround()) return false;
            double d = distanceToSqr(t);
            return d > 9 && d < 64 && hasLineOfSight(t);
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            LivingEntity t = getTarget();
            Vec3 to = t.position().subtract(position());
            Vec3 flat = new Vec3(to.x, 0, to.z);
            double len = flat.length();
            setDeltaMovement(flat.normalize().scale(Math.min(1.3, len * 0.22)).add(0, 0.42, 0));
            pounceCd = kind == Shiki.TOTALITY ? 60 : 80;
            playAction("pounce");
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.DOG_GROWL.get();
    }

    @Override
    public float getVoicePitch() {
        return (kind == Shiki.TOTALITY ? 0.7f : 1f) * (0.95f + random.nextFloat() * 0.1f);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModSounds.DOG_BITE.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }
}
