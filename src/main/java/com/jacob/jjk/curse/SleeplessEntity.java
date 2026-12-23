package com.jacob.jjk.curse;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 2, in a phantom's body: it takes hold of whoever hasn't slept, carries them up and lets go. Break its grip and you float down. */
public class SleeplessEntity extends CursedMob {
    private double liftTo;

    public SleeplessEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.SLEEPLESS;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(280, 18, 0.32, 0, 48);
    }

    @Override
    protected boolean flies() {
        return true;
    }

    @Override
    protected double hoverDistance() {
        return 7;
    }

    @Override
    protected double hoverHeight() {
        return 6;
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, -1.7, 0);   // hanging from it
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("snatch", 18, seconds("grabCooldown"), 0, 12, () -> SoundEvents.PHANTOM_SWOOP, this::snatch));
    }

    private void snatch(LivingEntity t) {
        if (!near(t, 9) || sidestepped(t)) return;
        if (!jumpTo(t.position().add(0, t.getBbHeight() + 0.2, 0)) || !Snares.hold(this, t, "It's carrying you off - break its grip!", seconds("carrySeconds"), false, true, 0,
                () -> RocWingedCurseEntity.softLanding(t), () -> {})) {
            if (near(t, 3)) doHurtTarget(t);
            return;
        }
        liftTo = getY() + n("liftBlocks");
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (Snares.holding(this) == null) return;
        getNavigation().stop();
        setDeltaMovement(0, getY() < liftTo ? 0.3 : 0, 0);   // straight up: they come down where they stood
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.PHANTOM_AMBIENT;
    }
}
