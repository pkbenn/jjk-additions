package com.jacob.jjk.curse;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Grade 1, in an iron golem's body: what's left guarding an abandoned village (CursedSwaps puts it there). Slow, can't be
 * moved, and brings both fists down on everything around it: the ring on the ground is how far they reach.
 */
public class FallenIdolEntity extends CursedMob {
    private static final int SWING = 10;
    /** Client: ticks left of its arms going up and coming down. */
    private int swing;

    public FallenIdolEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.FALLEN_IDOL;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(560, 28, 0.2, 10, 32).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("slam", 30, seconds("slamCooldown"), 0, n("slamBlocks"), () -> SoundEvents.IRON_GOLEM_DAMAGE, t -> slam()));
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        getNavigation().stop();
        if (left % 3 == 0) ring(position(), n("slamBlocks"), ParticleTypes.CRIT);
        if (left == SWING) level().broadcastEntityEvent(this, (byte) 4);
    }

    private void slam() {
        dust(position(), n("slamBlocks") * 0.4, 80);
        playSound(SoundEvents.MACE_SMASH_GROUND, 1, 0.6f);
        hitRound(position(), n("slamBlocks"), 2, n("slamDamage"), 0.4);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, (byte) 4);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) swing = SWING;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (swing > 0) swing--;
    }

    public int swing() {
        return swing;
    }
}
