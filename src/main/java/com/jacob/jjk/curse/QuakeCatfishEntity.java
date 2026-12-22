package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Special Grade: the whiskered thing under the End islands whose turning over is an earthquake. It swims through solid ground. Jump its waves. */
public class QuakeCatfishEntity extends SkilledCurse {
    public QuakeCatfishEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.QUAKE_CATFISH;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2200, 30, 0.29, 10, 64).add(Attributes.STEP_HEIGHT, 2);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    protected CursePart[] makeParts() {
        return new CursePart[]{part(2.2, 1.8, 0, 0, -2.2), part(1.6, 1.6, 0, 0, -4), part(1.2, 1.2, 0, 0, -5.4)};
    }

    private int under;
    private Vec3 mark = Vec3.ZERO;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("quake", 20, 100, 0, 18, ModSounds.ERUPTION_RUMBLE, t -> {
            Fx.at(sl(), FxType.SLAM, position(), Vec3.ZERO, 4);
            wave(position());
            if (getHealth() < getMaxHealth() * 0.5f) CurseTasks.later(sl(), 16, () -> {
                if (isAlive()) wave(position());
            });
        }), new Skill("breach", 16, 140, 4, 30, ModSounds.GRUB_BURROW, t -> under = 40));
    }

    @Override
    protected List<String> abilityAnims() {
        List<String> a = super.abilityAnims();
        a.add("emerge");
        return a;
    }

    /** A ring that runs out along the ground, two ticks a block. It only hits feet that are on the floor. */
    public void wave(Vec3 from) {
        Set<UUID> hit = new HashSet<>();
        int reach = (int) n("waveReach");
        playSound(ModSounds.ERUPTION.get(), 2f, 0.6f);
        for (int r = 1; r <= reach; r++) {
            int at = r;
            CurseTasks.later(sl(), r * 2, () -> front(from, at, hit));
        }
    }

    /** One step of the wave. */
    public void front(Vec3 from, double r, Set<UUID> hit) {
        if (!isAlive()) return;
        for (int i = 0, k = (int) (r * 5) + 6; i < k; i++) {
            double a = i * Math.PI * 2 / k;
            Vec3 p = floor(from.add(Math.cos(a) * r, 1.5, Math.sin(a) * r));
            if (Math.abs(p.y - from.y) < 4) dust(p, 0.1, 3);
        }
        for (LivingEntity e : victims(new AABB(from, from).inflate(r + 1, 4, r + 1))) {
            double d = Math.hypot(e.getX() - from.x, e.getZ() - from.z);
            if (Math.abs(d - r) > 1 || !e.onGround() || !hit.add(e.getUUID())) continue;
            hit(e, n("waveDamage"));
            push(e, new Vec3(0, 0.45, 0));
        }
    }

    @Override
    protected boolean busy() {
        return under > 0 || super.busy();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (under <= 0) return;
        getNavigation().stop();
        LivingEntity t = getTarget();
        setInvisible(true);
        if (under > 20) {
            mark = floor(validTarget(t) ? t.position() : position());
            dust(position(), 1.5, 14);
        } else if (under % 3 == 0) {
            ring(mark, 3.2, ParticleTypes.CRIT);
            dust(mark, 1.5, 14);
        }
        if (--under > 0) return;
        jumpTo(mark);
        setInvisible(false);
        playAction("emerge");
        playSound(ModSounds.GRUB_EMERGE.get(), 2.4f, 0.4f);
        dust(position(), 2, 90);
        hitRound(position(), 3.2, 3, n("breachDamage"), 0.8);
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        under = 0;
        setInvisible(false);
    }
}
