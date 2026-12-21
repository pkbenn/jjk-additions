package com.jacob.jjk.curse;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Special Grade: a disaster curse born from the fear of the sea. A barnacled deep-sea brute with a glowing lure.
 * Spits homing swarms of biting fish, and drives everything back with a tidal surge. At home in water.
 */
public class TideDisasterEntity extends CurseEntity {
    private static final DustParticleOptions FISH = new DustParticleOptions(new Vector3f(0.75f, 0.85f, 0.9f), 1.0f);
    private static final DustParticleOptions FISH_DARK = new DustParticleOptions(new Vector3f(0.2f, 0.35f, 0.45f), 1.2f);
    private int swarmCooldown = 50;
    private int surgeCooldown = 100;
    private int pending = -1;
    private String pendingMove;

    public TideDisasterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 80;
    }

    @Override
    public CurseType curseType() {
        return CurseType.TIDE_DISASTER;
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.BLUE;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("swarm", "surge");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 570 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 15)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ARMOR, 8)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new RandomStrollGoal(this, 0.7));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!(level() instanceof ServerLevel sl)) return;
        LivingEntity t = getTarget();
        if (isInWater() && validTarget(t)) {  // swims straight at you
            Vec3 to = t.position().subtract(position()).normalize().scale(0.08);
            setDeltaMovement(getDeltaMovement().add(to));
        }
        if (tickCount % 6 == 0) sl.sendParticles(ParticleTypes.DRIPPING_WATER, getX(), getY() + getBbHeight() * 0.7, getZ(), 2, 0.6, 0.4, 0.6, 0);
        if (pending > 0) {
            getNavigation().stop();
            if (--pending == 0 && validTarget(t)) {
                if ("surge".equals(pendingMove)) surge();
                else {
                    fishSwarm(t);
                    CurseTasks.later(sl, 5, () -> { if (isAlive() && validTarget(getTarget())) fishSwarm(getTarget()); });
                    CurseTasks.later(sl, 10, () -> { if (isAlive() && validTarget(getTarget())) fishSwarm(getTarget()); });
                }
            }
            return;
        }
        if (!validTarget(t)) return;
        double d = distanceToSqr(t);
        if (--surgeCooldown <= 0 && d < 6 * 6) {
            playAction("surge");
            pending = 11;
            telegraph(t, 11);
            pendingMove = "surge";
            surgeCooldown = 140 + random.nextInt(40);
        } else if (--swarmCooldown <= 0 && d > 9 && d < 20 * 20 && hasLineOfSight(t)) {
            playAction("swarm");
            pending = 8;
            telegraph(t, 8);
            pendingMove = "swarm";
            swarmCooldown = 70 + random.nextInt(30);
        }
    }

    /** A school of curse-fish pours out of its mouth and chases the target for two seconds. */
    public void fishSwarm(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 mouth = position().add(getLookAngle().multiply(1, 0, 1).normalize().scale(1.2)).add(0, getBbHeight() * 0.7, 0);
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.TIDE_CHARGE.get(), SoundSource.HOSTILE, 1.3f, 1f);
        new Swarm(sl, t, mouth).step();
    }

    private final class Swarm {
        final ServerLevel sl;
        final LivingEntity target;
        Vec3 pos;
        int life = 40;

        Swarm(ServerLevel sl, LivingEntity target, Vec3 pos) {
            this.sl = sl;
            this.target = target;
            this.pos = pos;
        }

        void step() {
            if (!isAlive() || !target.isAlive() || --life < 0) return;
            Vec3 to = center(target).subtract(pos);
            if (to.length() < 1.2) {
                target.hurt(damageSources().mobAttack(TideDisasterEntity.this), 7);
                Vec3 push = to.normalize().scale(0.6);
                target.setDeltaMovement(target.getDeltaMovement().add(push.x, 0.25, push.z));
                target.hurtMarked = true;
                sl.sendParticles(ParticleTypes.SPLASH, pos.x, pos.y, pos.z, 30, 0.5, 0.5, 0.5, 0.2);
                sl.sendParticles(FISH, pos.x, pos.y, pos.z, 12, 0.5, 0.5, 0.5, 0.1);
                return;
            }
            pos = pos.add(to.normalize().scale(Math.min(0.9, to.length())));
            sl.sendParticles(FISH, pos.x, pos.y, pos.z, 6, 0.35, 0.3, 0.35, 0.02);
            sl.sendParticles(FISH_DARK, pos.x, pos.y, pos.z, 3, 0.3, 0.25, 0.3, 0.02);
            sl.sendParticles(ParticleTypes.BUBBLE_POP, pos.x, pos.y, pos.z, 2, 0.3, 0.3, 0.3, 0.02);
            if (life % 3 == 0) sl.sendParticles(ParticleTypes.FALLING_WATER, pos.x, pos.y, pos.z, 2, 0.2, 0.2, 0.2, 0);
            CurseTasks.later(sl, 1, this::step);
        }
    }

    /** A wave bursts out from its body: hurts, pushes away and slows everything nearby. */
    public void surge() {
        if (!(level() instanceof ServerLevel sl)) return;
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.TIDE_WAVE.get(), SoundSource.HOSTILE, 2f, 1f);
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI * 2 / 48;
            for (double r = 1.5; r <= 6; r += 1.5) {
                sl.sendParticles(ParticleTypes.SPLASH, getX() + Math.cos(a) * r, getY() + 0.3, getZ() + Math.sin(a) * r, 2, 0.1, 0.2, 0.1, 0.1);
            }
            sl.sendParticles(ParticleTypes.BUBBLE_POP, getX() + Math.cos(a) * 3, getY() + 0.6, getZ() + Math.sin(a) * 3, 1, 0.2, 0.2, 0.2, 0.05);
        }
        for (LivingEntity e : victims(getBoundingBox().inflate(6.5, 2, 6.5))) {
            if (e.distanceToSqr(this) > 6.5 * 6.5) continue;
            e.hurt(damageSources().mobAttack(this), 8);
            Vec3 push = e.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.8);
            e.setDeltaMovement(push.x, 0.5, push.z);
            e.hurtMarked = true;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
        }
    }

    @Override
    protected void onSealed() {
        pending = -1;
    }
}
