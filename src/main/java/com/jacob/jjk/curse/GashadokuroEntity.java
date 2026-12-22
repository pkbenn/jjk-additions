package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Special Grade yokai (not from the series): fifteen blocks of starved dead, risen where too many died in one place. It steps over your walls and never breaks one. */
public class GashadokuroEntity extends SkilledCurse {
    public GashadokuroEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.GASHADOKURO;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2400, 34, 0.24, 8, 64).add(Attributes.STEP_HEIGHT, 3);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.WHITE;
    }

    @Override
    protected CursePart[] makeParts() {
        return new CursePart[]{part(1.7, 6, 1.9, 0, 0), part(1.7, 6, -1.9, 0, 0), part(4.4, 5, 0, 6, 0), part(3, 3.4, 0, 11, 0.9),
                part(1.8, 5, 3.4, 4.5, 0.8), part(1.8, 5, -3.4, 4.5, 0.8)};
    }

    private Vec3 mark = Vec3.ZERO;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("stomp", 26, 70, 0, 9, ModSounds.MECH_STEP, t -> {
            playSound(ModSounds.MECH_STOMP.get(), 2.4f, 0.7f);
            Fx.at(sl(), FxType.SLAM, mark, Vec3.ZERO, (float) n("stompRadius"));
            dust(mark, 2.5, 80);
            hitRound(mark, n("stompRadius"), 2.5, n("stompDamage"), 0.5);
        }), new Skill("grab", 24, 220, 0, 11, ModSounds.RIKA_GRAB, t -> {
            if (t.position().distanceTo(mark) > 2.6) return;   // you moved out from under its hand
            if (!Snares.hold(this, t, "It has you in its fist - break its grip!", seconds("gripSeconds"), false, true, 0,
                    () -> RocWingedCurseEntity.softLanding(t), () -> {
                        hit(t, n("gripDamage"));
                        RocWingedCurseEntity.softLanding(t);
                        playSound(ModSounds.RIKA_CRUSH.get(), 2f, 0.7f);
                    })) hit(t, n("gripDamage") * 0.5);
        }), new Skill("bonefall", 20, 110, 5, 40, ModSounds.MAHORAGA_ROAR, t -> {
            for (int i = 0; i < 5; i++) CurseTasks.later(sl(), 1 + i * 7, () -> {
                if (isAlive() && validTarget(getTarget())) bone(floor(getTarget().position()));
            });
        }));
    }

    @Override
    protected void started(String anim, LivingEntity t) {
        mark = floor(anim.equals("stomp") && !near(t, 6) ? local(0, 1, 3) : t.position());
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (left % 4 != 0 || anim.equals("bonefall")) return;
        ring(mark, anim.equals("stomp") ? n("stompRadius") : 2.4, anim.equals("stomp") ? ParticleTypes.CRIT : ParticleTypes.SOUL_FIRE_FLAME);
    }

    private void bone(Vec3 at) {
        for (int i = 0; i < 4; i++) CurseTasks.later(sl(), 1 + i * 5, () -> ring(at, 1.8, ParticleTypes.SMOKE));
        Props.drop(sl(), Blocks.BONE_BLOCK.defaultBlockState(), at, 12, 0.7f, 2.6f, 0.7f, 20, () -> {
            if (!isAlive()) return;
            sl().playSound(null, at.x, at.y, at.z, SoundEvents.BONE_BLOCK_BREAK, SoundSource.HOSTILE, 2f, 0.6f);
            dust(at, 0.8, 25);
            hitRound(at, 1.8, 2, n("boneDamage"), 0.2);
        });
    }

    /** In its fist, up by its jaw. */
    @Override
    protected Vec3 seat(int i) {
        return new Vec3(1.6, 9, 3);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (Snares.holding(this) != null) getNavigation().stop();
        else if (getDeltaMovement().horizontalDistanceSqr() > 0.004 && tickCount % 16 == 0) playSound(ModSounds.MECH_STEP.get(), 1.8f, 0.5f);
    }
}
