package com.jacob.jjk.curse;

import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 3: a cracked porcelain doll that cries. Its wail drains the strength out of everything around it. */
public class WeepingDollEntity extends CurseEntity {
    public static final double WAIL_RADIUS = 7;
    private int wailCooldown = 80;

    public WeepingDollEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.WEEPING_DOLL;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("wail");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 28 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity t = getTarget();
        if (--wailCooldown <= 0 && validTarget(t) && distanceToSqr(t) < WAIL_RADIUS * WAIL_RADIUS) wail();
    }

    /** Scream: slows, weakens and darkens everything nearby. */
    public void wail() {
        if (!(level() instanceof ServerLevel sl)) return;
        wailCooldown = 140 + random.nextInt(60);
        playAction("wail");
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.DOLL_WAIL.get(), SoundSource.HOSTILE, 1.4f, 1f);
        sl.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 1.2, getZ(), 30, 1.5, 0.6, 1.5, 0.04);
        sl.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
        for (LivingEntity e : victims(getBoundingBox().inflate(WAIL_RADIUS))) {
            if (e.distanceToSqr(this) > WAIL_RADIUS * WAIL_RADIUS) continue;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1), this);
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), this);
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0), this);
        }
    }
}
