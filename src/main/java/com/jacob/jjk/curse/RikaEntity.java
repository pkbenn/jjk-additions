package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Rika, the Queen of Curses: the strongest curse in the world, bound to the ruined chapel where a promise was made.
 * A towering veiled spirit with a cracked porcelain mask and a ring of cursed energy around her.
 *
 * Her own moves: a claw, a wide arm sweep, a grab that crushes and then throws, a lunge, and a scream that stuns.
 * And Copy: whenever a sorcerer hits her with a technique she takes it, and from then on casts her own version of it
 * back (only the latest one she's been shown). A Heavenly-Restricted body has no technique, so there's nothing to copy.
 * At half health she manifests fully: bigger, faster, copying and casting twice as often.
 */
public class RikaEntity extends CurseEntity {
    public static final float MAX_HEALTH = 900;
    /** Seconds between casting what she's copied (halved once manifested). */
    public static final int COPY_COOLDOWN = 180;
    public static final int GRAB_TICKS = 40;
    private static final ResourceLocation MANIFEST_SCALE = ResourceLocation.fromNamespaceAndPath("jjk", "rika_manifest_scale");
    private static final ResourceLocation MANIFEST_SPEED = ResourceLocation.fromNamespaceAndPath("jjk", "rika_manifest_speed");
    private static final ResourceLocation MANIFEST_DAMAGE = ResourceLocation.fromNamespaceAndPath("jjk", "rika_manifest_damage");

    /** What she has copied (null: nothing yet), and who from. */
    private Innate copied;
    private String copiedFrom = "";
    private boolean manifested;
    private int sweepCd = 80, grabCd = 120, lungeCd = 100, screamCd = 260, copyCd = 60, manifestTicks;
    private int pending = -1;
    private String pendingMove;
    private LivingEntity held;
    private int holdTicks;
    private float damageWhileHolding;

    public RikaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 200;
    }

    @Override
    public CurseType curseType() {
        return CurseType.RIKA;
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.PINK;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("sweep", "grab", "lunge", "scream", "copy", "cast", "manifest");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
    }

    public Innate copied() {
        return copied;
    }

    public boolean manifested() {
        return manifested;
    }

    public LivingEntity holding() {
        return held;
    }

    // ---------------------------------------------------------------- Copy

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && held != null) damageWhileHolding += amount;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive()) {
            if (JjkDamage.isTechnique(source)) copyFrom(JjkDamage.credit(source.getEntity()));
            if (!manifested && getHealth() <= getMaxHealth() * 0.5f) manifest();
        }
        return hurt;
    }

    /** She takes the technique of the sorcerer who just hit her with one. Public for the self-test. */
    public void copyFrom(ServerPlayer p) {
        if (p == null) return;
        var d = Sorcery.data(p);
        if (d.restriction == Restriction.PHYSICAL || d.innate == null || d.innate == copied) return;
        copied = d.innate;
        copiedFrom = p.getName().getString();
        copyCd = Math.min(copyCd, 40);   // she wants to show it off
        playAction("copy");
        Fx.on(this, FxType.RIKA_COPY, copied.ordinal());
        playSound(ModSounds.RIKA_COPY.get(), 2f, 1f);
        for (ServerPlayer pl : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(48), x -> true))
            pl.displayClientMessage(Component.literal("Rika copies " + copiedFrom + "'s " + copied.displayName).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    /** Full manifestation: once, at half health. */
    public void manifest() {
        if (manifested) return;
        manifested = true;
        manifestTicks = 40;
        pending = -1;
        release(false);
        var scale = getAttribute(Attributes.SCALE);
        if (scale != null) scale.addPermanentModifier(new AttributeModifier(MANIFEST_SCALE, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        getAttribute(Attributes.MOVEMENT_SPEED).addPermanentModifier(new AttributeModifier(MANIFEST_SPEED, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(new AttributeModifier(MANIFEST_DAMAGE, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        playAction("manifest");
        Fx.on(this, FxType.RIKA_MANIFEST);
        playSound(ModSounds.RIKA_MANIFEST.get(), 4f, 0.9f);
        if (bossBar != null) bossBar.setColor(BossEvent.BossBarColor.PURPLE);
        for (ServerPlayer pl : level().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(48), x -> true))
            Sorcery.title(pl, Component.literal("FULL MANIFESTATION").withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.literal("Rika, the Queen of Curses").withStyle(ChatFormatting.GRAY));
    }

    // ---------------------------------------------------------------- brain

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (tickCount % 6 == 0)
            sl.sendParticles(ParticleTypes.WITCH, getX(), getY() + getBbHeight() * 0.6, getZ(), manifested ? 3 : 1, getBbWidth() * 0.5, getBbHeight() * 0.3, getBbWidth() * 0.5, 0.01);
        if (manifestTicks > 0) {   // the transformation: she roars and can't be stopped for two seconds
            manifestTicks--;
            getNavigation().stop();
            if (manifestTicks % 10 == 0) scream(sl, 10, 0);
            return;
        }
        if (held != null) {
            holdTick(sl);
            return;
        }
        if (isSealed()) return;
        LivingEntity t = getTarget();
        if (pending > 0) {
            getNavigation().stop();
            if (t != null) getLookControl().setLookAt(t);
            if (--pending == 0) fire(sl, t);
            return;
        }
        if (!validTarget(t)) return;
        int rate = manifested ? 2 : 1;
        sweepCd -= rate; grabCd -= rate; lungeCd -= rate; screamCd -= rate; copyCd -= rate;
        double d = Math.sqrt(distanceToSqr(t));
        if (copied != null && copyCd <= 0 && d < 24 && hasLineOfSight(t)) {
            windup("cast", 14, t);
            copyCd = COPY_COOLDOWN;
        } else if (screamCd <= 0 && d < 12) {
            windup("scream", 18, t);
            screamCd = 300 + random.nextInt(80);
        } else if (grabCd <= 0 && d < 5.5) {
            windup("grab", 10, t);
            grabCd = 220 + random.nextInt(60);
        } else if (sweepCd <= 0 && d < 6) {
            windup("sweep", 12, t);
            sweepCd = 110 + random.nextInt(40);
        } else if (lungeCd <= 0 && d > 8 && d < 22 && hasLineOfSight(t)) {
            windup("lunge", 10, t);
            lungeCd = 140 + random.nextInt(40);
        }
    }

    private void windup(String move, int ticks, LivingEntity t) {
        pendingMove = move;
        pending = ticks;
        playAction(move);
        telegraph(t, ticks);
    }

    private void fire(ServerLevel sl, LivingEntity t) {
        switch (pendingMove) {
            case "sweep" -> sweep(sl);
            case "grab" -> grab(sl, t);
            case "lunge" -> lunge(sl, t);
            case "scream" -> scream(sl, 14, 6);
            case "cast" -> { if (validTarget(t)) RikaCopy.cast(this, sl, copied, t); }
            default -> {}
        }
    }

    private float dmg(float base) {
        return base * (manifested ? 1.25f : 1f);
    }

    /** A wide sweep of her arm across everything in front of her. */
    public void sweep(ServerLevel sl) {
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        double r = 6 * getScale();
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.RIKA_SWEEP.get(), SoundSource.HOSTILE, 2f, 0.9f);
        Fx.at(sl, FxType.BLADE_SLASH, position().add(0, 1.5, 0), fwd, (float) r);
        for (LivingEntity e : victims(getBoundingBox().inflate(r, 1.5, r))) {
            Vec3 to = e.position().subtract(position()).multiply(1, 0, 1);
            if (to.length() > r + e.getBbWidth() || to.normalize().dot(fwd) < -0.3) continue;
            e.hurt(damageSources().mobAttack(this), dmg(18));
            Vec3 push = to.normalize().scale(1.6);
            e.push(push.x, 0.5, push.z);
            e.hurtMarked = true;
        }
    }

    /** Seize the target in her hand: crushed for two seconds, then thrown, unless she takes a beating first. */
    public void grab(ServerLevel sl, LivingEntity t) {
        if (!validTarget(t) || distanceTo(t) > 6.5 * getScale()) return;
        held = t;
        holdTicks = GRAB_TICKS;
        damageWhileHolding = 0;
        sl.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.RIKA_GRAB.get(), SoundSource.HOSTILE, 2f, 1f);
    }

    /** Where her hand holds them: in front of her, at shoulder height. */
    public Vec3 handPos() {
        Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
        return position().add(fwd.scale(2.2 * getScale())).add(0, 2.4 * getScale(), 0);
    }

    private void holdTick(ServerLevel sl) {
        LivingEntity t = held;
        getNavigation().stop();
        if (t == null || !t.isAlive() || t.isRemoved() || isSealed() || damageWhileHolding >= 60) {
            release(false);
            return;
        }
        Vec3 h = handPos().subtract(0, t.getBbHeight() * 0.5, 0);
        if (t instanceof ServerPlayer sp) sp.teleportTo(h.x, h.y, h.z);
        else t.moveTo(h.x, h.y, h.z);
        t.setDeltaMovement(Vec3.ZERO);
        t.fallDistance = 0;
        if (holdTicks % 10 == 0) {
            t.invulnerableTime = 0;
            t.hurt(damageSources().mobAttack(this), dmg(4));
            sl.playSound(null, t.getX(), t.getY(), t.getZ(), ModSounds.RIKA_CRUSH.get(), SoundSource.HOSTILE, 1.4f, 0.9f + random.nextFloat() * 0.2f);
        }
        if (--holdTicks <= 0) release(true);
    }

    /** Let go: thrown if she finished the crush, just dropped if she was made to let go. */
    public void release(boolean thrown) {
        LivingEntity t = held;
        held = null;
        if (t == null) return;
        if (thrown && t.isAlive()) {
            Vec3 fwd = Vec3.directionFromRotation(0, getYRot());
            t.setDeltaMovement(fwd.scale(2.2).add(0, 0.7, 0));
            t.hurtMarked = true;
            if (t instanceof ServerPlayer sp) sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(sp));
        }
    }

    /** Close the gap in one bound. */
    public void lunge(ServerLevel sl, LivingEntity t) {
        if (!validTarget(t)) return;
        Vec3 to = t.position().subtract(position());
        Vec3 v = to.multiply(1, 0, 1).normalize().scale(Math.min(3.0, to.horizontalDistance() * 0.22)).add(0, 0.45, 0);
        setDeltaMovement(v);
        hurtMarked = true;
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.RIKA_LUNGE.get(), SoundSource.HOSTILE, 2f, 1f);
        CurseTasks.later(sl, 6, () -> {
            if (!isAlive()) return;
            for (LivingEntity e : victims(getBoundingBox().inflate(1.5))) {
                e.hurt(damageSources().mobAttack(this), dmg(16));
                e.push(v.x * 0.5, 0.4, v.z * 0.5);
                e.hurtMarked = true;
            }
        });
    }

    /** A scream that stuns every player near her. */
    public void scream(ServerLevel sl, double radius, float damage) {
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.RIKA_SCREAM.get(), SoundSource.HOSTILE, 4f, manifested ? 0.85f : 1f);
        Fx.at(sl, FxType.RIKA_SCREAM, position().add(0, getBbHeight() * 0.75, 0), Vec3.ZERO, (float) radius);
        for (LivingEntity e : victims(getBoundingBox().inflate(radius))) {
            if (e.distanceTo(this) > radius) continue;
            if (damage > 0) e.hurt(damageSources().mobAttack(this), dmg(damage));
            if (e instanceof ServerPlayer) Stun.apply(e, 30, this);
            else e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
        }
    }

    @Override
    protected void onSealed() {
        pending = -1;
        release(false);
    }

    @Override
    public void die(DamageSource source) {
        release(false);
        super.die(source);
    }

    // ---------------------------------------------------------------- voice

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.RIKA_VOICE.get();
    }

    @Override
    public float getVoicePitch() {
        return 0.95f + random.nextFloat() * 0.1f;
    }

    // ---------------------------------------------------------------- save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("copied", copied == null ? -1 : copied.ordinal());
        tag.putString("copiedFrom", copiedFrom);
        tag.putBoolean("manifested", manifested);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int c = tag.getInt("copied");
        copied = tag.contains("copied") && c >= 0 ? Innate.byId(c) : null;
        copiedFrom = tag.getString("copiedFrom");
        manifested = tag.getBoolean("manifested");
        if (manifested && bossBar != null) bossBar.setColor(BossEvent.BossBarColor.PURPLE);
    }
}
