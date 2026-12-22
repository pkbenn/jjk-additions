package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 1: ten blocks of ringed gut with a mouth at one end. It tunnels, bursts up under you, and swallows. Cut your way out and it feels it. */
public class HollowWormEntity extends SkilledCurse {
    public HollowWormEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.HOLLOW_WORM;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(560, 28, 0.27, 6, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected CursePart[] makeParts() {
        CursePart[] p = new CursePart[5];
        for (int i = 0; i < p.length; i++) p[i] = part(1.6, 1.6, 0, 0, -1.7 - i * 1.7);
        return p;
    }

    private int under;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("burrow", 14, 120, 4, 26, ModSounds.GRUB_BURROW, t -> {
            under = 34;
            setInvisible(true);
        }), new Skill("swallow", 14, 200, 0, 4, ModSounds.GLUTTON_BURST, t -> {
            if (!near(t, 2.5)) return;
            if (!Snares.hold(this, t, "Swallowed whole - cut your way out!", seconds("swallowSeconds"), false, true, n("digestDamage"), () -> cutOut(t), () -> spit(t)))
                hit(t, n("digestDamage") * 6);
        }));
    }

    @Override
    protected List<String> abilityAnims() {
        List<String> a = super.abilityAnims();
        a.add("emerge");
        return a;
    }

    private void cutOut(LivingEntity t) {
        if (!isAlive()) return;
        invulnerableTime = 0;
        setHealth(Math.max(1, getHealth() - getMaxHealth() * (float) n("cutOutShare")));
        playSound(ModSounds.CURSE_HURT.get(), 1.6f, 0.6f);
        spit(t);
    }

    private void spit(LivingEntity t) {
        t.removeEffect(MobEffects.BLINDNESS);
        push(t, getLookAngle().multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.35, 0));
    }

    @Override
    protected Vec3 seat(int i) {
        return new Vec3(0, 0.4, 0);
    }

    @Override
    protected boolean busy() {
        return under > 0 || super.busy();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return under > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerPlayer held = Snares.holding(this);
        if (held != null) {
            getNavigation().stop();
            if (tickCount % 10 == 0) held.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false), this);
        }
        if (under <= 0) return;
        getNavigation().stop();
        LivingEntity t = getTarget();
        if (under > 16 && validTarget(t)) {   // follows you until the last 0.8 seconds, then the ground there gives it away
            Vec3 f = floor(t.position());
            if (t.getY() - f.y < 3) jumpTo(f);
        }
        dust(position(), 1, 10);
        if (under < 16) ring(position(), 2.4, ParticleTypes.CRIT);
        if (--under == 0) emerge();
    }

    private void emerge() {
        under = 0;
        setInvisible(false);
        playAction("emerge");
        playSound(ModSounds.GRUB_EMERGE.get(), 1.8f, 0.6f);
        dust(position(), 1.4, 70);
        hitRound(position(), 2.4, 2.5, n("burstDamage"), 0.7);
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        under = 0;
        setInvisible(false);
    }
}
