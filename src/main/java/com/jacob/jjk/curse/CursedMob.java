package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * JJK Additions: a curse wearing an ordinary mob's body (see CursedSwaps for how they appear). It spawns Concealed: no
 * sense, sight or label in the mod gives it away, only its looks. Going for a player, or being hit by one, reveals it.
 */
public abstract class CursedMob extends SkilledCurse {
    private static final EntityDataAccessor<Boolean> DATA_CONCEALED = SynchedEntityData.defineId(CursedMob.class, EntityDataSerializers.BOOLEAN);

    /** Client only: the ordinary mob this one is drawn as (see CursedMobRenderer). */
    public LivingEntity shape;
    private int calm;

    protected CursedMob(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    /** The mob whose body it wears. */
    public abstract EntityType<? extends Mob> base();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CONCEALED, true);
    }

    public boolean concealed() {
        return entityData.get(DATA_CONCEALED);
    }

    /** Can this not be felt? The Six Eyes see through it. */
    public static boolean hidden(Entity e, boolean sixEyes) {
        return e instanceof CursedMob c && c.concealed() && !(sixEyes && CurseNumbers.get("cursedMobs.sixEyesSee") > 0);
    }

    public void reveal() {
        calm = 0;
        if (!concealed() || !(level() instanceof ServerLevel sl)) return;
        entityData.set(DATA_CONCEALED, false);
        playSound(ModSounds.CURSE_REVEAL.get(), 1.6f, 0.95f + random.nextFloat() * 0.1f);
        sl.sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY(0.5), getZ(), 14, getBbWidth() * 0.5, getBbHeight() * 0.3, getBbWidth() * 0.5, 0.03);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.4), getZ(), 18, getBbWidth() * 0.5, getBbHeight() * 0.3, getBbWidth() * 0.5, 0.02);
    }

    @Override
    public void setTarget(LivingEntity t) {
        super.setTarget(t);
        if (getTarget() instanceof Player) reveal();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && (source.getEntity() instanceof Player || isCursedEnergy(source))) reveal();   // (or by something fighting for a player)
        return hurt;
    }

    @Override
    public void serve(ServerPlayer owner) {
        super.serve(owner);
        entityData.set(DATA_CONCEALED, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || concealed() || isServant()) return;
        if (getTarget() != null) calm = 0;
        else if (++calm >= CurseNumbers.ticks("cursedMobs.concealSeconds")) entityData.set(DATA_CONCEALED, true);
    }

    // ---------------------------------------------------------------- nothing that says "curse" until it's revealed

    /** The ordinary mob's own idle sound, or null. */
    protected SoundEvent calmSound() {
        return null;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return concealed() ? calmSound() : super.getAmbientSound();
    }

    @Override
    public float getVoicePitch() {
        return concealed() ? 1 + (random.nextFloat() - random.nextFloat()) * 0.2f : super.getVoicePitch();
    }

    /** Our server add-on hangs "[Grade 3] Wailer" over every curse as a custom name. A name someone gave it is no secret. */
    private boolean labelHidden() {
        Component name = concealed() ? super.getCustomName() : null;
        return name != null && name.getString().equals("[" + curseType().gradeName() + "] " + curseType().displayName);
    }

    @Override
    public Component getCustomName() {
        return labelHidden() ? null : super.getCustomName();
    }

    @Override
    public boolean hasCustomName() {
        return !labelHidden() && super.hasCustomName();
    }

    @Override
    public boolean isCustomNameVisible() {
        return !labelHidden() && super.isCustomNameVisible();
    }

    @Override
    protected Component getTypeName() {
        return concealed() ? base().getDescription() : super.getTypeName();
    }
}
