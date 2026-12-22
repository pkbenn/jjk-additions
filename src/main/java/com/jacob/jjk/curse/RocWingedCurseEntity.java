package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 1: a vulture grown to the size of a house, with a lantern jaw full of teeth. It takes you up. Break its grip and you float down; do not, and you fall. Tamed, it is the fastest thing in the sky. */
public class RocWingedCurseEntity extends SkilledCurse {
    public RocWingedCurseEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.ROC_WINGED_CURSE;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(480, 24, 0.38, 6, 48);
    }

    @Override
    protected boolean flies() {
        return true;
    }

    /** Absorbed and released, it can be ridden: right-click it with an empty hand. */
    @Override
    protected boolean rideable() {
        return isServantClient();
    }

    @Override
    protected double rideSpeed() {
        return 1.15;
    }

    @Override
    protected Vec3 seat(int i) {
        return isServantClient() ? new Vec3(0, 2.05, 0.2) : new Vec3(0, -1.2, 0.3);   // a rider on its back, prey in its claws
    }

    @Override
    protected double hoverDistance() {
        return 8;
    }

    @Override
    protected double hoverHeight() {
        return 5;
    }

    private double liftTo;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("snatch", 18, 200, 0, 14, ModSounds.NUE_CRY, t -> {
            if (!near(t, 9)) return;
            if (!jumpTo(t.position().add(0, t.getBbHeight() + 0.4, 0)) || !Snares.hold(this, t, "It's carrying you off - break its grip!", seconds("carrySeconds"), false, true, 0,
                    () -> softLanding(t), () -> {})) {
                gust(t);
                return;
            }
            liftTo = getY() + n("carryHeight");
        }), new Skill("gust", 12, 80, 0, 10, ModSounds.NUE_WINGS, this::gust));
    }

    static void softLanding(LivingEntity t) {
        t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
    }

    private void gust(LivingEntity t) {
        if (!near(t, 8)) return;
        hit(t, n("gustDamage"));
        push(t, t.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.35, 0));
        sl().sendParticles(ParticleTypes.CLOUD, t.getX(), t.getY() + 1, t.getZ(), 20, 0.6, 0.5, 0.6, 0.1);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (Snares.holding(this) == null) return;
        getNavigation().stop();
        setDeltaMovement(0, getY() < liftTo ? 0.35 : 0, 0);   // straight up: whoever falls, falls back where they stood, not off a cliff
    }
}
