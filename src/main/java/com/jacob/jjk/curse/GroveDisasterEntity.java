package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Special Grade: a disaster curse born from the fear of the forest. A tall figure of woven roots with a glowing
 * seed caged where its head should be. Sends lines of roots through the ground, blooms poison spores, and heals
 * while it stands on living ground.
 */
public class GroveDisasterEntity extends CurseEntity {
    private int rootCooldown = 60;
    private int sporeCooldown = 160;
    private int pending = -1;
    private String pendingMove;

    public GroveDisasterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 80;
    }

    @Override
    public CurseType curseType() {
        return CurseType.GROVE_DISASTER;
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.GREEN;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("roots", "spores");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 480 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 12)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 6)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.7)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
    }

    public boolean onLivingGround() {
        BlockState s = level().getBlockState(blockPosition().below());
        return s.is(BlockTags.DIRT) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(BlockTags.FLOWERS);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!(level() instanceof ServerLevel sl)) return;
        if (tickCount % 20 == 0 && getHealth() < getMaxHealth() && onLivingGround() && !isSoulWounded()) {
            heal(2);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.3, getZ(), 4, 0.5, 0.1, 0.5, 0);
        }
        if (tickCount % 10 == 0) sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, getX(), getY() + getBbHeight() * 0.8, getZ(), 1, 0.4, 0.3, 0.4, 0);
        LivingEntity t = getTarget();
        if (pending > 0) {
            getNavigation().stop();
            if (--pending == 0 && validTarget(t)) {
                if ("roots".equals(pendingMove)) rootLine(t);
                else sporeBloom(t);
            }
            return;
        }
        if (!validTarget(t)) return;
        double d = distanceToSqr(t);
        if (--sporeCooldown <= 0 && d < 12 * 12) {
            playAction("spores");
            pending = 14;
            telegraph(t, 14);
            pendingMove = "spores";
            sporeCooldown = 200 + random.nextInt(60);
        } else if (--rootCooldown <= 0 && d > 6 && d < 20 * 20) {
            playAction("roots");
            pending = 14;
            telegraph(t, 14);
            pendingMove = "roots";
            rootCooldown = 80 + random.nextInt(40);
        }
    }

    /** A line of root spikes tears through the ground toward the target, rooting whatever it hits. */
    public void rootLine(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 start = position();
        Vec3 dir = t.position().subtract(start).multiply(1, 0, 1);
        int len = (int) Math.min(22, dir.length() + 3);
        Vec3 step = dir.normalize();
        Set<UUID> hit = new HashSet<>();
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.GROVE_ROOTS.get(), SoundSource.HOSTILE, 1.8f, 1f);
        for (int i = 1; i <= len; i++) {
            Vec3 flat = start.add(step.scale(i));
            CurseTasks.later(sl, i, () -> {
                if (!isAlive()) return;
                Vec3 p = ground(sl, flat.x, flat.z, flat.y);
                Fx.at(sl, FxType.ROOT_SPIKE, p, Vec3.ZERO, 1);
                sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState()),
                        p.x, p.y + 0.2, p.z, 8, 0.3, 0.1, 0.3, 0.1);
                for (LivingEntity e : victims(new AABB(p.x - 1.2, p.y - 0.5, p.z - 1.2, p.x + 1.2, p.y + 2.5, p.z + 1.2))) {
                    if (!hit.add(e.getUUID())) continue;
                    e.hurt(damageSources().mobAttack(this), 8);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 3), this);
                    e.setDeltaMovement(e.getDeltaMovement().add(0, 0.5, 0));
                    e.hurtMarked = true;
                }
            });
        }
    }

    /** A cloud of poison spores bursts open where the target stands. */
    public void sporeBloom(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        AreaEffectCloud cloud = new AreaEffectCloud(sl, t.getX(), t.getY(), t.getZ());
        cloud.setOwner(this);
        cloud.setRadius(3.5f);
        cloud.setRadiusPerTick(-0.01f);
        cloud.setDuration(120);
        cloud.setWaitTime(0);
        cloud.setParticle(ParticleTypes.SPORE_BLOSSOM_AIR);
        cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
        sl.addFreshEntity(cloud);
        sl.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, t.getX(), t.getY() + 1, t.getZ(), 80, 2, 1, 2, 0.02);
        sl.playSound(null, t.getX(), t.getY(), t.getZ(), com.jacob.jjk.registry.ModSounds.GROVE_SPIKE.get(), SoundSource.HOSTILE, 1.6f, 1f);
    }

    static Vec3 ground(ServerLevel sl, double x, double z, double nearY) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, nearY + 3, z);
        for (int i = 0; i < 8; i++) {
            if (!sl.getBlockState(m).isAir() && sl.getBlockState(m.above()).isAir()) return new Vec3(x, m.getY() + 1, z);
            m.move(0, -1, 0);
        }
        return new Vec3(x, nearY, z);
    }

    @Override
    protected void onSealed() {
        pending = -1;
    }
}
