package com.jacob.jjk.shadows;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Toad: a slow, heavy shikigami whose tongue does the work. It lashes enemies in from range and roots them
 * in place, and if its summoner is badly hurt with an enemy on them, it yanks the summoner clear.
 */
public class ToadEntity extends ShikigamiEntity {
    public static final double TONGUE_RANGE = 12;
    public static final int ROOT_TICKS = 30, RESCUE_CD = 300;
    private int tongueCd = 20, rescueCd;
    private LivingEntity pulling;
    private int pullIn = -1;

    public ToadEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attrs() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    public Shiki kind() {
        return Shiki.TOAD;
    }

    @Override
    protected java.util.List<String> abilityAnims() {
        return java.util.List.of("croak");
    }

    @Override
    protected int riseTicks() {
        return 22;
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        playAction("croak");   // the throat sac swells with every croak
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(1, new TongueGoal());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
    }

    Vec3 mouth() {
        float yaw = yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD;
        return position().add(-net.minecraft.util.Mth.sin(yaw) * 1.15, 0.8, net.minecraft.util.Mth.cos(yaw) * 1.15);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (tongueCd > 0) tongueCd--;
        if (rescueCd > 0) rescueCd--;
        if (pullIn >= 0 && --pullIn < 0 && pulling != null) yank(pulling, pulling == owner);
        if (!wild && owner != null && rescueCd <= 0 && pullIn < 0 && owner.isAlive() && owner.getHealth() < owner.getMaxHealth() * 0.3f
                && owner.distanceToSqr(this) < 14 * 14 && owner.distanceToSqr(this) > 4 && threatened(owner)) {
            lash(owner);
            rescueCd = RESCUE_CD;
            Sorcery.bar(owner, "The Toad pulls you clear", ChatFormatting.DARK_GREEN);
        }
    }

    private boolean threatened(ServerPlayer o) {
        if (o.getLastHurtByMob() != null && o.tickCount - o.getLastHurtByMobTimestamp() < 60) return true;
        return !level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(5), m -> m instanceof Enemy && m.getTarget() == o).isEmpty();
    }

    /** Shoot the tongue at something; it lands a few ticks later. */
    void lash(LivingEntity t) {
        playAction("attack");
        playSound(ModSounds.TONGUE_LASH.get(), 1.2f, 1f);
        getLookControl().setLookAt(t, 60, 60);
        if (level() instanceof ServerLevel sl) {
            Vec3 m = mouth();
            Fx.at(sl, FxType.TONGUE, m, t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(m), 1);
        }
        pulling = t;
        pullIn = 4;
    }

    /** Reel it in. An enemy is bitten and held fast for a moment; the summoner is just pulled to safety. */
    void yank(LivingEntity t, boolean rescue) {
        pulling = null;
        if (!t.isAlive() || t.distanceToSqr(this) > (TONGUE_RANGE + 3) * (TONGUE_RANGE + 3)) return;
        Vec3 to = position().subtract(t.position());
        double len = to.length();
        Vec3 pull = to.normalize().scale(Math.min(1.7, len * 0.2)).add(0, 0.35, 0);
        t.setDeltaMovement(pull);
        t.hurtMarked = true;
        t.fallDistance = 0;
        if (level() instanceof ServerLevel sl) Fx.at(sl, FxType.TONGUE, mouth(), t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(mouth()), 0);
        if (rescue) return;
        if (t.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE)) && !wild && owner != null) t.setLastHurtByPlayer(owner);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ROOT_TICKS, 5, false, true));
        TenShadows.rooted(t, ROOT_TICKS);
        playSound(ModSounds.TOAD_CROAK.get(), 1f, 1f);
    }

    class TongueGoal extends Goal {
        TongueGoal() {
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity t = getTarget();
            if (!usable(t) || tongueCd > 0 || pullIn >= 0) return false;
            double d = distanceToSqr(t);
            return d > 6 && d < TONGUE_RANGE * TONGUE_RANGE && hasLineOfSight(t);
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            lash(getTarget());
            tongueCd = 50;
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.TOAD_CROAK.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModSounds.TOAD_CROAK.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }
}
