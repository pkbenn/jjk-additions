package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 1: a long sky-serpent plated in mother-of-pearl. Slow, and very hard to kill. It wraps you up and squeezes. Tamed, it carries two. */
public class RainbowSerpentEntity extends SkilledCurse {
    public RainbowSerpentEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.RAINBOW_SERPENT;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(560, 28, 0.3, 16, 40).add(Attributes.ARMOR_TOUGHNESS, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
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
        return 0.5;
    }

    @Override
    public int seats() {
        return 2;
    }

    @Override
    protected CursePart[] makeParts() {
        CursePart[] p = new CursePart[5];
        for (int i = 0; i < p.length; i++) p[i] = part(1.3, 1.2, 0, 0, -1.4 - i * 1.35);
        return p;
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, 1.45, -0.9 - i * 1.2);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("coil", 18, 180, 0, 6, ModSounds.NECK_LUNGE, t -> {
            if (!near(t, 4.5)) return;
            if (!Snares.hold(this, t, "It's crushing you - break free!", seconds("coilSeconds"), true, false, n("coilDamage"), () -> {}, () -> {}))
                hit(t, n("coilDamage") * 6);
        }));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerPlayer held = Snares.holding(this);
        if (held == null) return;   // circles whoever it has hold of
        getNavigation().stop();
        double a = tickCount * 0.25;
        Vec3 want = held.position().add(Math.cos(a) * 1.8, 0.4, Math.sin(a) * 1.8);
        setDeltaMovement(want.subtract(position()).scale(0.4));
        setYRot((float) Math.toDegrees(a));
        yBodyRot = yHeadRot = getYRot();
    }
}
