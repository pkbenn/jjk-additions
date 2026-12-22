package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 1 yokai (not from the series): the pale thing writhing at the far end of the field at noon. Look at it too long and your own body stops making sense. */
public class KunekuneEntity extends SkilledCurse {
    public KunekuneEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.KUNEKUNE;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(480, 24, 0.24, 4, 48);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("whip", 12, 60, 0, 6, ModSounds.NECK_LUNGE, t -> {
            if (near(t, 6)) hit(t, n("whipDamage"));
        }));
    }

    /** Is this player watching it from afar? Up close it's only a curse: you can look at what you're fighting. */
    public boolean watchedBy(Player p) {
        double range = n("stareRange"), d = p.distanceTo(this);
        if (d < 6 || d > range || !validTarget(p)) return false;
        Vec3 to = position().add(0, getBbHeight() * 0.6, 0).subtract(p.getEyePosition()).normalize();
        return p.getLookAngle().dot(to) > 0.985 && p.hasLineOfSight(this);
    }

    /** Half a second of watching (or not). */
    public void stare(ServerPlayer p, boolean watching) {
        var d = p.getPersistentData();
        int s = watching ? d.getInt("jjk_kunekune") + 10 : 0;
        if (s >= seconds("stareSeconds")) {
            s = 0;
            p.addEffect(new MobEffectInstance(com.jacob.jjk.registry.ModEffects.REVERSED, seconds("reverseSeconds"), 0, false, true), this);
            p.playNotifySound(ModSounds.CORRUPTION_WHISPER.get(), SoundSource.HOSTILE, 1.4f, 0.7f);
            setTarget(p);
        } else if (s > 0) p.playNotifySound(ModSounds.CORRUPTION_WHISPER.get(), SoundSource.HOSTILE, 0.4f, 0.6f + s * 0.01f);
        d.putInt("jjk_kunekune", s);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 10 != 0 || isSealed() || isServant()) return;
        for (ServerPlayer p : sl().players()) if (p.distanceToSqr(this) < 64 * 64) stare(p, watchedBy(p));
    }
}
