package com.jacob.jjk.curse;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/**
 * Grade 1, in an enderman's body. Meet its eyes and it's after you: it stands dead still while anyone looks at it, and
 * jumps to right behind you when nobody does (or when it's hurt, so staring it down from afar isn't a way to win).
 */
public class WatcherEntity extends CursedMob {
    private int blink = 40, strike;

    public WatcherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.WATCHER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(480, 28, 0.35, 0, 48);
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {
        waitFor(p -> looks(p, 1 - 0.025 / distanceTo(p)));   // an enderman's own rule: right in the eyes
        goalSelector.addGoal(1, new Still());
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    private boolean looks(Player p, double close) {
        Vec3 to = getEyePosition().subtract(p.getEyePosition());
        return p.getViewVector(1).dot(to.normalize()) > close && p.hasLineOfSight(this);
    }

    /** Is it on anyone's screen? (Half a screen is about 45 degrees.) */
    public boolean watched() {
        for (Player p : level().players())
            if (!p.isSpectator() && p.isAlive() && distanceToSqr(p) < 64 * 64 && looks(p, 0.7)) return true;
        return false;
    }

    /** Revealed and seen: not a step, not a blow. */
    class Still extends Goal {
        Still() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return !concealed() && !isServant() && watched();
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (blink > 0) blink--;
        if (strike > 0) strike--;
        LivingEntity t = getTarget();
        if (blink == 0 && tickCount % 5 == 0 && !isSealed() && validTarget(t) && distanceToSqr(t) > 9 && !watched()) blinkBehind(t);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && blink == 0 && !level().isClientSide && isAlive() && !isSealed() && source.getEntity() instanceof LivingEntity by && validTarget(by) && by.level() == level()) {
            if (getTarget() == null) setTarget(by);
            blinkBehind(by);
        }
        return hurt;
    }

    /** Two blocks behind someone, with a moment to turn around before it strikes. */
    public boolean blinkBehind(LivingEntity t) {
        Vec3 back = Vec3.directionFromRotation(0, t.getYHeadRot()).scale(-2);
        Vec3 from = position();
        blink = 20;   // (no room there: try again in a second)
        if (!randomTeleport(t.getX() + back.x, t.getY() + 0.5, t.getZ() + back.z, false)) return false;
        blink = seconds("blinkSeconds");
        strike = seconds("strikeDelay");
        lookAt(t, 360, 90);
        level().playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, getSoundSource(), 1, 0.7f);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1.2f, 0.7f);
        sl().sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.4, from.z, 30, 0.3, 0.9, 0.3, 0.05);
        telegraph(t, strike);
        return true;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return strike == 0 && (isServant() || !watched()) && super.doHurtTarget(target);
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.ENDERMAN_AMBIENT;
    }
}
