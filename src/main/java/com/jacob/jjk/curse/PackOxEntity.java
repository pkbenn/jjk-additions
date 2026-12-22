package com.jacob.jjk.curse;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Grade 3: a shaggy, hollow-eyed beast of burden. It leaves you alone until you hit it. Tamed, it carries two. */
public class PackOxEntity extends SkilledCurse {
    public PackOxEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.PACK_OX;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(130, 12, 0.24, 4, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.5);
    }

    private int charge;
    private Vec3 way = Vec3.ZERO;
    private final Set<UUID> trampled = new HashSet<>();

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("charge", 20, 90, 3, 16, () -> SoundEvents.RAVAGER_ROAR, t -> {
            way = t.position().subtract(position()).multiply(1, 0, 1).normalize();
            charge = 16;
            trampled.clear();
        }));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.removeAllGoals(g -> !(g instanceof HurtByTargetGoal));   // it only fights back
    }

    @Override
    protected boolean busy() {
        return charge > 0 || super.busy();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (charge <= 0) return;
        charge--;
        getNavigation().stop();
        setDeltaMovement(way.x * 0.75, getDeltaMovement().y, way.z * 0.75);
        for (LivingEntity e : victims(getBoundingBox().inflate(0.6))) {
            if (!trampled.add(e.getUUID())) continue;
            hit(e, n("chargeDamage"));
            push(e, way.scale(0.9).add(0, 0.4, 0));
        }
    }

    // ---------------------------------------------------------------- a mount that walks

    @Override
    protected boolean rideable() {
        return isServantClient();
    }

    @Override
    protected boolean groundMount() {
        return true;
    }

    @Override
    public int seats() {
        return 2;
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, 1.75, 0.35 - i * 0.95);
    }

    @Override
    protected void tickRidden(Player p, Vec3 input) {
        super.tickRidden(p, input);
        setRot(p.getYRot(), p.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player p, Vec3 input) {
        return new Vec3(p.xxa * 0.5f, 0, p.zza > 0 ? p.zza : p.zza * 0.4f);
    }

    @Override
    protected float getRiddenSpeed(Player p) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.35f;
    }
}
