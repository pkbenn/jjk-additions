package com.jacob.jjk.curse;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

/**
 * Grade 1: the slit-mouthed woman of urban legend. Fast, carries huge scissors, and blinks behind you.
 * She asks her question once when she first finds you.
 */
public class KuchisakeOnnaEntity extends CurseEntity {
    private int blinkCooldown = 80;
    private boolean asked;

    public KuchisakeOnnaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.KUCHISAKE_ONNA;
    }

    @Override
    protected java.util.List<String> abilityAnims() {
        return java.util.List.of("blink");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    private int blinked = -100;

    /** JJK Additions: half a second between appearing behind you and the scissors, so the sound is a warning. */
    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        return tickCount - blinked >= 10 && super.doHurtTarget(target);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) return;
        if (!asked && target instanceof ServerPlayer p && distanceToSqr(p) < 400) {
            asked = true;
            p.sendSystemMessage(Component.literal("<Kuchisake-onna> ").withStyle(ChatFormatting.DARK_RED)
                    .append(Component.literal("Am I pretty?").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC)));
            playSound(com.jacob.jjk.registry.ModSounds.KUCHISAKE_WHISPER.get(), 1f, 1f);
        }
        // Blink behind the target now and then, especially when it keeps its distance.
        if (--blinkCooldown <= 0 && distanceToSqr(target) > 9 && hasLineOfSight(target)) {
            Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(2));
            if (level() instanceof ServerLevel sl && sl.noCollision(this, getBoundingBox().move(behind.subtract(position())))) {
                sl.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0.02);
                playAction("blink");
                teleportTo(behind.x, behind.y, behind.z);
                sl.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0.02);
                sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.KUCHISAKE_BLINK.get(), SoundSource.HOSTILE, 1.1f, 1f);
                lookAt(target, 360, 360);
            }
            blinkCooldown = 100 + random.nextInt(60);
            blinked = tickCount;
        }
    }
}
