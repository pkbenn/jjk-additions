package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.sorcery.JjkDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * JJK Additions: what the Phase 7 curses share. A list of telegraphed skills picked by range and cooldown, optional
 * flight, body hitboxes for the big ones, and two promises: none of them ever breaks, places or lights a block (but for the Calamity Beast: leaves and crops), and
 * their techniques only hurt players, whatever fights for players, and whatever they're already fighting, so nobody's
 * villagers or animals die to a stray stomp.
 */
public abstract class SkilledCurse extends CurseEntity {
    /** land runs when the wind-up is over, if the target is still there. */
    protected record Skill(String anim, int windup, int cooldown, double min, double max, Supplier<SoundEvent> sound, Consumer<LivingEntity> land) {}

    private List<Skill> skills;
    private int[] cool;
    private Vec3 aim = Vec3.ZERO;
    private Skill winding;
    private int wind, gap = 20;
    private final CursePart[] parts;

    protected SkilledCurse(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        if (flies()) {
            moveControl = new FlyingMoveControl(this, 20, true);
            setNoGravity(true);
        }
        parts = makeParts();
        if (parts.length > 0) setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);   // a block of ids, the same way the Ender Dragon does it
    }

    protected abstract List<Skill> skills();

    private List<Skill> list() {
        if (skills == null) {
            skills = skills();
            cool = new int[skills.size()];
            for (int i = 0; i < cool.length; i++) cool[i] = 20 + random.nextInt(40);
        }
        return skills;
    }

    @Override
    protected List<String> abilityAnims() {
        return new ArrayList<>(list().stream().map(Skill::anim).distinct().toList());
    }

    /** One of this curse's own config numbers. */
    protected double n(String key) {
        return CurseNumbers.get(curseType().id + "." + key);
    }

    protected int seconds(String key) {
        return (int) Math.round(n(key) * 20);
    }

    /** Listed health is what players see: the difficulty multiplier doubles the base again. Same for damage. */
    protected static AttributeSupplier.Builder attrs(double health, double damage, double speed, double armor, double range) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health / 2)
                .add(Attributes.ATTACK_DAMAGE, damage / 2)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FLYING_SPEED, speed * 1.7)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.FOLLOW_RANGE, range)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    // ---------------------------------------------------------------- flight

    protected boolean flies() {
        return false;
    }

    /** How far off a flying curse keeps between swoops, and how high. */
    protected double hoverDistance() {
        return 5;
    }

    protected double hoverHeight() {
        return 2.5;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (!flies()) return super.createNavigation(level);
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return !flies() && super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (!flies()) super.checkFallDamage(y, onGround, state, pos);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        if (flies()) {
            goalSelector.addGoal(3, new Swoop());
            goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        } else {
            goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
            goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
        }
    }

    /** Circles its target, and every few seconds comes in close enough to hit (and to be hit). */
    class Swoop extends Goal {
        Swoop() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return validTarget(getTarget()) && !busy();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30, 30);
            boolean in = tickCount % 100 >= 40;   // three seconds in every five within reach
            if (in && tickCount % 20 == 0 && getBoundingBox().inflate(1.2).intersects(t.getBoundingBox())) doHurtTarget(t);
            if (tickCount % 5 != 0) return;
            double a = tickCount * 0.03 + getId();
            Vec3 want = in ? t.position().add(0, t.getBbHeight() * 0.4, 0) : t.position().add(Math.cos(a) * hoverDistance(), hoverHeight(), Math.sin(a) * hoverDistance());
            getMoveControl().setWantedPosition(want.x, want.y, want.z, in ? 1.4 : 1.0);
        }
    }

    // ---------------------------------------------------------------- body hitboxes

    /** Built once, in the constructor. */
    protected CursePart[] makeParts() {
        return new CursePart[0];
    }

    protected CursePart part(double width, double height, double side, double up, double forward) {
        return new CursePart(this, (float) width, (float) height, side, up, forward);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) for (int i = 0; i < parts.length; i++) parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() {
        return parts != null && parts.length > 0;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        for (CursePart p : parts) {
            Vec3 at = local(p.side, p.up, p.forward);
            Vec3 old = p.position();
            p.setPos(at.x, at.y, at.z);
            p.xo = p.xOld = old.x;
            p.yo = p.yOld = old.y;
            p.zo = p.zOld = old.z;
        }
    }

    /** A point on the body: to its left, up, and ahead of its feet. */
    public Vec3 local(double side, double up, double forward) {
        return position().add(new Vec3(side, up, forward).yRot(-yBodyRot * Mth.DEG_TO_RAD));
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB b = super.getBoundingBoxForCulling();
        if (parts != null) for (CursePart p : parts) b = b.minmax(p.getBoundingBox());
        return b.inflate(1);
    }

    // ---------------------------------------------------------------- riders and captives

    /** Where rider i sits: left, up, ahead. A captive sits in seat 0 too unless holdSpot says otherwise. */
    protected Vec3 seat(int i) {
        return new Vec3(0, getBbHeight() * 0.9 + 0.35, 0.4 - i * 1.1);
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        return seat(Math.max(0, getPassengers().indexOf(passenger))).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return !Snares.held(target) && super.doHurtTarget(target);   // whoever is held only takes what the hold does
    }

    // ---------------------------------------------------------------- skills

    /** Mid-move (airborne, underground, holding someone): no new skills. */
    protected boolean busy() {
        return Snares.holding(this) != null;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity t = getTarget();
        List<Skill> all = list();
        for (int i = 0; i < cool.length; i++) if (cool[i] > 0) cool[i]--;
        if (winding != null) {
            Skill s = winding;
            if (validTarget(t)) getLookControl().setLookAt(t, 30, 30);
            if (wind == 8 && t != null) aim = t.position();
            windUp(s.anim, t, wind);
            if (--wind <= 0) {
                winding = null;
                if (validTarget(t) && t.level() == level()) s.land.accept(t);
            }
            return;
        }
        if (gap > 0) gap--;
        if (gap > 0 || busy() || !validTarget(t) || isVehicle()) return;
        double d = distanceTo(t);
        int from = all.isEmpty() ? 0 : random.nextInt(all.size());
        for (int k = 0; k < all.size(); k++) {
            int i = (from + k) % all.size();
            Skill s = all.get(i);
            if (cool[i] > 0 || d < s.min || d > s.max || !ready(s.anim, t) || !hasLineOfSight(t)) continue;
            cool[i] = (int) ((s.cooldown + random.nextInt(Math.max(1, s.cooldown / 4))) * pace());
            begin(s, t);
            return;
        }
    }

    private void begin(Skill s, LivingEntity t) {
        winding = s;
        wind = s.windup;
        gap = 25;
        playAction(s.anim);
        telegraph(t, s.windup);
        started(s.anim, t);
        if (s.sound != null) playSound(s.sound.get(), 1.3f, getVoicePitch());
    }

    /** Multiplies every cooldown (below 1 = faster). */
    protected double pace() {
        return 1;
    }

    /** Extra conditions on a skill. */
    protected boolean ready(String anim, LivingEntity t) {
        return true;
    }

    /** The wind-up begins (pick the marked spot here) and every tick of it (draw the warning here). */
    protected void started(String anim, LivingEntity t) {}

    protected void windUp(String anim, LivingEntity t, int left) {}

    /** Test hook: land a skill on someone right now, and start no other for ten seconds. */
    public void use(String anim, LivingEntity t) {
        winding = null;
        gap = 200;
        for (Skill s : list()) if (s.anim.equals(anim)) {
            started(anim, t);
            s.land.accept(t);
            return;
        }
        throw new IllegalArgumentException(anim);
    }

    public List<String> skillNames() {
        return abilityAnims();
    }

    @Override
    protected void onSealed() {
        winding = null;
    }

    // ---------------------------------------------------------------- hitting

    @Override
    public List<LivingEntity> victims(AABB box) {
        List<LivingEntity> v = super.victims(box);
        if (isServant()) return v;
        v.removeIf(e -> Snares.held(e) || e != getTarget() && !(e instanceof Player p ? validTarget(p) : fightsForAPlayer(e)));
        return v;
    }

    static boolean fightsForAPlayer(LivingEntity e) {
        return e instanceof CurseEntity c && c.isServant() || e instanceof com.jacob.jjk.shadows.ShikigamiEntity
                || e instanceof com.jacob.jjk.puppet.PuppetEntity || e instanceof com.jacob.jjk.puppet.MechEntity;
    }

    protected boolean hit(LivingEntity e, double base) {
        return e.hurt(JjkDamage.technique(this, this), (float) base);
    }

    /** Thrown at where they were 0.4 s ago: whoever keeps moving sidesteps it. */
    protected boolean sidestepped(LivingEntity t) {
        return aim != Vec3.ZERO && t.position().distanceTo(aim) > 1.6;
    }

    protected Vec3 aimed(LivingEntity t) {
        return aim == Vec3.ZERO ? t.position() : aim;
    }

    protected void hitRound(Vec3 at, double radius, double height, double damage, double lift) {
        for (LivingEntity e : victims(new AABB(at, at).inflate(radius, height, radius))) {
            double dx = e.getX() - at.x, dz = e.getZ() - at.z;
            if (dx * dx + dz * dz > (radius + 0.4) * (radius + 0.4)) continue;
            hit(e, damage);
            if (lift > 0) push(e, new Vec3(0, lift, 0));
        }
    }

    static void push(LivingEntity e, Vec3 v) {
        e.setDeltaMovement(e.getDeltaMovement().add(v));
        e.hurtMarked = true;
    }

    protected ServerLevel sl() {
        return (ServerLevel) level();
    }

    /** A ring on the ground: get out of it. */
    protected void ring(Vec3 at, double radius, ParticleOptions p) {
        int k = (int) Math.max(12, radius * 8);
        for (int i = 0; i < k; i++) {
            double a = i * Math.PI * 2 / k;
            sl().sendParticles(p, at.x + Math.cos(a) * radius, at.y + 0.15, at.z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** Dust thrown up by whatever is underfoot. The blocks themselves are never touched. */
    protected void dust(Vec3 at, double spread, int count) {
        BlockPos below = BlockPos.containing(at.x, at.y - 0.2, at.z);
        BlockState s = level().getBlockState(below);
        if (s.isAir()) sl().sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.2, at.z, count / 2, spread, 0.1, spread, 0.02);
        else sl().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), at.x, at.y + 0.2, at.z, count, spread, 0.2, spread, 0.15);
    }

    protected void line(Vec3 from, Vec3 to, ParticleOptions p, double step) {
        Vec3 d = to.subtract(from);
        int k = (int) (d.length() / step) + 1;
        for (int i = 0; i <= k; i++) {
            Vec3 q = from.add(d.scale(i / (double) k));
            sl().sendParticles(p, q.x, q.y, q.z, 1, 0.03, 0.03, 0.03, 0);
        }
    }

    /** The floor under a point, down to 24 blocks; the point itself if there's nothing there. */
    protected Vec3 floor(Vec3 at) {
        BlockPos.MutableBlockPos p = BlockPos.containing(at).mutable();
        for (int i = 0; i < 24; i++, p.move(0, -1, 0)) {
            var shape = level().getBlockState(p).getCollisionShape(level(), p);
            if (!shape.isEmpty()) return new Vec3(at.x, p.getY() + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
        }
        return at;
    }

    /** Move somewhere at once, if its body fits there. */
    protected boolean jumpTo(Vec3 at) {
        if (!level().noCollision(this, getBoundingBox().move(at.subtract(position())).deflate(0.05))) return false;
        teleportTo(at.x, at.y, at.z);
        return true;
    }

    /** Swing from wherever its body is: hits anyone near a point, once. */
    protected boolean near(LivingEntity t, double range) {
        return getBoundingBox().inflate(range).intersects(t.getBoundingBox());
    }
}
