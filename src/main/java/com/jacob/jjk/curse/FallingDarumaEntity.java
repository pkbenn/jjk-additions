package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 1: a cracked wishing doll the size of a cart. It rolls at you, leaps out of sight, and comes down on your shadow. */
public class FallingDarumaEntity extends SkilledCurse {
    public FallingDarumaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.FALLING_DARUMA;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(500, 26, 0.3, 10, 40).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    private int air;
    private Vec3 spot;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("leap", 12, 110, 0, 22, ModSounds.LEAP_LAUNCH, t -> {
            air = 1;
            setNoGravity(true);
        }));
    }

    @Override
    protected boolean busy() {
        return air > 0 || super.busy();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (air == 0 || isSealed()) return;
        getNavigation().stop();
        LivingEntity t = getTarget();
        int warn = (int) n("warnTicks");
        air++;
        if (air <= 12) {
            setDeltaMovement(0, 0.8, 0);
        } else if (air == 13) {   // out of sight: over where you are now
            spot = floor(validTarget(t) ? t.position() : position());
            jumpTo(new Vec3(spot.x, Math.max(getY(), spot.y + 7), spot.z));
            spot = floor(position());
            setDeltaMovement(Vec3.ZERO);
        } else if (air <= 13 + warn) {
            setDeltaMovement(Vec3.ZERO);
            if (air % 3 == 0) ring(spot, n("crushRadius") * Math.min(1, (air - 12) / (double) warn + 0.3), ParticleTypes.LARGE_SMOKE);
        } else {
            setNoGravity(false);
            setDeltaMovement(0, -1.8, 0);
            if (onGround() || air > 60 + warn) crush();
        }
    }

    private void crush() {
        air = 0;
        setNoGravity(false);
        playAction("land");
        Fx.at(sl(), FxType.SLAM, position(), Vec3.ZERO, (float) n("crushRadius"));
        playSound(ModSounds.LEAP_SLAM.get(), 1.6f, 0.8f);
        dust(position(), n("crushRadius") * 0.4, 50);
        hitRound(position(), n("crushRadius"), 2, n("crushDamage"), 0.5);
    }

    @Override
    protected List<String> abilityAnims() {
        List<String> a = super.abilityAnims();
        a.add("land");
        return a;
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        air = 0;
        setNoGravity(false);
    }
}
