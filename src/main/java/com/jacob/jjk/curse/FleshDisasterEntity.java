package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Special Grade: a disaster curse born from humans' fear of each other. A body that keeps reshaping itself.
 * Its touch withers, its arm grows into a blade, it regenerates whenever nobody is pressuring it, and when hurt
 * it warps nearby creatures into Lurkers.
 */
public class FleshDisasterEntity extends CurseEntity {
    public static final double SLASH_RANGE = 4.8;
    private int slashCooldown = 40;
    private int slashWindup;
    private int transfigureCooldown = 200;
    private int transfigureWindup;

    public FleshDisasterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 90;
    }

    @Override
    public CurseType curseType() {
        return CurseType.FLESH_DISASTER;
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.PURPLE;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("summon", "warp");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 450 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity le) {
            // it touches the soul, not just the body: armor doesn't help against this part
            le.hurt(com.jacob.jjk.sorcery.JjkDamage.technique(this, this), 4);
            le.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), this);
            le.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0), this);
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean r = super.hurt(source, amount);
        if (r && isCursedEnergy(source) && random.nextInt(4) == 0) playAction("warp");
        return r;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!(level() instanceof ServerLevel sl)) return;
        // Left alone for 4 seconds, it reshapes its wounds away.
        if (tickCount % 10 == 0 && getHealth() < getMaxHealth() && sl.getGameTime() - lastPlayerHit > 80 && !isSoulWounded()) {
            heal(2);
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.2, getZ(), 3, 0.3, 0.5, 0.3, 0);
        }
        LivingEntity t = getTarget();
        if (slashWindup > 0) {
            getNavigation().stop();
            if (--slashWindup == 0) slash();
            return;
        }
        if (transfigureWindup > 0) {
            getNavigation().stop();
            if (--transfigureWindup == 0) transfigure(sl);
            return;
        }
        if (!validTarget(t)) return;
        if (--transfigureCooldown <= 0 && getHealth() < getMaxHealth() * 0.6f) {
            playAction("summon");
            transfigureWindup = 18;
            telegraph(t, 18);
            transfigureCooldown = 400;
        } else if (--slashCooldown <= 0 && distanceToSqr(t) < SLASH_RANGE * SLASH_RANGE) {
            playAction("attack");
            lookAt(t, 360, 30);
            slashWindup = 9;
            telegraph(t, 9);
            slashCooldown = 60 + random.nextInt(30);
        }
    }

    /** The arm becomes a blade: a wide arc in front of it. */
    public void slash() {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        Fx.at(sl, FxType.BLADE_SLASH, position().add(0, 1.2, 0), fwd, (float) SLASH_RANGE);
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.FLESH_SLASH.get(), SoundSource.HOSTILE, 1.4f, 1f);
        for (LivingEntity e : victims(getBoundingBox().inflate(SLASH_RANGE, 1.5, SLASH_RANGE))) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() > SLASH_RANGE + e.getBbWidth() / 2) continue;
            if (to.lengthSqr() > 0.25 && to.normalize().dot(fwd) < Math.cos(Math.toRadians(55))) continue;
            e.hurt(damageSources().mobAttack(this), 15);
            e.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), this);
            Vec3 push = to.normalize().scale(1.2);
            e.setDeltaMovement(push.x, 0.35, push.z);
            e.hurtMarked = true;
        }
    }

    /** Warps up to two nearby non-curse mobs into Lurkers; makes up the rest from its own flesh. */
    public int transfigure(ServerLevel sl) {
        int made = 0;
        List<Mob> victims = sl.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(10), m -> m.isAlive() && !(m instanceof CurseEntity));
        for (Mob m : victims) {
            if (made >= 2) break;
            if (spawnLurker(sl, m.position())) {
                sl.sendParticles(ParticleTypes.SQUID_INK, m.getX(), m.getY() + 1, m.getZ(), 30, 0.4, 0.6, 0.4, 0.05);
                m.discard();
                made++;
            }
        }
        while (made < 2) {
            Vec3 at = position().add(random.nextGaussian() * 1.5, 0, random.nextGaussian() * 1.5);
            if (!spawnLurker(sl, at)) break;
            made++;
        }
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.FLESH_MORPH.get(), SoundSource.HOSTILE, 1.6f, 1f);
        return made;
    }

    private boolean spawnLurker(ServerLevel sl, Vec3 at) {
        LurkerEntity l = ModEntities.<LurkerEntity>type(CurseType.LURKER).create(sl);
        if (l == null) return false;
        l.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
        l.finalizeSpawn(sl, sl.getCurrentDifficultyAt(l.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        if (getTarget() != null) l.setTarget(getTarget());
        sl.addFreshEntity(l);
        sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1, at.z, 20, 0.3, 0.6, 0.3, 0.05);
        return true;
    }

    @Override
    protected void onSealed() {
        slashWindup = 0;
        transfigureWindup = 0;
    }
}
