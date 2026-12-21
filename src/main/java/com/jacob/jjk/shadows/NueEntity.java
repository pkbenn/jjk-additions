package com.jacob.jjk.shadows;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Nue: always on the wing. It dives on its summoner's enemies and strikes them with lightning (a short stun),
 * and its summoner can grab hold of it (use it with an empty hand) and be carried, flying where they look.
 */
public class NueEntity extends ShikigamiEntity {
    public static final double RIDE_SPEED = 0.75;
    private int diveCd = 20;

    public NueEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attrs() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.7).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    public Shiki kind() {
        return Shiki.NUE;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected int riseTicks() {
        return 24;
    }

    @Override
    protected software.bernie.geckolib.animation.RawAnimation moveAnimation(boolean moving) {
        if (isVehicle()) return RIDE;
        double dx = getX() - xo, dz = getZ() - zo;
        return dx * dx + dz * dz > 0.01 ? WALK : IDLE;   // flying forward vs hovering
    }

    @Override
    protected boolean flies() {
        return true;
    }

    @Override
    protected double followDistance() {
        return 4;
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(1, new DiveGoal());
    }

    @Override
    public void tick() {
        super.tick();
        setNoGravity(true);
        if (diveCd > 0) diveCd--;
        if (!level().isClientSide && isVehicle()) {
            for (Entity e : getPassengers()) if (e instanceof ServerPlayer rider) {
                rider.fallDistance = 0;
                if (tickCount % 20 == 1) Fx.on(rider, FxType.STANCE_SYNC, AnimIds.NUE_HANG);
            }
            getNavigation().stop();
            setTarget(null);

        }
        if (!level().isClientSide && tickCount % 16 == 0 && random.nextInt(3) == 0) playSound(ModSounds.NUE_WINGS.get(), 0.6f, 0.9f + random.nextFloat() * 0.2f);
    }

    // ---------------------------------------------------------------- the dive

    class DiveGoal extends Goal {
        int phase, t;
        LivingEntity target;

        DiveGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity tg = getTarget();
            return !isVehicle() && diveCd <= 0 && usable(tg) && distanceToSqr(tg) < 24 * 24;
        }

        @Override
        public boolean canContinueToUse() {
            return phase < 3 && usable(target) && !isVehicle();
        }

        @Override
        public void start() {
            target = getTarget();
            phase = 0;
            t = 0;
            playSound(ModSounds.NUE_CRY.get(), 1.2f, 1f);
        }

        @Override
        public void stop() {
            diveCd = 70;
            phase = 0;
        }

        @Override
        public void tick() {
            t++;
            getLookControl().setLookAt(target, 30, 30);
            Vec3 tc = target.position().add(0, target.getBbHeight() * 0.5, 0);
            if (phase == 0) {   // climb over it
                Vec3 above = target.position().add(0, 6, 0);
                Vec3 v = above.subtract(position());
                setDeltaMovement(getDeltaMovement().scale(0.7).add(v.normalize().scale(Math.min(0.6, v.length() * 0.2))));
                if (t > 20 || v.lengthSqr() < 2) {
                    phase = 1;
                    t = 0;
                    playAction("attack");
                }
            } else if (phase == 1) {   // fold the wings and drop on it
                Vec3 v = tc.subtract(position());
                setDeltaMovement(v.normalize().scale(1.15));
                if (v.lengthSqr() < 3.2 || t > 24) strike();
            } else {
                setDeltaMovement(getDeltaMovement().scale(0.8).add(0, 0.12, 0));
                if (t > 10) phase = 3;
            }
            yBodyRot = getYRot();
        }

        void strike() {
            phase = 2;
            t = 0;
            if (!(level() instanceof ServerLevel sl)) return;
            Vec3 c = target.position().add(0, target.getBbHeight() * 0.5, 0);
            Fx.at(sl, FxType.BOLT, c.add(0, 6, 0), new Vec3(0, -6, 0), 2);
            Fx.at(sl, FxType.BOLT, position().add(0, 0.5, 0), c.subtract(position().add(0, 0.5, 0)), 2);
            playSound(ModSounds.NUE_STRIKE.get(), 1.4f, 1f);
            float dmg = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
            if (target.hurt(com.jacob.jjk.sorcery.JjkDamage.technique(NueEntity.this, owner), dmg)) {
                Stun.apply(target, 15, NueEntity.this);
                if (!wild && owner != null) target.setLastHurtByPlayer(owner);
            }
        }
    }

    // ---------------------------------------------------------------- being ridden: the summoner hangs from its talons

    /** The summoner, plus up to two more who grab on (right-click the summoner while they hang from Nue). */
    public static final int MAX_RIDERS = 3;

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (!wild && hand == InteractionHand.MAIN_HAND && p.getMainHandItem().isEmpty() && !p.isPassenger()) {
            if (p == owner && !isVehicle()) {
                if (!level().isClientSide) {
                    getNavigation().stop();
                    p.startRiding(this);
                    playSound(ModSounds.NUE_CRY.get(), 1f, 1.1f);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (p != owner && grabOn(p)) return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(p, hand);
    }

    /** Could this player grab on right now? (The summoner is flying it, and there's room.) */
    public boolean canGrab(Player p, boolean summonerAboard) {
        return !wild && owner != null && summonerAboard && getPassengers().size() < MAX_RIDERS && !p.isPassenger() && p != owner;
    }

    /** Someone else grabs on while the summoner is flying it. */
    public boolean grabOn(Player p) {
        if (!canGrab(p, owner != null && hasPassenger(owner))) return false;
        if (!level().isClientSide) {
            p.startRiding(this, true);
            playSound(ModSounds.NUE_WINGS.get(), 1f, 0.8f);
            if (p instanceof ServerPlayer sp) Fx.on(sp, FxType.STANCE_SYNC, AnimIds.NUE_HANG);
        }
        return true;
    }

    /** Only the summoner steers; anyone else just hangs on. */
    @Override
    public LivingEntity getControllingPassenger() {
        for (Entity e : getPassengers()) if (e instanceof Player p && (owner == null ? e == getFirstPassenger() : p.getUUID().equals(owner.getUUID()))) return p;
        return level().isClientSide && getFirstPassenger() instanceof Player p ? p : null;   // (the client doesn't know the owner: the first one is them)
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < MAX_RIDERS && passenger instanceof Player;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        // a player's attachment point is 0.6 above their feet: this hangs them with their raised hands at the talons.
        // Whoever grabs on after the summoner hangs from a talon to either side, a little lower.
        int i = Math.max(0, getPassengers().indexOf(passenger));
        if (i == 0) return new Vec3(0, -1.15, 0);
        double side = i == 1 ? -0.75 : 0.75;
        return new Vec3(side, -1.4, -0.2).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        // the summoner let go: nobody is flying it, so everyone else lets go too (gently)
        if (!level().isClientSide && owner != null && passenger.getUUID().equals(owner.getUUID())) ejectPassengers();
        if (!level().isClientSide && passenger instanceof ServerPlayer sp) {
            Fx.on(sp, FxType.CAST_ANIM, -1);
            sp.fallDistance = 0;
            sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false));   // let go gently
        }
    }

    @Override
    public void travel(Vec3 input) {
        if (getControllingPassenger() instanceof Player p && isControlledByLocalInstance()) {
            setYRot(p.getYRot());
            yRotO = getYRot();
            setXRot(p.getXRot() * 0.5f);
            yBodyRot = yHeadRot = getYRot();
            Vec3 look = p.getLookAngle();
            double fwd = Mth.clamp(p.zza, -0.4f, 1f);
            float yaw = getYRot() * Mth.DEG_TO_RAD;
            Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            double load = 1 - 0.15 * (getPassengers().size() - 1);   // slower with more hanging on
            Vec3 want = look.scale(fwd * RIDE_SPEED * load).add(right.scale(p.xxa * 0.35));
            if (want.lengthSqr() < 0.0025) want = new Vec3(0, Math.sin(tickCount * 0.12) * 0.02, 0);   // hover in place
            Vec3 v = getDeltaMovement();
            Vec3 d = v.add(want.subtract(v).scale(0.15));
            // The rider hangs below, outside Nue's own hitbox, so collide their body with the world too:
            // nothing that would push them into the ground or a wall goes through.
            for (Entity e : getPassengers()) {   // every rider's body, not just the one steering
                AABB rb = e.getBoundingBox();
                if (blocked(e, rb)) {
                    d = new Vec3(d.x * 0.5, 0.2, d.z * 0.5);   // already wedged in: climb out
                    break;
                }
                if (blocked(e, rb.move(d))) {
                    double dx = d.x, dy = d.y, dz = d.z;
                    if (dy < 0 && blocked(e, rb.move(0, dy, 0))) dy = 0;
                    if (blocked(e, rb.move(dx, dy, 0))) dx = 0;
                    if (blocked(e, rb.move(dx, dy, dz))) dz = 0;
                    d = new Vec3(dx, dy, dz);
                }
            }
            setDeltaMovement(d);
            move(MoverType.SELF, getDeltaMovement());
            calculateEntityAnimation(true);
            return;
        }
        super.travel(input);
    }

    private boolean blocked(Entity p, AABB box) {
        return level().getBlockCollisions(p, box.deflate(0.02)).iterator().hasNext();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.NUE_CRY.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModSounds.NUE_CRY.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 300;
    }

    @Override
    public boolean onClimbable() {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos) {}
}
