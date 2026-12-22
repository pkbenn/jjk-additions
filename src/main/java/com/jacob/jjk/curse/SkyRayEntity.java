package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 2: a great flat ray that glides over the shallows, trailing a barbed tail. Tamed, it carries two. */
public class SkyRayEntity extends SkilledCurse {
    public SkyRayEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.SKY_RAY;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(280, 18, 0.34, 2, 36);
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
        return 0.8;
    }

    @Override
    public int seats() {
        return 2;
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, 0.95, 0.5 - i * 1.0);
    }

    @Override
    protected double hoverDistance() {
        return 7;
    }

    @Override
    protected double hoverHeight() {
        return 4;
    }

    private int dive;
    private Vec3 way = Vec3.ZERO;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("dive", 14, 90, 3, 18, ModSounds.NUE_WINGS, t -> {
            way = t.position().add(0, 0.8, 0).subtract(position()).normalize();
            dive = 20;
        }));
    }

    @Override
    protected boolean busy() {
        return dive > 0 || super.busy();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (dive <= 0) return;
        dive--;
        getNavigation().stop();
        setDeltaMovement(way.scale(0.9));
        for (LivingEntity e : victims(getBoundingBox().inflate(0.7))) {
            hit(e, n("diveDamage"));
            e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), this);
            dive = 0;
        }
    }
}
