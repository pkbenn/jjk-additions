package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 2 yokai (not from the series): a strip of grave cloth that flies. It wraps your face; tear it off yourself, or have someone beat it off you. */
public class ClothWraithEntity extends SkilledCurse {
    public ClothWraithEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.CLOTH_WRAITH;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(280, 18, 0.32, 0, 32);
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
        return 0.7;
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, 0.75, 0.1);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("wrap", 14, 180, 0, 7, ModSounds.CLOTH, t -> {
            if (!near(t, 5)) return;
            if (!Snares.hold(this, t, "It's over your face - tear it off!", seconds("wrapSeconds"), false, false, n("wrapDamage"), () -> {}, () -> {}))
                hit(t, n("wrapDamage") * 8);
        }));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerPlayer held = Snares.holding(this);
        noPhysics = held != null;
        if (held == null) return;
        getNavigation().stop();
        Vec3 at = held.position().add(0, held.getBbHeight() * 0.55, 0);
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        if (tickCount % 10 == 0) held.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false), this);
    }
}
