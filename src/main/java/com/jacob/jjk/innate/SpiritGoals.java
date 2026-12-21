package com.jacob.jjk.innate;

import com.jacob.jjk.curse.CurseEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** AI for curses released by Cursed Spirit Manipulation: stay near the master, fight what threatens them. */
public final class SpiritGoals {
    static boolean usable(LivingEntity t) {
        return t != null && t.isAlive() && !(t instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /** Walk to the master; pulled back through the dark if left far behind. */
    public static class Follow extends Goal {
        final CurseEntity c;
        int repath;

        public Follow(CurseEntity c) {
            this.c = c;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            ServerPlayer m = c.master();
            return m != null && c.getTarget() == null && c.distanceToSqr(m) > 36;
        }

        @Override
        public void start() {
            repath = 0;
        }

        @Override
        public void stop() {
            c.getNavigation().stop();
        }

        @Override
        public void tick() {
            ServerPlayer m = c.master();
            if (m == null) return;
            if (c.distanceToSqr(m) > 28 * 28 && m.level() == c.level()) {
                Vec3 at = m.position().add(c.getRandom().nextDouble() * 3 - 1.5, 0, c.getRandom().nextDouble() * 3 - 1.5);
                c.teleportTo(at.x, at.y, at.z);
                if (c.level() instanceof ServerLevel sl) com.jacob.jjk.fx.Fx.at(sl, com.jacob.jjk.fx.FxType.SPIRIT_RELEASE, at, m.getLookAngle(), c.getBbHeight());
                c.getNavigation().stop();
                return;
            }
            if (--repath <= 0) {
                repath = 5;
                c.getNavigation().moveTo(m.getX(), m.getY(), m.getZ(), 1.15);
            }
        }
    }

    /** Targets: whatever hurt the master, whatever the master is fighting, and monsters closing in on them. */
    public static class Guard extends TargetGoal {
        final CurseEntity c;
        LivingEntity pick;

        public Guard(CurseEntity c) {
            super(c, false, false);
            this.c = c;
        }

        @Override
        public boolean canUse() {
            ServerPlayer o = c.master();
            if (o == null || c.tickCount % 5 != 0) return false;
            LivingEntity t = null;
            if (usable(o.getLastHurtByMob()) && o.tickCount - o.getLastHurtByMobTimestamp() < 200) t = o.getLastHurtByMob();
            else if (usable(o.getLastHurtMob()) && o.tickCount - o.getLastHurtMobTimestamp() < 200) t = o.getLastHurtMob();
            else {
                for (Mob m : c.level().getEntitiesOfClass(Mob.class, o.getBoundingBox().inflate(14),
                        m -> m instanceof Enemy && m.isAlive() && !c.friendlyTo(m) && (m.getTarget() == o || c.friendlyTo(m.getTarget())))) {
                    t = m;
                    break;
                }
            }
            if (t == null || c.friendlyTo(t) || t.distanceToSqr(c) > 32 * 32) return false;
            pick = t;
            return true;
        }

        @Override
        public void start() {
            c.setTarget(pick);
            super.start();
        }

        @Override
        protected double getFollowDistance() {
            return 32;
        }
    }

    private SpiritGoals() {}
}
