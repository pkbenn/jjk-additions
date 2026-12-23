package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Special Grade: a sorcerer who is all output. The players' own Cursed Energy Discharge, turned on them. The big blast
 * locks its line half a second before it fires, stops at walls, and breaks if he's hit hard enough while he charges.
 */
public class CannoneerEntity extends HumanSorcerer {
    static final int LOCK = 12;
    private Vec3 locked;
    private boolean charging;

    public CannoneerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.CANNONEER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2200, 26, 0.3, 8, 64);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.BLUE;
    }

    @Override
    protected String look() {
        return "cannoneer";
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("blast", 50, 170, 5, 40, ModSounds.CANNON_CHARGE, t -> blast()),
                new Skill("quick", 12, 45, 0, 20, ModSounds.BLOOD_COMPRESS, t -> beam(aimed(t).add(0, t.getBbHeight() * 0.5, 0).subtract(muzzle()), 22, 0.5, n("quickDamage"), 0.4f)),
                new Skill("split", 20, 130, 4, 30, ModSounds.EYE_CHARGE, t -> split(t)));
    }

    @Override
    protected void started(String anim, LivingEntity t) {
        charging = anim.equals("blast");
        locked = CurseEntity.center(t).subtract(muzzle());
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        super.windUp(anim, t, left);
        Vec3 m = muzzle();
        sl().sendParticles(ParticleTypes.ELECTRIC_SPARK, m.x, m.y, m.z, anim.equals("blast") ? 3 + (50 - left) / 5 : 3, 0.2, 0.2, 0.2, 0.02);
        if (!anim.equals("blast")) return;
        getNavigation().stop();
        if (t != null && left > LOCK) locked = CurseEntity.center(t).subtract(m);
        if (left % 4 == 0) line(m, end(m, locked, n("blastRange")), left > LOCK ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FLAME, 1);   // the line turns to fire once it's fixed
    }

    private void blast() {
        charging = false;
        beam(locked, n("blastRange"), 1.1, n("blastDamage"), 0.9f);
    }

    /** The charge divides: beams come down on marked spots, one of them yours. */
    private void split(LivingEntity t) {
        int k = (int) n("splitBeams");
        Vec3 c = t.position();
        for (int i = 0; i < k; i++) {
            double a = i * Math.PI * 2 / Math.max(1, k - 1) + random.nextDouble();
            Vec3 at = floor(i == 0 ? c.add(0, 0.5, 0) : c.add(Math.cos(a) * 4.5, 1.5, Math.sin(a) * 4.5));
            for (int w = 0; w < 5; w++) CurseTasks.later(sl(), 1 + w * 4, () -> ring(at, 1.7, ParticleTypes.ELECTRIC_SPARK));
            CurseTasks.later(sl(), 21, () -> {
                if (!isAlive()) return;
                Fx.at(sl(), FxType.GRANITE_BEAM, muzzle(), at.subtract(muzzle()), 0.45f);
                hitRound(at, 1.7, 2.2, n("splitDamage"), 0.25);
                sl().playSound(null, at.x, at.y, at.z, ModSounds.RED_BLAST.get(), SoundSource.HOSTILE, 1.2f, 1.5f);
            });
        }
    }

    /** The same rule the players have: one real hit knocks the charge out of him. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && charging && amount >= n("breakDamage")) {
            interruptAbility();
            com.jacob.jjk.sorcery.Stun.apply(this, 30, source.getEntity());
            playSound(ModSounds.FIZZLE.get(), 2f, 0.8f);
        }
        return hurt;
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        charging = false;
    }
}
