package com.jacob.jjk.puppet;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.innate.PuppetManipulation;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * A battle puppet: lacquered wood and black iron around a cursed-energy core, worked from a distance by a Puppet
 * Manipulation user. It cuts with its blade arm up close and fires its barrel arm from range. Only exists while its
 * puppeteer keeps it out; never saved with the world.
 */
public class PuppetEntity extends PathfinderMob implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation SUMMON = RawAnimation.begin().thenPlay("summon");
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(PuppetEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> BORN = SynchedEntityData.defineId(PuppetEntity.class, EntityDataSerializers.INT);
    /** One of Yaga's cursed corpses (the Cursed Corpse item) rather than a battle puppet: a stuffed beast, no barrel. */
    private static final EntityDataAccessor<Boolean> CORPSE = SynchedEntityData.defineId(PuppetEntity.class, EntityDataSerializers.BOOLEAN);

    public boolean isCorpse() {
        return entityData.get(CORPSE);
    }

    public void makeCorpse() {
        entityData.set(CORPSE, true);
    }
    public static final double SHOT_RANGE = 20;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    ServerPlayer owner;
    int shotCd = 30;
    int grade;

    public PuppetEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attrs() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(OWNER, Optional.empty());
        b.define(BORN, Integer.MIN_VALUE / 2);
        b.define(CORPSE, false);
    }

    /** Puts it under a puppeteer, built to their grade: sturdier and harder-hitting as they grow. */
    public void bind(ServerPlayer owner, int grade) {
        this.owner = owner;
        this.grade = grade;
        entityData.set(OWNER, Optional.of(owner.getUUID()));
        entityData.set(BORN, (int) level().getGameTime());
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(24 + 8 * grade);
        var atk = getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) atk.setBaseValue(5 * Grades.power(grade));
        setHealth(getMaxHealth());
    }

    public ServerPlayer owner() {
        return owner;
    }

    /** The puppeteer's UUID, on both sides (the HUD counts puppets with it). */
    public UUID ownerId() {
        return entityData.get(OWNER).orElse(null);
    }

    /** Its puppeteer, their other puppets and their mech: never fight each other. */
    public boolean friendly(Entity e) {
        UUID o = ownerId();
        if (e == null || o == null) return false;
        if (e.getUUID().equals(o)) return true;
        if (e instanceof PuppetEntity p) return o.equals(p.ownerId());
        if (e instanceof MechEntity m) return o.equals(m.pilotId());
        return false;
    }

    @Override
    public boolean isAlliedTo(Entity e) {
        return friendly(e) || super.isAlliedTo(e);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !friendly(target) && super.canAttack(target);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(6, new FollowGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new GuardGoal(this));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && friendly(source.getEntity())) return false;
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("action", "attack");
        boolean hit = super.doHurtTarget(target);
        if (hit && owner != null && target instanceof LivingEntity le) le.setLastHurtByPlayer(owner);
        if (hit) level().playSound(null, getX(), getY() + 1, getZ(), ModSounds.PUPPET_SLASH.get(), SoundSource.PLAYERS, 0.8f, 0.9f + random.nextFloat() * 0.2f);
        return hit;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (tickCount % 10 == 0 && (owner == null || owner.isRemoved() || !PuppetManipulation.tracked(this))) {
            discard();
            return;
        }
        // the barrel arm: from range, every few seconds
        LivingEntity t = getTarget();
        if (!isCorpse() && --shotCd <= 0 && t != null && t.isAlive()) {
            double d = distanceTo(t);
            if (d > 3.5 && d < SHOT_RANGE && hasLineOfSight(t)) {
                shotCd = 60;
                shoot(t);
            } else shotCd = 10;
        }
    }

    /** Levels the barrel and fires a bolt of cursed energy at its target. */
    void shoot(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        triggerAnim("action", "shoot");
        getLookControl().setLookAt(t, 60, 60);
        com.jacob.jjk.curse.CurseTasks.later(sl, 5, () -> {
            if (!isAlive() || !t.isAlive()) return;
            Vec3 from = position().add(0, getBbHeight() * 0.62, 0);
            Vec3 to = t.position().add(0, t.getBbHeight() * 0.5, 0);
            Fx.at(sl, FxType.PUPPET_SHOT, from, to.subtract(from), (float) from.distanceTo(to));
            sl.playSound(null, getX(), getY() + 1, getZ(), ModSounds.PUPPET_SHOT.get(), SoundSource.PLAYERS, 0.9f, 0.9f + random.nextFloat() * 0.25f);
            ServerPlayer o = owner;
            DamageSource src = JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(this, o != null ? o : this));
            if (t.hurt(src, 4 * Grades.power(grade)) && o != null) t.setLastHurtByPlayer(o);
        });
    }

    /** Back to its puppeteer: folds away without a trace. */
    public void recall() {
        if (isRemoved()) return;
        if (level() instanceof ServerLevel sl) Fx.at(sl, FxType.PUPPET_DEPLOY, position(), Vec3.ZERO, -1);
        discard();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) {
            Fx.at(sl, FxType.PUPPET_BREAK, position().add(0, 0.8, 0), Vec3.ZERO, 1);
            sl.playSound(null, getX(), getY() + 1, getZ(), ModSounds.PUPPET_BREAK.get(), SoundSource.PLAYERS, 1f, 1f);
        }
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= 2 && !isRemoved()) remove(RemovalReason.KILLED);
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }

    // ---------------------------------------------------------------- AI

    static boolean usable(LivingEntity t) {
        return t != null && t.isAlive() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /** Keeps near the puppeteer; strung back to them if left far behind. */
    static class FollowGoal extends Goal {
        final PuppetEntity s;
        int repath;

        FollowGoal(PuppetEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return s.owner != null && s.getTarget() == null && s.distanceToSqr(s.owner) > 16;
        }

        @Override
        public void tick() {
            if (s.owner == null) return;
            Entity anchor = s.owner.getVehicle() instanceof MechEntity m ? m : s.owner;
            if (s.distanceToSqr(anchor) > 28 * 28 && s.owner.level() == s.level()) {
                Vec3 at = anchor.position().add(s.random.nextDouble() * 3 - 1.5, 0, s.random.nextDouble() * 3 - 1.5);
                s.teleportTo(at.x, at.y, at.z);
                if (s.level() instanceof ServerLevel sl) Fx.at(sl, FxType.PUPPET_DEPLOY, at, Vec3.ZERO, 1);
                s.getNavigation().stop();
                return;
            }
            if (--repath <= 0) {
                repath = 5;
                s.getNavigation().moveTo(anchor.getX(), anchor.getY(), anchor.getZ(), 1.3);
            }
        }

        @Override
        public void stop() {
            s.getNavigation().stop();
        }
    }

    /** Targets: whatever hurt the puppeteer, whatever they're fighting, and monsters closing on them. */
    static class GuardGoal extends TargetGoal {
        final PuppetEntity s;
        LivingEntity pick;

        GuardGoal(PuppetEntity s) {
            super(s, false, false);
            this.s = s;
        }

        @Override
        public boolean canUse() {
            if (s.owner == null || s.tickCount % 5 != 0) return false;
            ServerPlayer o = s.owner;
            LivingEntity c = null;
            if (usable(o.getLastHurtByMob()) && o.tickCount - o.getLastHurtByMobTimestamp() < 200) c = o.getLastHurtByMob();
            else if (usable(o.getLastHurtMob()) && o.tickCount - o.getLastHurtMobTimestamp() < 200) c = o.getLastHurtMob();
            else {
                for (Mob m : s.level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(16),
                        m -> m instanceof Enemy && m.isAlive() && (m.getTarget() == o || m.getTarget() instanceof PuppetEntity p && p.owner == o))) {
                    c = m;
                    break;
                }
            }
            if (c == null || s.friendly(c) || c.distanceToSqr(s) > 32 * 32) return false;
            pick = c;
            return true;
        }

        @Override
        public void start() {
            s.setTarget(pick);
            super.start();
        }

        @Override
        protected double getFollowDistance() {
            return 32;
        }
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 4, state -> {
            if (level().getGameTime() - entityData.get(BORN) < 18) {
                state.getController().transitionLength(0);
                return state.setAndContinue(SUMMON);
            }
            state.getController().transitionLength(4);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        AnimationController<PuppetEntity> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
        action.triggerableAnim("attack", RawAnimation.begin().thenPlay("attack"));
        action.triggerableAnim("shoot", RawAnimation.begin().thenPlay("shoot"));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
