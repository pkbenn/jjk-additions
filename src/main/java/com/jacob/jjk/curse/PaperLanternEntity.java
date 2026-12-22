package com.jacob.jjk.curse;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 4 yokai (not from the series): a torn lantern with one eye and a lolling tongue. It spits little flames that never set anything alight, and rain puts it out. */
public class PaperLanternEntity extends SkilledCurse {
    public PaperLanternEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.PAPER_LANTERN;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(32, 4, 0.22, 0, 24);
    }

    @Override
    protected boolean flies() {
        return true;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("spit", 12, 60, 2, 10, () -> SoundEvents.FIRECHARGE_USE, t -> {
            line(getEyePosition(), aimed(t).add(0, t.getBbHeight() * 0.6, 0), ParticleTypes.FLAME, 0.4);
            if (!sidestepped(t) && hit(t, n("spitDamage"))) t.igniteForSeconds(2);
        }));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && tickCount % 20 == 0 && isInWaterOrRain()) hurt(damageSources().drown(), getMaxHealth() / 0.35f / 5);   // five seconds of rain
    }
}
