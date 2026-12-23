package com.jacob.jjk.puppet;

import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.innate.PuppetManipulation;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The Special Grade puppeteer's giant mech: about seven blocks of armour around a cursed-energy core, with an open
 * cockpit on top where the pilot sits. The pilot drives it (WASD) and their technique keys become its weapons:
 * R Stomp, G Hammer Fist, V Main Cannon, B Eject. While inside, nothing touches the pilot: every hit lands on the mech.
 * It drinks the pilot's cursed energy while it runs; out of energy, or ejected, it sags to one knee and comes apart.
 * Wrecked, it throws the pilot clear. Never saved with the world.
 */
public class MechEntity extends PathfinderMob implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation ASSEMBLE = RawAnimation.begin().thenPlay("assemble");
    private static final RawAnimation SHUTDOWN = RawAnimation.begin().thenPlayAndHold("shutdown");

    private static final EntityDataAccessor<Optional<UUID>> PILOT = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> BORN = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CHARGE = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    /** Weapon cooldowns in ticks (synced for the pilot's HUD): stomp, punch, cannon. */
    private static final EntityDataAccessor<Integer> CD_STOMP = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CD_PUNCH = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CD_CANNON = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);

    public static final int ASSEMBLE_TICKS = 40, SHUTDOWN_TICKS = 30;
    public static final int ACTIVE = 0, ENDING = 1;
    public static final int STOMP_CD = 120, PUNCH_CD = 30, CANNON_CD = 200;

    public static int cannonCharge() {
        return com.jacob.jjk.config.CurseNumbers.ticks("charge.mechCannonSeconds");
    }

    /** More than a Special Grade restricted puppeteer regenerates (18/s), so a full reserve runs it for a few minutes. */
    public static final float UPKEEP_PER_SECOND = 22f, CANNON_COST = 40;
    public static final double CANNON_RANGE = 64, STOMP_RADIUS = 6;
    /** How high the pilot sits, in blocks above the mech's feet. */
    public static final double SEAT_Y = 5.15;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private ServerPlayer pilot;
    private int endTicks = -1;
    private boolean wrecked;
    private int stepTick;

    public MechEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 0;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attrs() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.ARMOR, 14).add(Attributes.ARMOR_TOUGHNESS, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.STEP_HEIGHT, 1.6)
                .add(Attributes.SAFE_FALL_DISTANCE, 40).add(Attributes.FOLLOW_RANGE, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(PILOT, Optional.empty());
        b.define(BORN, Integer.MIN_VALUE / 2);
        b.define(STATE, ACTIVE);
        b.define(CHARGE, 0);
        b.define(CD_STOMP, 0);
        b.define(CD_PUNCH, 0);
        b.define(CD_CANNON, 0);
    }

    /** Assembled for this pilot: they climb straight in. */
    public void bind(ServerPlayer p) {
        pilot = p;
        entityData.set(PILOT, Optional.of(p.getUUID()));
        entityData.set(BORN, (int) level().getGameTime());
        setYRot(p.getYRot());
        yBodyRot = yHeadRot = p.getYRot();
        p.startRiding(this, true);
    }

    public UUID pilotId() {
        return entityData.get(PILOT).orElse(null);
    }

    public ServerPlayer pilot() {
        return pilot;
    }

    /** 0 to 1 through the assembly (for the cockpit's boot-up screen). */
    public float bootProgress(float partialTick) {
        return Mth.clamp((level().getGameTime() + partialTick - entityData.get(BORN)) / ASSEMBLE_TICKS, 0f, 1f);
    }

    public boolean assembling() {
        return level().getGameTime() - entityData.get(BORN) < ASSEMBLE_TICKS;
    }

    public boolean ending() {
        return entityData.get(STATE) == ENDING;
    }

    /** Ticks left on the Main Cannon's charge (0 when not charging). */
    public int charge() {
        return entityData.get(CHARGE);
    }

    public int cooldown(int slot) {
        return entityData.get(slot == 0 ? CD_STOMP : slot == 1 ? CD_PUNCH : CD_CANNON);
    }

    private void setCooldown(int slot, int t) {
        entityData.set(slot == 0 ? CD_STOMP : slot == 1 ? CD_PUNCH : CD_CANNON, t);
    }

    private int grade() {
        return pilot != null ? Sorcery.data(pilot).grade() : Grades.SPECIAL;
    }

    // ---------------------------------------------------------------- riding

    @Override
    public LivingEntity getControllingPassenger() {
        return !ending() && getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    protected void tickRidden(Player p, Vec3 input) {
        super.tickRidden(p, input);
        float turn = Mth.wrapDegrees(p.getYRot() - getYRot());
        setYRot(getYRot() + Mth.clamp(turn, -9f, 9f));   // a heavy machine turns, it doesn't spin
        setXRot(0);
        yRotO = getYRot();
        yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player p, Vec3 input) {
        if (assembling() || entityData.get(CHARGE) > 0) return Vec3.ZERO;
        float side = p.xxa * 0.4f, fwd = p.zza;
        if (fwd < 0) fwd *= 0.4f;
        return new Vec3(side, 0, fwd);
    }

    @Override
    protected float getRiddenSpeed(Player p) {
        return (float) (getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.42);   // about 5 blocks a second: heavy, but faster than walking
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity e, EntityDimensions dims, float partialTick) {
        return new Vec3(0, SEAT_Y, 0.15).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    protected boolean canAddPassenger(Entity e) {
        return getPassengers().isEmpty() && e instanceof Player && !ending() && e.getUUID().equals(pilotId());
    }

    @Override
    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (!level().isClientSide && !ending() && e == pilot) end(false);   // climbing out shuts it down
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = Vec3.directionFromRotation(0, getYRot() + 90).scale(2.6);
        return position().add(side);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float dist, float mult, DamageSource src) {
        return false;
    }

    // ---------------------------------------------------------------- damage

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (ending()) return false;
        Entity by = source.getEntity();
        if (!level().isClientSide && by != null) {
            UUID p = pilotId();
            if (p != null && (by.getUUID().equals(p) || by instanceof PuppetEntity pu && p.equals(pu.ownerId()))) return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        // wrecked: no death topple, it breaks apart and throws its pilot clear
        if (level() instanceof ServerLevel sl && !ending()) {
            wrecked = true;
            Fx.at(sl, FxType.MECH_WRECK, position().add(0, 3, 0), Vec3.ZERO, 1);
            sl.playSound(null, getX(), getY() + 3, getZ(), ModSounds.MECH_WRECK.get(), SoundSource.PLAYERS, 3f, 1f);
            ServerPlayer p = pilot;
            end(true);
            if (p != null) {
                p.setDeltaMovement(Vec3.directionFromRotation(0, getYRot() + 180).scale(0.8).add(0, 0.9, 0));
                p.hurtMarked = true;
                Sorcery.bar(p, "Your mech was wrecked", ChatFormatting.RED);
            }
        }
        setHealth(1f);   // it doesn't "die": end() takes it away
    }

    // ---------------------------------------------------------------- tick

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        for (int s = 0; s < 3; s++) if (cooldown(s) > 0) setCooldown(s, cooldown(s) - 1);
        if (entityData.get(CHARGE) > 0) entityData.set(CHARGE, entityData.get(CHARGE) - 1);
        if (ending()) {
            if (++endTicks >= SHUTDOWN_TICKS) {
                Fx.at(sl, FxType.MECH_ASSEMBLE, position(), Vec3.ZERO, -1);
                discard();
            }
            return;
        }
        if (pilot == null || pilot.isRemoved() || !pilot.isAlive() || (!assembling() && pilot.getVehicle() != this)) {
            end(false);
            return;
        }
        if (!assembling()) {   // it runs on its pilot's cursed energy, faster than they can make it
            SorcererData d = Sorcery.data(pilot);
            if (d.energy < UPKEEP_PER_SECOND / 20f) {
                Sorcery.bar(pilot, "Out of cursed energy: the mech powers down", ChatFormatting.BLUE);
                end(false);
                return;
            }
            d.energy -= UPKEEP_PER_SECOND / 20f;
        }
        // footfalls: heavy, felt
        double moved = getDeltaMovement().horizontalDistanceSqr();
        if (moved > 0.003 && ++stepTick >= 14) {
            stepTick = 0;
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.MECH_STEP.get(), SoundSource.PLAYERS, 1.6f, 0.85f + random.nextFloat() * 0.2f);
            Fx.at(sl, FxType.MECH_STEP, position(), Vec3.ZERO, 1);
        }
    }

    /** Ejected, out of power, or wrecked: the pilot is let out, it sags to one knee and comes apart. */
    public void end(boolean wreck) {
        if (ending()) return;
        entityData.set(STATE, ENDING);
        endTicks = 0;
        ServerPlayer p = pilot;
        if (p != null) {
            if (p.getVehicle() == this) p.stopRiding();
            PuppetManipulation.onMechEnded(p, this, wreck || wrecked);
        }
        if (level() instanceof ServerLevel sl && !(wreck || wrecked))
            sl.playSound(null, getX(), getY() + 3, getZ(), ModSounds.MECH_SHUTDOWN.get(), SoundSource.PLAYERS, 2f, 1f);
    }

    // ---------------------------------------------------------------- weapons: R stomp, G punch, V cannon, B eject

    public void pilotKey(ServerPlayer p, int id) {
        if (p != pilot || ending()) return;
        if (assembling()) {
            Sorcery.bar(p, "Still assembling", ChatFormatting.GRAY);
            return;
        }
        if (entityData.get(CHARGE) > 0) return;
        switch (id) {
            case 0 -> { if (ready(p, 0, "Stomp")) stomp(); }
            case 1 -> { if (ready(p, 1, "Hammer Fist")) punch(); }
            case 2 -> {
                if (!ready(p, 2, "Main Cannon")) return;
                SorcererData d = Sorcery.data(p);
                if (d.energy < CANNON_COST) {
                    Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
                    setCooldown(2, 0);
                    return;
                }
                d.energy -= CANNON_COST;
                cannon();
            }
            case 3 -> end(false);
            default -> {}
        }
    }

    private boolean ready(ServerPlayer p, int slot, String name) {
        if (cooldown(slot) > 0) {
            Sorcery.bar(p, String.format("%s ready in %.1fs", name, cooldown(slot) / 20f), ChatFormatting.GRAY);
            return false;
        }
        setCooldown(slot, slot == 0 ? STOMP_CD : slot == 1 ? PUNCH_CD : CANNON_CD);
        return true;
    }

    private Vec3 forward() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    boolean hittable(LivingEntity e) {
        return e != this && e != pilot && e.isAlive() && !(e instanceof PuppetEntity pu && pu.friendly(this))
                && !(e instanceof Player pl && (pl.isCreative() || pl.isSpectator()));
    }

    private void strike(LivingEntity e, DamageSource src, float dmg, Vec3 push) {
        if (e.hurt(src, dmg)) {
            if (pilot != null) e.setLastHurtByPlayer(pilot);
            e.setDeltaMovement(e.getDeltaMovement().add(push));
            e.hurtMarked = true;
        }
    }

    /** G: the piston fist, driven into whatever is in front. */
    void punch() {
        ServerLevel sl = (ServerLevel) level();
        triggerAnim("action", "punch");
        sl.playSound(null, getX(), getY() + 4, getZ(), ModSounds.MECH_PUNCH.get(), SoundSource.PLAYERS, 2.2f, 1f);
        CurseTasks.later(sl, 9, () -> {
            if (ending()) return;
            Vec3 f = forward();
            Vec3 at = position().add(f.scale(4.4)).add(0, 3.2, 0);
            float dmg = 30 * Grades.power(grade());
            DamageSource src = JjkDamage.tag(damageSources().mobAttack(this));
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(3.0, 3.2, 3.0), this::hittable))
                strike(e, src, dmg, f.scale(2.0).add(0, 0.6, 0));
            Fx.at(sl, FxType.MECH_PUNCH, at, f, 1);
            com.jacob.jjk.domain.Domains.impact(sl, at, 3, dmg, pilot);
        });
    }

    /** R: a leg lifted high and brought down: a shockwave that throws everything near off its feet. */
    void stomp() {
        ServerLevel sl = (ServerLevel) level();
        triggerAnim("action", "stomp");
        CurseTasks.later(sl, 11, () -> {
            if (ending()) return;
            Vec3 c = position();
            float dmg = 18 * Grades.power(grade());
            DamageSource src = JjkDamage.tag(damageSources().mobAttack(this));
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(STOMP_RADIUS, 2, STOMP_RADIUS),
                    e -> hittable(e) && e.position().distanceTo(c) <= STOMP_RADIUS + 1)) {
                Vec3 out = e.position().subtract(c).multiply(1, 0, 1);
                out = out.lengthSqr() < 1e-4 ? forward() : out.normalize();
                strike(e, src, dmg, out.scale(1.1).add(0, 0.9, 0));
            }
            Fx.at(sl, FxType.MECH_STOMP, c, Vec3.ZERO, (float) STOMP_RADIUS);
            com.jacob.jjk.world.Terrain.groundCrater(sl, c, STOMP_RADIUS * 0.7, 1.0, this, com.jacob.jjk.world.Terrain.SOFT);
            sl.playSound(null, c.x, c.y, c.z, ModSounds.MECH_STOMP.get(), SoundSource.PLAYERS, 3f, 1f);
            com.jacob.jjk.domain.Domains.impact(sl, c.add(0, 1, 0), STOMP_RADIUS, dmg, pilot);
        });
    }

    /** V: the arm cannon. It plants its feet and charges, then fires a beam where the pilot is looking. */
    void cannon() {
        ServerLevel sl = (ServerLevel) level();
        triggerAnim("action", "cannon");
        entityData.set(CHARGE, cannonCharge() + 6);
        Fx.on(this, FxType.CANNON_CHARGE, cannonCharge() + 100);   // +100 marks it as the mech's charge (bigger, at the muzzle)
        sl.playSound(null, getX(), getY() + 4, getZ(), ModSounds.CANNON_CHARGE.get(), SoundSource.PLAYERS, 2.5f, 0.7f);
        CurseTasks.later(sl, cannonCharge(), () -> {
            if (ending() || pilot == null) return;
            Vec3 look = pilot.getLookAngle();
            Vec3 muzzle = muzzle();
            Vec3 hit = fireBeam(sl, this, pilot, muzzle, look, CANNON_RANGE, 2.0, 50 * Grades.power(grade()), 3.5, true);
            if (hit.distanceTo(muzzle) < CANNON_RANGE - 0.5) com.jacob.jjk.world.Terrain.crater(sl, hit, 3.0, 2.2, this, com.jacob.jjk.world.Terrain.STONE);
            sl.playSound(null, muzzle.x, muzzle.y, muzzle.z, ModSounds.MECH_CANNON.get(), SoundSource.PLAYERS, 4f, 1f);
        });
    }

    /** Where the cannon's muzzle is: the left forearm, levelled. */
    public Vec3 muzzle() {
        Vec3 f = forward();
        Vec3 left = Vec3.directionFromRotation(0, getYRot() - 90);
        return position().add(0, 4.7, 0).add(left.scale(1.6)).add(f.scale(4.8));
    }

    /**
     * A cursed-energy beam from `from` along `dir`: stops at the first wall, hurts everything within `radius` of the
     * line, and (if `blast` > 0) bursts where it ends. Shared by the puppeteer's cannon, the puppets and the mech.
     * Returns where it ended.
     */
    public static Vec3 fireBeam(ServerLevel sl, Entity direct, ServerPlayer by, Vec3 from, Vec3 dir, double range, double radius, float dmg,
                                double blast, boolean big) {
        Vec3 d = dir.normalize();
        Vec3 to = from.add(d.scale(range));
        var hit = sl.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, direct));
        if (hit.getType() != HitResult.Type.MISS) to = hit.getLocation();
        double len = from.distanceTo(to);
        DamageSource src = JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(direct, by != null ? by : direct));
        Set<Integer> done = new HashSet<>();
        AABB box = new AABB(from, to).inflate(radius + 1);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && e != direct && e != by)) {
            if (direct instanceof MechEntity m && !m.hittable(e)) continue;
            if (e instanceof PuppetEntity pu && by != null && by.getUUID().equals(pu.ownerId())) continue;
            if (e instanceof MechEntity me && by != null && by.getUUID().equals(me.pilotId())) continue;
            if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            double t = Mth.clamp(c.subtract(from).dot(d), 0, len);
            if (c.distanceTo(from.add(d.scale(t))) > radius + e.getBbWidth() * 0.5) continue;
            if (!done.add(e.getId())) continue;
            if (e.hurt(src, dmg) && by != null) e.setLastHurtByPlayer(by);
            e.setDeltaMovement(e.getDeltaMovement().add(d.scale(big ? 1.4 : 0.5)).add(0, 0.3, 0));
            e.hurtMarked = true;
        }
        if (blast > 0) {
            final Vec3 end = to;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(end, end).inflate(blast),
                    e -> e.isAlive() && e != direct && e != by && !done.contains(e.getId()) && e.position().distanceTo(end) <= blast + 1)) {
                if (direct instanceof MechEntity m && !m.hittable(e)) continue;
                if (e instanceof PuppetEntity pu && by != null && by.getUUID().equals(pu.ownerId())) continue;
                if (e instanceof Player pl && (pl.isCreative() || pl.isSpectator())) continue;
                if (e.hurt(src, dmg * 0.5f) && by != null) e.setLastHurtByPlayer(by);
            }
            com.jacob.jjk.domain.Domains.impact(sl, to, blast, dmg, by);
        }
        Fx.at(sl, FxType.CANNON_BEAM, from, d, (float) len + (big ? 1000 : 0));   // +1000: the mech's big beam
        return to;
    }

    // ---------------------------------------------------------------- lifecycle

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
    public boolean isPersistenceRequired() {
        return true;
    }

    // ---------------------------------------------------------------- GeckoLib

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 5, state -> {
            if (ending()) return state.setAndContinue(SHUTDOWN);
            if (assembling()) {
                state.getController().transitionLength(0);
                return state.setAndContinue(ASSEMBLE);
            }
            state.getController().transitionLength(5);
            double dx = getX() - xo, dz = getZ() - zo;
            return state.setAndContinue(dx * dx + dz * dz > 0.0008 ? WALK : IDLE);
        }));
        AnimationController<MechEntity> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        action.triggerableAnim("punch", RawAnimation.begin().thenPlay("punch"));
        action.triggerableAnim("cannon", RawAnimation.begin().thenPlay("cannon"));
        action.triggerableAnim("stomp", RawAnimation.begin().thenPlay("stomp"));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
