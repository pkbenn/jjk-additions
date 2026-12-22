package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 2 yokai (not from the series): a blind old man with eyes in his palms. He hunts what he hears. Sneak, or stand still, and you are not there. */
public class TenomeEntity extends SkilledCurse {
    public TenomeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.TENOME;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(320, 20, 0.31, 2, 32);
    }

    private int quiet;

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("palm", 10, 60, 0, 3.5, ModSounds.SWING_HEAVY, t -> {
            if (!near(t, 2.2)) return;
            hit(t, n("palmDamage"));
            push(t, t.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.3, 0));
        }));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.removeAllGoals(g -> !(g instanceof HurtByTargetGoal));   // no eyes to notice you with
    }

    /** Did this player just make a noise he can hear? */
    public boolean hears(Player p) {
        double range = n("hearing"), d = p.distanceTo(this);
        if (!validTarget(p) || d > range) return false;
        if (d < 2.5 && !p.isShiftKeyDown()) return true;
        boolean jumped = !p.onGround() && !p.isInWater() && !p.getAbilities().flying && p.getDeltaMovement().y > 0.1;
        return p.isSprinting() || jumped || p.swinging || p.isUsingItem() && !p.isShiftKeyDown();
    }

    public void listen(List<? extends Player> players) {
        Player loud = null;
        for (Player p : players) if (hears(p) && (loud == null || p.distanceToSqr(this) < loud.distanceToSqr(this))) loud = p;
        if (loud != null) {
            quiet = 0;
            if (getTarget() != loud) setTarget(loud);
        } else if (getTarget() instanceof Player t && !isServant()) {
            boolean still = t.isShiftKeyDown() || t.getDeltaMovement().horizontalDistanceSqr() < 0.001 && t.onGround();
            quiet = still ? quiet + 5 : 0;
            if (quiet >= seconds("forgetSeconds")) {
                quiet = 0;
                setTarget(null);
                setLastHurtByMob(null);
                getNavigation().moveTo(t.getX() + random.nextInt(9) - 4, t.getY(), t.getZ() + random.nextInt(9) - 4, 0.8);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 5 == 0 && !isServant()) listen(sl().players());
    }
}
