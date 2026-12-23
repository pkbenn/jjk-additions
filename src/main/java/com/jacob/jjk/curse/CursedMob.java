package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.HeavenlyBody;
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
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.function.Predicate;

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

    /** The mob whose body each one wears. */
    public static final Map<CurseType, EntityType<? extends Mob>> BODIES = Map.ofEntries(
            Map.entry(CurseType.WAILER, EntityType.CREEPER), Map.entry(CurseType.MARROW_ARCHER, EntityType.SKELETON), Map.entry(CurseType.ROT_HOUND, EntityType.WOLF),
            Map.entry(CurseType.HOLLOW_VILLAGER, EntityType.VILLAGER), Map.entry(CurseType.WATCHER, EntityType.ENDERMAN), Map.entry(CurseType.UNDERTOW, EntityType.DROWNED),
            Map.entry(CurseType.BLACK_SHEEP, EntityType.SHEEP), Map.entry(CurseType.GORGER, EntityType.SLIME), Map.entry(CurseType.BROOD_MOTHER, EntityType.SPIDER),
            Map.entry(CurseType.SLEEPLESS, EntityType.PHANTOM), Map.entry(CurseType.FALLEN_IDOL, EntityType.IRON_GOLEM), Map.entry(CurseType.MOURNER, EntityType.GHAST),
            Map.entry(CurseType.CALAMITY_BEAST, EntityType.RAVAGER));

    public EntityType<? extends Mob> base() {
        return BODIES.get(curseType());
    }

    /** Looks exactly like the ordinary mob until it's revealed. */
    public boolean disguised() {
        return false;
    }

    /** For the ones that wait: until something gives them a reason to, they go for nobody. */
    protected void waitFor(Predicate<Player> reason) {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, CurseEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false,
                t -> HeavenlyBody.visibleToCurse(this, t) && (!concealed() || t instanceof Player p && reason.test(p))));
    }

    /** "You may not rest now, there are monsters nearby" would give a disguise away. */
    @Override
    public boolean isPreventingPlayerRest(Player p) {
        return !(disguised() && concealed());
    }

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
        playSound(ModSounds.CURSE_REVEAL.get(), (float) CurseNumbers.get("cursedMobs.revealVolume"), 0.95f + random.nextFloat() * 0.1f);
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
    public int getAmbientSoundInterval() {
        return concealed() ? 80 : super.getAmbientSoundInterval();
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
