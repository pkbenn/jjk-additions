package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** JJK Additions: a hostile person who uses cursed energy. Fights with the curses' telegraphed skills, but looks and sounds human. */
public abstract class HumanSorcerer extends SkilledCurse {
    private static final EntityDataAccessor<Boolean> CASTING = SynchedEntityData.defineId(HumanSorcerer.class, EntityDataSerializers.BOOLEAN);
    private int castFor;

    protected HumanSorcerer(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    /** The name of its texture under textures/entity/sorcerer. */
    protected abstract String look();

    public ResourceLocation skin() {
        return JJKMod.id("textures/entity/sorcerer/" + look() + ".png");
    }

    /** Arms up: a technique is on its way. */
    public boolean casting() {
        return entityData.get(CASTING);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(CASTING, false);
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        castFor = 6;
        entityData.set(CASTING, true);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (castFor > 0 && --castFor == 0) entityData.set(CASTING, false);
    }

    protected Vec3 muzzle() {
        return local(0, 1.4, 0.8);
    }

    /** Where a beam stops: the first wall, or its range. */
    protected Vec3 end(Vec3 from, Vec3 dir, double range) {
        Vec3 to = from.add(dir.normalize().scale(range));
        var hit = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    /** A cannon shot: stops at walls, never marks them, and only hurts what a curse's techniques may. */
    protected void beam(Vec3 dir, double range, double radius, double damage, float width) {
        if (dir.lengthSqr() < 1.0E-4) return;
        Vec3 from = muzzle(), to = end(from, dir, range);
        Fx.at(sl(), FxType.GRANITE_BEAM, from, to.subtract(from), width);
        sl().playSound(null, getX(), getY(), getZ(), ModSounds.CANNON_FIRE.get(), SoundSource.HOSTILE, 1f + width * 2, 1.4f - width * 0.6f);
        for (LivingEntity e : victims(new AABB(from, to).inflate(radius + 1)))
            if (e.getBoundingBox().inflate(radius).clip(from, to).isPresent() || e.getBoundingBox().inflate(radius).contains(from)) hit(e, damage);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.9f + random.nextFloat() * 0.15f;
    }
}
