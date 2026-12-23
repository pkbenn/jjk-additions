package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * Base for all curses. Like in the show, curses can only really be hurt by cursed energy: anything a player
 * does (fists, weapons, techniques) counts, but lava, falls, other mobs and so on only do a fraction.
 *
 * Models are GeckoLib (Blockbench) models: a looping "move" controller plays idle/walk, and an "action"
 * controller plays one-shot animations (attack and each curse's abilities) when the server triggers them.
 */
public abstract class CurseEntity extends Monster implements GeoEntity {
    /** Every curse's health is its listed value times this (0.49: curses were too easy to put down). */
    public static final double HP_SCALE = 2;
    /** Damage multiplier for attacks without cursed energy behind them. */
    public static final float MUNDANE_DAMAGE = 0.35f;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected final ServerBossEvent bossBar;
    /** Game tick a player last hurt this curse (used by curses that regenerate when left alone). */
    protected long lastPlayerHit = -1000;

    protected CurseEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 5 + curseType().grade * 5;
        this.bossBar = curseType().isBoss()
                ? new ServerBossEvent(getDisplayName(), bossColor(), BossEvent.BossBarOverlay.NOTCHED_10)
                : null;
    }

    public abstract CurseType curseType();

    // ---------------------------------------------------------------- servants (Cursed Spirit Manipulation)

    /** Set when a sorcerer has absorbed this curse and released it to fight for them. Never saved with the world. */
    private net.minecraft.server.level.ServerPlayer master;
    /** Whether it serves someone, for the client (which never knows who): riding, mostly. */
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> DATA_SERVANT =
            net.minecraft.network.syncher.SynchedEntityData.defineId(CurseEntity.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SERVANT, false);
    }

    /** Serves someone (works on both sides). */
    public boolean isServantClient() {
        return entityData.get(DATA_SERVANT);
    }

    public net.minecraft.server.level.ServerPlayer master() {
        return master;
    }

    public boolean isServant() {
        return master != null;
    }

    /** Turn this curse into its master's servant: it follows them and fights whatever threatens them. */
    public void serve(net.minecraft.server.level.ServerPlayer owner) {
        master = owner;
        entityData.set(DATA_SERVANT, true);
        setPersistenceRequired();
        setTarget(null);
        targetSelector.removeAllGoals(g -> true);
        targetSelector.addGoal(1, new com.jacob.jjk.innate.SpiritGoals.Guard(this));
        goalSelector.addGoal(5, new com.jacob.jjk.innate.SpiritGoals.Follow(this));
        if (bossBar != null) bossBar.removeAllPlayers();
    }

    /** Same master, the master themself, or one of the master's shikigami. */
    public boolean friendlyTo(Entity e) {
        if (master == null || e == null) return false;
        if (e == master) return true;
        if (e instanceof CurseEntity c) return c.master == master;
        return e instanceof com.jacob.jjk.shadows.ShikigamiEntity s && s.owner() == master && !s.isWild();
    }

    @Override
    public boolean isAlliedTo(Entity e) {
        return friendlyTo(e) || super.isAlliedTo(e);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !friendlyTo(target) && super.canAttack(target);
    }

    @Override
    public boolean shouldBeSaved() {
        return master == null && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return master == null && super.removeWhenFarAway(dist);
    }

    /** One-shot animations this curse can play besides "attack". */
    protected List<String> abilityAnims() {
        return List.of();
    }

    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.RED;
    }

    /**
     * Does this hit carry cursed energy? Every sorcerer's attack does. A Heavenly-Restricted body has none, so its
     * plain weapons and fists don't: it needs a cursed tool, or one of its physical arts.
     */
    public static boolean isCursedEnergy(DamageSource source) {
        if (source.getEntity() instanceof CurseEntity c && c.isServant()) return true;   // a curse's own body is cursed energy
        if (source.getEntity() instanceof com.jacob.jjk.shadows.ShikigamiEntity) return true;   // made of cursed energy
        if (!(source.getEntity() instanceof Player p)) return false;
        var d = p.getData(com.jacob.jjk.registry.ModAttachments.SORCERER);
        if (d.restriction != com.jacob.jjk.sorcery.Restriction.PHYSICAL) return true;
        return com.jacob.jjk.sorcery.HeavenlyBody.artHit || d.blowCharged
                || source.is(net.minecraft.world.damagesource.DamageTypes.INDIRECT_MAGIC)
                || source.is(com.jacob.jjk.sorcery.JjkDamage.TECHNIQUE) || source.is(com.jacob.jjk.sorcery.JjkDamage.HOLLOW_PURPLE)
                || com.jacob.jjk.tool.ToolEvents.isCursedTool(p.getMainHandItem());
    }

    // ---------------------------------------------------------------- sealing (Inverted Spear of Heaven)

    private long sealedUntil;

    /** Cut this curse's techniques: no abilities for a while. */
    private long sealableAgainAt;

    /** JJK Additions: when a Special Grade can next have its technique sealed (game time). */
    public long sealableAgainAt() {
        return sealableAgainAt;
    }

    public void seal(int ticks) {
        if (curseType().isSpecial()) {   // JJK Additions: a tool can't keep a boss switched off: shorter seals, and a breather after each
            if (level().getGameTime() < sealableAgainAt) return;
            ticks = (int) Math.round(ticks * com.jacob.jjk.config.CurseNumbers.get("bosses.sealShare"));
            sealableAgainAt = level().getGameTime() + ticks + Math.round(com.jacob.jjk.config.CurseNumbers.get("bosses.sealGapSeconds") * 20);
        }
        sealedUntil = level().getGameTime() + ticks;
        playSound(com.jacob.jjk.registry.ModSounds.CURSE_SEALED.get(), 1.2f, getVoicePitch());
        onSealed();
    }

    private long soulWoundUntil;

    /** Split Soul Katana: a wounded soul can't regenerate for a while. */
    public void soulWound(int ticks) {
        soulWoundUntil = level().getGameTime() + ticks;
    }

    public boolean isSoulWounded() {
        return level().getGameTime() < soulWoundUntil;
    }

    /** No abilities right now: technique sealed, or stunned. */
    public boolean isSealed() {
        return level().getGameTime() < sealedUntil || hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED);
    }

    /** Its technique specifically is sealed (Black Rope, Inverted Spear), not just stunned. */
    public boolean techniqueSealed() {
        return level().getGameTime() < sealedUntil;
    }

    /** Stunned: whatever it was winding up is lost. */
    public void interruptAbility() {
        onSealed();
    }

    /** Called when sealed: subclasses cancel whatever ability they were winding up. */
    protected void onSealed() {}

    /**
     * An ability is winding up and will land on the target in this many ticks. Someone holding the Black Rope gets the
     * chance to Unravel it (which seals the curse, cancelling the wind-up through onSealed).
     */
    protected void telegraph(LivingEntity target, int windupTicks) {
        if (target instanceof net.minecraft.server.level.ServerPlayer p) com.jacob.jjk.tool.BatchThree.openUnravel(p, this, windupTicks);
    }

    // ---------------------------------------------------------------- voice: every curse murmurs, shrieks and dissolves

    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return com.jacob.jjk.registry.ModSounds.CURSE_AMBIENT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return com.jacob.jjk.registry.ModSounds.CURSE_HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return com.jacob.jjk.registry.ModSounds.CURSE_DEATH.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;   // every ~8s on average: present, not constant
    }

    /** Voice pitch by size: little curses squeal, the big ones rumble. */
    @Override
    public float getVoicePitch() {
        float size = getBbHeight() * Math.max(1f, getBbWidth());
        float base = net.minecraft.util.Mth.clamp(1.35f - size * 0.12f, 0.6f, 1.4f);
        return base * (0.92f + random.nextFloat() * 0.16f);
    }

    @Override
    protected float getSoundVolume() {
        return net.minecraft.util.Mth.clamp(0.7f + getBbHeight() * 0.15f, 0.7f, 1.6f);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide) {
            Entity by = source.getEntity();
            if (friendlyTo(by)) return false;   // a master's own blows (and their other servants') pass through
            if (!isCursedEnergy(source)) amount *= mundane();
            else lastPlayerHit = level().getGameTime();
            // curses ignore damage from other curses by default; a servant is fair game, so fight back
            if (by instanceof CurseEntity c && c.isServant() && !friendlyTo(c) && isAlive()) setTarget(c);
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) flinch(amount);
        return hurt;
    }

    /** JJK Additions: what a hit with no cursed energy in it is worth. */
    protected float mundane() {
        return MUNDANE_DAMAGE;
    }

    /** JJK Additions: sorcerer XP for beating it, and the grade it counts as. */
    public int killXp() {
        return curseType().xp;
    }

    public int grade() {
        return curseType().grade;
    }

    private long lastFlinch = -100;

    /** A visible flinch, at most every half second; the great curses only flinch at real blows. */
    protected void flinch(float amount) {
        long now = level().getGameTime();
        boolean big = curseType().isSpecial() || getMaxHealth() >= 200 * HP_SCALE;
        if (now - lastFlinch < 10 || big && amount < getMaxHealth() * 0.03f) return;
        lastFlinch = now;
        triggerAnim("react", "hurt");
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        playAction("attack");
        boolean hit = super.doHurtTarget(target);
        if (hit && master != null && target instanceof LivingEntity le) le.setLastHurtByPlayer(master);   // kills credit the master
        return hit;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (master != null && !level().isClientSide) com.jacob.jjk.innate.SpiritManipulation.onServantDied(this);
    }

    /** Shared targeting/idle goals. Subclasses add their own movement and attacks. */
    protected void addBaseGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, CurseEntity.class));
        // Curses feel cursed energy: a Heavenly-Restricted body has none, so they only notice it up close.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                t -> com.jacob.jjk.sorcery.HeavenlyBody.visibleToCurse(this, t)));
    }

    // ---------------------------------------------------------------- helpers for abilities

    /** Everything alive in a box that a curse should hurt: not itself, not other curses. */
    public List<LivingEntity> victims(AABB box) {
        if (master != null)   // a servant's abilities spare its master's side, and do hit other curses
            return level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive() && !friendlyTo(e)
                    && !(e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())));
        return level().getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive() && !(e instanceof CurseEntity) && !Truce.between(this, e));
    }

    public static Vec3 center(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    protected boolean validTarget(LivingEntity t) {
        return t != null && t.isAlive() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    // ---------------------------------------------------------------- boss bar for special grades

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        // A curse loses a body-restricted player it can no longer sense (unless that player just hit it).
        if (master == null && getTarget() instanceof Player p && !com.jacob.jjk.sorcery.HeavenlyBody.visibleToCurse(this, p)
                && (getLastHurtByMob() != p || tickCount - getLastHurtByMobTimestamp() > 100)) {
            setTarget(null);
        }
    }

    // ---------------------------------------------------------------- riding a flying servant

    /** Flying curses can be ridden by their master once released (Cursed Spirit Manipulation). */
    protected boolean rideable() {
        return false;
    }

    /** How fast this curse flies with a rider (blocks a tick, at full forward). */
    protected double rideSpeed() {
        return 0.55;
    }

    /** Server: may this player climb on? (A flying curse, released by them, with nobody on it.) */
    public boolean canBeRiddenBy(Player p) {
        return rideable() && (isVehicle() ? hasPassenger(master) && getPassengers().size() < seats() : master == p);
    }

    /** JJK Additions: how many can ride. The master climbs on first and steers; anyone may take a free seat behind. */
    public int seats() {
        return 1;
    }

    /** JJK Additions: a mount that walks instead of flying. */
    protected boolean groundMount() {
        return false;
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(Player p, net.minecraft.world.InteractionHand hand) {
        if (rideable() && hand == net.minecraft.world.InteractionHand.MAIN_HAND && p.getMainHandItem().isEmpty() && getPassengers().size() < seats() && !hasPassenger(p) && !p.isShiftKeyDown()) {
            if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;   // (the server decides whose it is)
            if (canBeRiddenBy(p)) {
                getNavigation().stop();
                setTarget(null);
                p.startRiding(this);
                return net.minecraft.world.InteractionResult.CONSUME;
            }
        }
        return super.mobInteract(p, hand);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return rideable() && getFirstPassenger() instanceof Player p ? p : super.getControllingPassenger();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return rideable() ? getPassengers().size() < seats() && passenger instanceof Player : super.canAddPassenger(passenger);
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide && master != null && passenger == master) ejectPassengers();   // nobody steers someone else's curse
        if (!level().isClientSide && getPassengers().isEmpty() && rideable() && !groundMount()) setNoGravity(!(getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation));
        if (!level().isClientSide && rideable() && passenger instanceof ServerPlayer sp) {
            sp.fallDistance = 0;
            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 200, 0, false, false));   // (it may have been carrying them high up)
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (rideable() && !groundMount() && getControllingPassenger() instanceof Player p && isControlledByLocalInstance()) {
            setYRot(p.getYRot());
            yRotO = getYRot();
            setXRot(p.getXRot() * 0.5f);
            yBodyRot = yHeadRot = getYRot();
            double fwd = net.minecraft.util.Mth.clamp(p.zza, -0.4f, 1f);
            float yaw = getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
            Vec3 right = new Vec3(-net.minecraft.util.Mth.cos(yaw), 0, -net.minecraft.util.Mth.sin(yaw));
            Vec3 want = p.getLookAngle().scale(fwd * rideSpeed()).add(right.scale(p.xxa * 0.3));
            if (want.lengthSqr() < 0.0025) want = new Vec3(0, Math.sin(tickCount * 0.12) * 0.02, 0);   // hover
            Vec3 v = getDeltaMovement();
            setDeltaMovement(v.add(want.subtract(v).scale(0.18)));
            resetFallDistance();
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            calculateEntityAnimation(true);
            return;
        }
        super.travel(input);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && rideable() && getControllingPassenger() instanceof ServerPlayer rider) {
            rider.fallDistance = 0;
            if (!groundMount()) setNoGravity(true);   // JJK Additions: or the server kicks a hovering rider for flying
            getNavigation().stop();
            setTarget(null);
        }
        if (!level().isClientSide) com.jacob.jjk.domain.CurseDomains.tick(this);
        // boss bar (special grades): kept in sync here rather than in the AI step, so it also works for curses without AI
        if (!level().isClientSide && techniqueSealed() && tickCount % 8 == 0) com.jacob.jjk.fx.Fx.on(this, com.jacob.jjk.fx.FxType.SEALED);
        if (bossBar != null && !level().isClientSide) {
            bossBar.setProgress(getHealth() / getMaxHealth());
            if (tickCount % 10 == 0 && level() instanceof net.minecraft.server.level.ServerLevel sl) {
                for (ServerPlayer p : java.util.List.copyOf(bossBar.getPlayers())) {
                    if (!canPerceive(p) || p.distanceToSqr(this) > 64 * 64 || p.level() != level()) bossBar.removePlayer(p);
                }
                if (isAlive() && master == null) for (ServerPlayer p : sl.players()) if (p.distanceToSqr(this) < 64 * 64 && canPerceive(p)) bossBar.addPlayer(p);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (bossBar != null) bossBar.removeAllPlayers();
    }

    /** Players without cursed energy can't see curses beyond a few blocks, so they don't get the boss bar either. */
    private boolean canPerceive(ServerPlayer p) {
        var d = p.getData(com.jacob.jjk.registry.ModAttachments.SORCERER);
        return d.restriction != com.jacob.jjk.sorcery.Restriction.PHYSICAL || com.jacob.jjk.tool.ToolEvents.wearingGlasses(p)
                || p.distanceToSqr(this) <= com.jacob.jjk.sorcery.HeavenlyBody.SEE_CURSES_RANGE * com.jacob.jjk.sorcery.HeavenlyBody.SEE_CURSES_RANGE;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bossBar != null && master == null && canPerceive(player)) bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bossBar != null) bossBar.removePlayer(player);
    }

    // ---------------------------------------------------------------- death: curses dissolve instead of leaving a body

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level() instanceof ServerLevel sl) {
            if (deathTime == 1) triggerAnim("react", "death");
            if (deathTime == 1) Fx.at(sl, FxType.CURSE_DEATH, center(this), Vec3.ZERO, Math.max(0.6f, getBbHeight() * curseType().renderScale * 0.5f));
            if (deathTime >= 14 && !isRemoved()) remove(RemovalReason.KILLED);
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(1.5);
    }

    /** Client-only hook (set by the client setup): is this curse invisible to the local player? */
    public static java.util.function.Predicate<CurseEntity> clientHidden;
    /** Client-only hook: should this curse glow for the local player (Maki's glasses show cursed energy)? */
    public static java.util.function.Predicate<CurseEntity> clientGlow;

    @Override
    public boolean isCurrentlyGlowing() {
        if (level().isClientSide && clientGlow != null && clientGlow.test(this)) return true;
        return super.isCurrentlyGlowing();
    }

    /** Skips the model, shadow, name and glow entirely for a player who can't perceive curses. */
    @Override
    public boolean shouldRender(double camX, double camY, double camZ) {
        if (level().isClientSide && clientHidden != null && clientHidden.test(this)) return false;
        return super.shouldRender(camX, camY, camZ);
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
        AnimationController<CurseEntity> action = new AnimationController<>(this, "action", 2, state -> PlayState.STOP);
        action.triggerableAnim("attack", RawAnimation.begin().thenPlay("attack"));
        for (String a : abilityAnims()) action.triggerableAnim(a, RawAnimation.begin().thenPlay(a));
        controllers.add(action);
        // reactions on their own controller, so a flinch doesn't cut an attack off (it plays over it)
        AnimationController<CurseEntity> react = new AnimationController<>(this, "react", 1, state -> PlayState.STOP);
        react.triggerableAnim("hurt", RawAnimation.begin().thenPlay("hurt"));
        react.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("death"));
        controllers.add(react);
    }

    /** Play a one-shot animation on every client watching this curse. Server side. */
    public void playAction(String name) {
        if (!level().isClientSide) triggerAnim("action", name);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
