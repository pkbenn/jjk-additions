package com.jacob.jjk.curse;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 2, in a drowned's body: in the water it takes hold of you and drags you down. Hurt it a little and it lets go. */
public class UndertowEntity extends CursedMob {
    private int cool;
    private float taken;

    public UndertowEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPathfindingMalus(PathType.WATER, 0);
    }

    @Override
    public CurseType curseType() {
        return CurseType.UNDERTOW;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(300, 18, 0.25, 2, 24);
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {   // (everyone else's goals, but it doesn't float)
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, CurseEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, t -> com.jacob.jjk.sorcery.HeavenlyBody.visibleToCurse(this, t)));
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Swims at whoever it's after. A sprinting swimmer is faster. */
    @Override
    public void travel(Vec3 input) {
        LivingEntity t = getTarget();
        if (level().isClientSide || !isInWater() || isSealed() || !validTarget(t)) {
            super.travel(input);
            return;
        }
        ServerPlayer held = Snares.holding(this);
        Vec3 to = (held != null ? held.position().add(0, -1.2, 0) : t.position()).subtract(position());
        Vec3 v = getDeltaMovement();
        if (held != null) v = to.scale(0.4);
        else if (to.length() > 1.2) v = v.add(to.normalize().scale(0.015));
        if (!t.isInWater() && held == null) v = v.add(0, horizontalCollision ? 0.05 : 0, 0);   // up the bank after them
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        setDeltaMovement(getDeltaMovement().scale(0.9));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (cool > 0) cool--;
        ServerPlayer held = Snares.holding(this);
        if (held != null) drag(held);
        else if (cool == 0 && !isSealed() && validTarget(getTarget()) && getTarget().isInWater() && isInWater() && distanceToSqr(getTarget()) < 6.25 && hasLineOfSight(getTarget())) grab(getTarget());
    }

    public boolean grab(LivingEntity t) {
        cool = 20;
        if (!Snares.hold(this, t, "The Undertow has you! Hurt it to get loose", seconds("grabSeconds"), false, false, 0, this::letGo, this::letGo)) return false;
        taken = 0;
        playSound(SoundEvents.DROWNED_HURT_WATER, 1.5f, 0.5f);
        return true;
    }

    private void letGo() {
        cool = seconds("grabCooldown");
    }

    private void drag(ServerPlayer p) {
        if (!p.isInWater()) return;   // (nothing to drag them down into)
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x * 0.5, -n("dragSpeed"), v.z * 0.5);
        p.hurtMarked = true;
        if (tickCount % 4 == 0) sl().sendParticles(ParticleTypes.BUBBLE, p.getX(), p.getY(), p.getZ(), 6, 0.3, 0.5, 0.3, 0.05);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        ServerPlayer held = Snares.holding(this);
        if (held != null && (taken += before - getHealth()) >= n("breakDamage")) Snares.release(held);
        return hurt;
    }

    @Override
    protected SoundEvent calmSound() {
        return isInWater() ? SoundEvents.DROWNED_AMBIENT_WATER : SoundEvents.DROWNED_AMBIENT;
    }
}
