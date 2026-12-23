package com.jacob.jjk.curse;

import com.jacob.jjk.innate.EnergyDischarge;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Special Grade, but no boss: a sea-serpent that swims through storm clouds. It bites, rams straight through where you
 * stood, and spits half a Granite Blast down a line it shows you for three seconds. Tamed, it carries two.
 */
public class StormwakeLeviathanEntity extends SkilledCurse {
    private static final double RAM_SPEED = 1.2;
    private int ram;
    private Vec3 heading = Vec3.ZERO, mark = Vec3.ZERO;
    private final Set<LivingEntity> rammed = new HashSet<>();

    public StormwakeLeviathanEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.STORMWAKE_LEVIATHAN;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(1500, 30, 0.34, 10, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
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
        return 0.9;
    }

    @Override
    public int seats() {
        return 2;
    }

    @Override
    protected double hoverDistance() {
        return 9;
    }

    @Override
    protected double hoverHeight() {
        return 3.5;
    }

    @Override
    protected CursePart[] makeParts() {
        CursePart[] p = new CursePart[6];
        for (int i = 0; i < p.length; i++) p[i] = part(1.5, 1.3, 0, 0.1, -1.7 - i * 1.5);
        return p;
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, 1.75, -0.6 - i * 1.3);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("ram", 16, 120, 5, 16, ModSounds.NECK_LUNGE, t -> {
            heading = aimed(t).add(0, t.getBbHeight() / 2, 0).subtract(center(this)).normalize();
            ram = (int) Math.ceil(n("ramBlocks") / RAM_SPEED);
            rammed.clear();
        }), new Skill("beam", seconds("beamWarnSeconds"), seconds("beamCooldownSeconds"), 6, 40, ModSounds.BLOOD_COMPRESS, t -> {
            Vec3 at = mark == Vec3.ZERO ? center(t) : mark;
            EnergyDischarge.shoot(this, mouth(), at.subtract(mouth()), n("beamShare"), n("beamPlayerCap"));
            mark = Vec3.ZERO;
        }));
    }

    private Vec3 mouth() {
        return local(0, 0.7, 2.4);
    }

    /** The line follows you until half a second before it fires, then stays where it is: that is when to step aside. */
    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (!anim.equals("beam") || t == null) return;
        if (left >= 10) mark = center(t);
        if (left % 4 == 0) line(mouth(), mark, left > 10 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.CRIT, 0.8);
    }

    @Override
    protected boolean busy() {
        return ram > 0 || super.busy();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (ram <= 0) return;
        ram--;
        getNavigation().stop();
        setDeltaMovement(heading.scale(ram == 0 ? 0.2 : RAM_SPEED));
        for (LivingEntity e : victims(getBoundingBox().inflate(0.7))) if (rammed.add(e)) {
            hit(e, n("ramDamage"));
            push(e, heading.multiply(1, 0, 1).scale(0.9).add(0, 0.35, 0));
        }
    }
}
