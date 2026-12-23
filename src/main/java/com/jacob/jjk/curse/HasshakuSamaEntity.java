package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 1 yokai (not from the series): eight feet of white dress and a wide hat. She chooses one of you and comes back for three nights. Soul fire keeps her off; killing her ends it. */
public class HasshakuSamaEntity extends SkilledCurse {
    public HasshakuSamaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.HASSHAKU_SAMA;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(520, 26, 0.3, 4, 48);
    }

    public static final String MARK = "jjk_hasshaku";

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("reach", 16, 80, 2, 9, ModSounds.KUCHISAKE_WHISPER, t -> {
            if (!near(t, 8)) return;
            hit(t, n("reachDamage"));
            push(t, position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.25, 0));
        }));
    }

    @Override
    public void setTarget(LivingEntity t) {
        super.setTarget(t);
        if (t instanceof ServerPlayer p && !isServant() && validTarget(p)) mark(p);
    }

    public void mark(ServerPlayer p) {
        if (p.getPersistentData().contains(MARK)) return;
        p.getPersistentData().putInt(MARK, (int) n("nights") - 1);
        Sorcery.title(p, Component.literal("\"Po... po... po...\"").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC),
                Component.literal("She has chosen you. Soul fire keeps her away.").withStyle(ChatFormatting.GRAY));
    }

    /** Soul fire, lanterns or torches near someone: she won't come close. */
    public static boolean warded(Player p) {
        int r = (int) CurseNumbers.get("hasshaku_sama.wardRadius");
        return BlockPos.findClosestMatch(p.blockPosition(), r, Math.min(r, 4), b -> p.level().getBlockState(b).is(BlockTags.PIGLIN_REPELLENTS)).isPresent();
    }

    /** Nightfall for someone she chose: one of the nights is used up, and she comes. */
    public static HasshakuSamaEntity nightfall(ServerLevel sl, ServerPlayer p) {
        var d = p.getPersistentData();
        if (!d.contains(MARK) || !Kenjaku.atRisk(p)) return null;
        int left = d.getInt(MARK);
        if (left <= 0) {
            d.remove(MARK);
            return null;
        }
        d.putInt(MARK, left - 1);
        if (!(WildBosses.appear(sl, p, CurseType.HASSHAKU_SAMA, 18) instanceof HasshakuSamaEntity h)) return null;
        Surprise.came(p);
        return h;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isServant() || tickCount % 20 != 0) return;
        if (getTarget() instanceof Player p && warded(p)) {
            boolean hurtFromInside = getLastHurtByMob() == p && tickCount - getLastHurtByMobTimestamp() < 40;
            setTarget(null);
            getNavigation().stop();
            if (hurtFromInside || distanceToSqr(p) < 25) leave();   // no picking her off from behind the flames
        } else if (level().dimensionType().hasSkyLight() && level().isDay() && !validTarget(getTarget())) leave();
    }

    private void leave() {
        sl().sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1.5, getZ(), 60, 0.4, 1.2, 0.4, 0.02);
        playSound(ModSounds.KUCHISAKE_BLINK.get(), 1.2f, 0.6f);
        discard();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) for (ServerPlayer p : sl.players()) if (p.distanceToSqr(this) < 64 * 64) p.getPersistentData().remove(MARK);
    }
}
