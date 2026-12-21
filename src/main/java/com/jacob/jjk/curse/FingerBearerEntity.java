package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Special Grade: a curse that has eaten one of Sukuna's fingers. Boss health bar, a cursed energy beam,
 * calls Fly Heads to it, and always drops the finger it carries.
 */
public class FingerBearerEntity extends CurseEntity {
    private int beamCooldown = 100;
    private int summonCooldown = 200;
    private int beamCharge;

    public FingerBearerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 60;
    }

    @Override
    public CurseType curseType() {
        return CurseType.FINGER_BEARER;
    }

    @Override
    protected java.util.List<String> abilityAnims() {
        return java.util.List.of("beam", "summon");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 18)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || !(level() instanceof ServerLevel sl)) return;

        // Cursed energy beam: a short charge-up, then a line of damage.
        if (beamCharge > 0) {
            getNavigation().stop();
            lookAt(target, 30, 30);
            sl.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getEyeY(), getZ(), 4, 0.6, 0.6, 0.6, 0.02);
            if (--beamCharge == 0) fireBeam(sl, target);
        } else if (--beamCooldown <= 0 && distanceToSqr(target) > 16 && distanceToSqr(target) < 600 && hasLineOfSight(target)) {
            beamCharge = 20;
            telegraph(target, 20);
            playAction("beam");
            sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.BEARER_CHARGE.get(), SoundSource.HOSTILE, 2f, 1f);
            beamCooldown = 120 + random.nextInt(60);
        }

        // Below half health it keeps calling Fly Heads to swarm you.
        if (getHealth() < getMaxHealth() * 0.5f && --summonCooldown <= 0) {
            playAction("summon");
            for (int i = 0; i < 3; i++) {
                FlyHeadEntity fly = ModEntities.<FlyHeadEntity>type(CurseType.FLY_HEAD).create(sl);
                if (fly == null) continue;
                fly.moveTo(getX() + random.nextGaussian() * 2, getY() + 2.5, getZ() + random.nextGaussian() * 2, random.nextFloat() * 360, 0);
                fly.finalizeSpawn(sl, sl.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
                fly.setTarget(target);
                sl.addFreshEntity(fly);
            }
            sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.BEARER_SUMMON.get(), SoundSource.HOSTILE, 1.6f, 1f);
            summonCooldown = 400;
        }
    }

    private void fireBeam(ServerLevel sl, LivingEntity target) {
        Vec3 eye = getEyePosition();
        Vec3 dir = target.getEyePosition().subtract(eye).normalize();
        double range = 28;
        BlockHitResult clip = sl.clip(new ClipContext(eye, eye.add(dir.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double len = clip.getType() == HitResult.Type.MISS ? range : clip.getLocation().distanceTo(eye);
        Fx.at(sl, FxType.CURSE_BEAM, eye, dir, (float) len);
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.BEARER_BEAM.get(), SoundSource.HOSTILE, 2.2f, 1f);
        Vec3 end = eye.add(dir.scale(len));
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.5), e -> e != this && !(e instanceof CurseEntity))) {
            Vec3 c = e.position().add(0, e.getBbHeight() / 2, 0);
            double t = Math.max(0, Math.min(len, c.subtract(eye).dot(dir)));
            if (c.distanceTo(eye.add(dir.scale(t))) > 1.6) continue;
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.technique(this, this), 14);
            e.setDeltaMovement(dir.scale(1.5).add(0, 0.4, 0));
            e.hurtMarked = true;
        }
    }

    public boolean isChargingBeam() {
        return beamCharge > 0;
    }

    @Override
    protected void onSealed() {
        beamCharge = 0;
    }
}
