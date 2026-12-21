package com.jacob.jjk.curse;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 4: a pale grub with a ring of teeth. Burrows into the ground and bursts up under its prey. */
public class GnawingGrubEntity extends CurseEntity {
    private int burrowTicks;
    private int burrowCooldown = 60;

    public GnawingGrubEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.GNAWING_GRUB;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("burrow", "emerge");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 10 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 3)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    public boolean isBurrowed() {
        return burrowTicks > 0;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return (isBurrowed() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) || super.isInvulnerableTo(source);
    }

    /** Dig in. It resurfaces under its target a second later. */
    public void startBurrow() {
        burrowTicks = 20;
        telegraph(getTarget(), 20);
        burrowCooldown = 100 + random.nextInt(60);
        playAction("burrow");
        getNavigation().stop();
        playSound(com.jacob.jjk.registry.ModSounds.GRUB_BURROW.get(), 1f, 1f);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!(level() instanceof ServerLevel sl)) return;
        LivingEntity target = getTarget();
        if (burrowTicks > 0) {
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (burrowTicks < 14) setInvisible(true);
            sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getX(), getY() + 0.1, getZ(), 6, 0.3, 0.05, 0.3, 0.05);
            if (--burrowTicks == 0) emerge(sl, target);
            return;
        }
        if (--burrowCooldown <= 0 && validTarget(target) && onGround() && target.onGround()) {
            double d = distanceToSqr(target);
            if (d > 9 && d < 196) startBurrow();
        }
    }

    private void emerge(ServerLevel sl, LivingEntity target) {
        if (validTarget(target) && distanceToSqr(target) < 400) {
            Vec3 at = target.position();
            if (sl.noCollision(this, getBoundingBox().move(at.subtract(position())))) teleportTo(at.x, at.y, at.z);
        }
        setInvisible(false);
        playAction("emerge");
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.GRUB_EMERGE.get(), SoundSource.HOSTILE, 1.4f, 1f);
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getX(), getY() + 0.3, getZ(), 40, 0.4, 0.2, 0.4, 0.2);
        for (LivingEntity e : victims(getBoundingBox().inflate(1.2, 0.5, 1.2))) {
            e.hurt(damageSources().mobAttack(this), 5);
            e.setDeltaMovement(e.getDeltaMovement().add(0, 0.6, 0));
            e.hurtMarked = true;
        }
    }

    @Override
    protected void onSealed() {
        burrowTicks = 0;
        setInvisible(false);
    }
}
