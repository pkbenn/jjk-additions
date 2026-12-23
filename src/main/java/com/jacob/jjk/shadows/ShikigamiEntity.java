package com.jacob.jjk.shadows;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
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
import java.util.List;
import java.util.UUID;

/**
 * A Ten Shadows shikigami: shaped from its summoner's shadow and cursed energy. It only exists while TenShadows keeps
 * track of it (never saved with the world), follows its summoner, and fights whatever fights them.
 *
 * A "wild" one is the subject of a taming ritual instead: it hunts its summoner and nobody else, and anyone else
 * touching it voids the ritual.
 */
public abstract class ShikigamiEntity extends PathfinderMob implements GeoEntity {
    protected static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    protected static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    protected static final RawAnimation RUN = RawAnimation.begin().thenLoop("run");
    protected static final RawAnimation RIDE = RawAnimation.begin().thenLoop("ride");
    protected static final RawAnimation SUMMON = RawAnimation.begin().thenPlay("summon");
    /** Game time it was called up, so everyone who sees it (even someone arriving late) knows whether it's still rising. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> RISEN_AT =
            net.minecraft.network.syncher.SynchedEntityData.defineId(ShikigamiEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected ServerPlayer owner;
    protected UUID ownerId;
    protected boolean wild;
    /** Set when TenShadows removes it on purpose (dismissed, ritual over), so that isn't treated as being destroyed. */
    boolean released;

    protected ShikigamiEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public abstract Shiki kind();

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(RISEN_AT, Integer.MIN_VALUE / 2);
    }

    /** How long its "summon" animation (climbing out of the ink) runs, in ticks. */
    protected int riseTicks() {
        return 20;
    }

    /** Has a "run" animation for when it's going flat out. */
    protected boolean canRun() {
        return false;
    }

    /** The looping animation for what it's doing right now. */
    protected RawAnimation moveAnimation(boolean moving) {
        if (!moving) return IDLE;
        double dx = getX() - xo, dz = getZ() - zo;
        return canRun() && dx * dx + dz * dz > 0.04 ? RUN : WALK;
    }

    protected List<String> abilityAnims() {
        return List.of();
    }

    public void bind(ServerPlayer owner, boolean wild) {
        this.owner = owner;
        this.ownerId = owner.getUUID();
        this.wild = wild;
        entityData.set(RISEN_AT, (int) level().getGameTime());
        if (wild) {   // a ritual: tougher than the tamed version
            var hp = getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hp != null) hp.setBaseValue(hp.getBaseValue() * 1.5);
            setHealth(getMaxHealth());
            setTarget(owner);
        } else empower(com.jacob.jjk.sorcery.Sorcery.data(owner).grade());
    }

    /** JJK Additions: a tamed shikigami is as strong as its summoner was when they called it. */
    void empower(int grade) {
        double scale = CurseNumbers.gradeScale(grade);
        var hp = getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(baseHealth(hp.getBaseValue(), scale));
        setHealth(getMaxHealth());
        var dmg = getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) dmg.setBaseValue(dmg.getBaseValue() * CurseNumbers.get("shikigami.damage"));
    }

    protected double baseHealth(double base, double scale) {
        return base * CurseNumbers.get("shikigami.health") * scale;
    }

    public ServerPlayer owner() {
        return owner;
    }

    public boolean isWild() {
        return wild;
    }

    /** Same summoner (and that summoner, when tamed): never fight each other. */
    public boolean friendly(Entity e) {
        if (e == null || owner == null) return false;
        if (e instanceof ShikigamiEntity s) return s.owner == owner && s.wild == wild;
        if (e instanceof com.jacob.jjk.curse.CurseEntity c) return !wild && c.master() == owner;   // the summoner's absorbed curses
        return !wild && e == owner;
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
        addAttackGoals();
        goalSelector.addGoal(6, new FollowSummonerGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 10f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new GuardGoal(this));
    }

    /** Subclasses add how they fight. */
    protected abstract void addAttackGoals();

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (!level().isClientSide) {
            if (friendly(by)) return false;   // a summoner can't hurt their own shikigami (or a shikigami its sibling)
            if (wild && by != null && by != owner && !(by instanceof ShikigamiEntity s && s.wild && s.owner == owner)) {
                // the ritual must be faced alone: someone else stepping in voids it (Mahoraga keeps fighting; the rest vanish)
                if (!TenShadows.voidRitual(owner, by)) return false;
            }
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            long now = level().getGameTime();
            boolean big = getMaxHealth() >= 200;
            if (now - lastFlinch >= 10 && (!big || amount >= getMaxHealth() * 0.03f)) {
                lastFlinch = now;
                triggerAnim("react", "hurt");
            }
        }
        return hurt;
    }

    private long lastFlinch = -100;

    @Override
    public boolean doHurtTarget(Entity target) {
        playAction("attack");
        boolean hit = super.doHurtTarget(target);
        // the summoner gets the credit for what their shikigami bring down
        if (hit && !wild && owner != null && target instanceof LivingEntity le) le.setLastHurtByPlayer(owner);
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) TenShadows.onDestroyed(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        // only exists while its summoner keeps it here
        if (tickCount % 10 == 0 && !TenShadows.tracked(this)) {
            released = true;
            discard();
            return;
        }
        wildRetarget();
    }

    /** A ritual's shikigami hunts its summoner. */
    protected void wildRetarget() {
        if (wild && owner != null && getTarget() != owner && owner.isAlive()) setTarget(owner);
    }

    /** Sink back into the shadow, without counting as destroyed. */
    public void release() {
        if (isRemoved()) return;
        released = true;
        if (level() instanceof ServerLevel sl) Fx.at(sl, FxType.SHADOW_DISMISS, position(), Vec3.ZERO, getBbWidth());
        discard();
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
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level() instanceof ServerLevel && deathTime == 1) triggerAnim("react", "death");
        if (level() instanceof ServerLevel sl && deathTime == 1) Fx.at(sl, FxType.SHADOW_DISMISS, position(), Vec3.ZERO, getBbWidth() + 0.5f);
        if (deathTime >= 10 && !isRemoved()) remove(RemovalReason.KILLED);
    }

    // ---------------------------------------------------------------- shared AI

    static boolean usable(LivingEntity t) {
        return t != null && t.isAlive() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /** Stays with the summoner: walks to them, and catches up through the shadows if left far behind. */
    static class FollowSummonerGoal extends Goal {
        final ShikigamiEntity s;
        int repath;

        FollowSummonerGoal(ShikigamiEntity s) {
            this.s = s;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !s.wild && s.owner != null && s.getTarget() == null && s.distanceToSqr(s.owner) > s.followDistance() * s.followDistance();
        }

        @Override
        public void tick() {
            if (s.owner == null) return;
            if (s.distanceToSqr(s.owner) > 24 * 24 && s.owner.level() == s.level()) {
                Vec3 at = s.owner.position().add(s.random.nextDouble() * 2 - 1, s.flies() ? 2.5 : 0, s.random.nextDouble() * 2 - 1);
                if (s.level() instanceof ServerLevel sl) Fx.at(sl, FxType.SHADOW_DISMISS, s.position(), Vec3.ZERO, s.getBbWidth());
                s.teleportTo(at.x, at.y, at.z);
                if (s.level() instanceof ServerLevel sl) Fx.at(sl, FxType.SHADOW_SUMMON, at, Vec3.ZERO, s.getBbWidth());
                s.getNavigation().stop();
                return;
            }
            // (goals only tick every other game tick, so this counts calls rather than testing tickCount)
            if (--repath <= 0) {
                repath = 5;
                s.getNavigation().moveTo(s.owner.getX(), s.owner.getY() + (s.flies() ? 2.5 : 0), s.owner.getZ(), 1.25);
            }
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            s.getNavigation().stop();
        }
    }

    protected double followDistance() {
        return 5;
    }

    protected boolean flies() {
        return false;
    }

    /** Targets: whatever hurt the summoner, whatever the summoner is fighting, and monsters closing in on them. */
    static class GuardGoal extends TargetGoal {
        final ShikigamiEntity s;
        LivingEntity pick;

        GuardGoal(ShikigamiEntity s) {
            super(s, false, false);
            this.s = s;
        }

        @Override
        public boolean canUse() {
            if (s.wild || s.owner == null || s.isVehicle()) return false;
            if (s.tickCount % 5 != 0) return false;
            ServerPlayer o = s.owner;
            LivingEntity c = null;
            if (usable(o.getLastHurtByMob()) && o.tickCount - o.getLastHurtByMobTimestamp() < 200) c = o.getLastHurtByMob();
            else if (usable(o.getLastHurtMob()) && o.tickCount - o.getLastHurtMobTimestamp() < 200) c = o.getLastHurtMob();
            else {
                for (Mob m : s.level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(14),
                        m -> m instanceof Enemy && m.isAlive() && (m.getTarget() == o || m.getTarget() instanceof ShikigamiEntity t && t.owner == o))) {
                    c = m;
                    break;
                }
            }
            if (c == null || s.friendly(c) || c == o || c.distanceToSqr(s) > 32 * 32) return false;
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
            if (level().getGameTime() - entityData.get(RISEN_AT) < riseTicks()) {
                state.getController().transitionLength(0);   // no blend in from a standing pose: it starts down in the ink
                return state.setAndContinue(SUMMON);
            }
            state.getController().transitionLength(4);
            return state.setAndContinue(moveAnimation(state.isMoving()));
        }));
        AnimationController<ShikigamiEntity> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
        action.triggerableAnim("attack", RawAnimation.begin().thenPlay("attack"));
        for (String a : abilityAnims()) action.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
        controllers.add(action);
        AnimationController<ShikigamiEntity> react = new AnimationController<>(this, "react", 1, state -> PlayState.STOP);
        react.triggerableAnim("hurt", RawAnimation.begin().thenPlay("hurt"));
        react.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("death"));
        controllers.add(react);
    }

    public void playAction(String name) {
        if (!level().isClientSide) triggerAnim("action", name);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
