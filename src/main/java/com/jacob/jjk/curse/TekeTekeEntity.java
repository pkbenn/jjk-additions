package com.jacob.jjk.curse;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Grade 2: the upper half of a girl, dragging herself on her arms terrifyingly fast. Lunges across the ground. */
public class TekeTekeEntity extends CurseEntity {
    private int dashCooldown = 60;
    private int dashWindup;
    private int dashTicks;
    private final Set<UUID> dashHit = new HashSet<>();

    public TekeTekeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.TEKE_TEKE;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("dash");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 70 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ARMOR, 2)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    public void startDash() {
        dashWindup = 10;   // JJK Additions: was 6, too fast to see
        dashCooldown = 60 + random.nextInt(40);
        playAction("dash");
        getNavigation().stop();
    }

    public boolean isDashing() {
        return dashTicks > 0;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!(level() instanceof ServerLevel sl)) return;
        LivingEntity t = getTarget();
        // the clatter of her elbows on the ground
        if (walkAnimation.speed() > 0.2f && tickCount % 4 == 0) {
            sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.TEKE_SKITTER.get(), SoundSource.HOSTILE, 0.8f, 0.9f + random.nextFloat() * 0.2f);
        }
        if (dashWindup > 0) {
            getNavigation().stop();
            if (--dashWindup == 0 && validTarget(t)) {
                Vec3 dir = t.position().subtract(position()).multiply(1, 0, 1).normalize();
                setDeltaMovement(dir.scale(1.6).add(0, 0.15, 0));
                hurtMarked = true;
                dashTicks = 12;
                dashHit.clear();
                sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.TEKE_LUNGE.get(), SoundSource.HOSTILE, 1.3f, 1f);
            }
            return;
        }
        if (dashTicks > 0) {
            dashTicks--;
            for (LivingEntity e : victims(getBoundingBox().inflate(0.6))) {
                if (!dashHit.add(e.getUUID())) continue;
                e.hurt(damageSources().mobAttack(this), 8);
                e.setDeltaMovement(getDeltaMovement().multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.35, 0));
                e.hurtMarked = true;
            }
            return;
        }
        if (--dashCooldown <= 0 && validTarget(t) && onGround() && hasLineOfSight(t)) {
            double d = distanceToSqr(t);
            if (d > 16 && d < 196) startDash();
        }
    }

    @Override
    protected void onSealed() {
        dashWindup = 0;
        dashTicks = 0;
    }
}
