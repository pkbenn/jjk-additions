package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 2 yokai (not from the series): the drowned maid who counts plates. One to eight are only numbers. Interrupt her before nine. */
public class OkikuEntity extends SkilledCurse {
    public OkikuEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.OKIKU;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(280, 18, 0.23, 2, 32);
    }

    static final String[] NUMBERS = {"One...", "Two...", "Three...", "Four...", "Five...", "Six...", "Seven...", "Eight...", "NINE!"};
    private int count, rest = 60;

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    public int count() {
        return count;
    }

    /** The next number. At nine she shrieks. */
    public void countOn() {
        for (ServerPlayer p : sl().players())
            if (p.distanceToSqr(this) < 24 * 24) Sorcery.bar(p, "Okiku: " + NUMBERS[count], count >= 6 ? ChatFormatting.RED : ChatFormatting.GRAY);
        playSound(SoundEvents.DECORATED_POT_HIT, 1.4f, 0.7f + count * 0.08f);
        if (++count < 9) return;
        count = 0;
        rest = 120;
        playAction("shriek");
        playSound(ModSounds.DOLL_WAIL.get(), 2f, 0.8f);
        double r = n("shriekRadius");
        ring(position(), r, ParticleTypes.SOUL);
        sl().sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 1.4, getZ(), 1, 0, 0, 0, 0);
        hitRound(position(), r, 4, n("shriekDamage"), 0);
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("shriek");
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!validTarget(getTarget()) || distanceToSqr(getTarget()) > 24 * 24) count = 0;
        else if (rest > 0) rest--;
        else if (tickCount % 20 == 0) {
            if (count >= 5) ring(position(), n("shriekRadius"), ParticleTypes.SMOKE);
            countOn();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && count > 0 && (JjkDamage.isTechnique(source) || before - getHealth() >= getMaxHealth() * n("resetShare"))) {
            count = 0;
            rest = 40;
            playSound(SoundEvents.DECORATED_POT_SHATTER, 1.4f, 0.8f);
        }
        return hurt;
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        count = 0;
    }
}
