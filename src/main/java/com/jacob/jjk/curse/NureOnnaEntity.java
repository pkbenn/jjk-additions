package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 1 yokai (not from the series): a woman to the waist and river-snake below it. She coils round you, and if there is water she takes you down with her. */
public class NureOnnaEntity extends SkilledCurse {
    public NureOnnaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.NURE_ONNA;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(560, 26, 0.3, 6, 36);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("coil", 16, 160, 0, 4.5, ModSounds.NECK_LUNGE, t -> {
            if (!near(t, 3)) return;   // you stepped out of it
            if (!Snares.hold(this, t, "She has you in her coils - break free!", seconds("coilSeconds"), true, false, n("coilDamage"), () -> {}, () -> {}))
                hit(t, n("coilDamage") * 5);
        }));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        LivingEntity t = getTarget();
        ServerPlayer held = Snares.holding(this);
        if (held != null) {
            getNavigation().stop();
            if (held.isInWater() && held.getDeltaMovement().y > -0.12) {
                held.setDeltaMovement(held.getDeltaMovement().multiply(0.4, 0, 0.4).add(0, -0.14, 0));
                held.hurtMarked = true;
            }
            if (tickCount % 4 == 0) sl().sendParticles(ParticleTypes.BUBBLE, held.getX(), held.getY() + 1, held.getZ(), 6, 0.4, 0.6, 0.4, 0.02);
        } else if (isInWater() && validTarget(t)) push(this, t.position().subtract(position()).normalize().scale(0.07));
    }
}
