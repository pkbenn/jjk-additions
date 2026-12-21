package com.jacob.jjk.curse;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Special Grade: a disaster curse born from the fear of volcanoes and wildfire. A hunched basalt brute with a
 * furnace in its chest. Throws fireballs, and slams the ground to make the earth erupt under you.
 */
public class CinderDisasterEntity extends CurseEntity {
    private int fireballCooldown = 50;
    private int eruptionCooldown = 120;
    private int pending = -1;
    private String pendingMove;

    public CinderDisasterEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 80;
    }

    @Override
    public CurseType curseType() {
        return CurseType.CINDER_DISASTER;
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.YELLOW;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("fireball", "eruption");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 525 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 16)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ARMOR, 12)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.7));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) target.igniteForSeconds(5);
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isSealed()) return;
        if (!(level() instanceof ServerLevel sl)) return;
        if (tickCount % 8 == 0) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() * 0.95, getZ(), 2, 0.3, 0.1, 0.3, 0.01);
            sl.sendParticles(ParticleTypes.LAVA, getX(), getY() + getBbHeight() * 0.6, getZ(), 1, 0.4, 0.3, 0.4, 0);
        }
        LivingEntity t = getTarget();
        if (pending > 0) {
            getNavigation().stop();
            if (--pending == 0 && validTarget(t)) {
                if ("fireball".equals(pendingMove)) fireballs(t);
                else erupt(t);
            }
            return;
        }
        if (!validTarget(t)) return;
        double d = distanceToSqr(t);
        if (--eruptionCooldown <= 0 && d < 16 * 16) {
            playAction("eruption");
            pending = 16;
            telegraph(t, 16);
            pendingMove = "eruption";
            eruptionCooldown = 160 + random.nextInt(60);
        } else if (--fireballCooldown <= 0 && d > 16 && d < 30 * 30 && hasLineOfSight(t)) {
            playAction("fireball");
            pending = 9;
            telegraph(t, 9);
            pendingMove = "fireball";
            fireballCooldown = 60 + random.nextInt(30);
        }
    }

    /** Three fireballs in a spread. */
    public void fireballs(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 from = position().add(0, getBbHeight() * 0.75, 0);
        Vec3 aim = t.getEyePosition().subtract(from).normalize();
        Vec3 side = aim.cross(new Vec3(0, 1, 0)).normalize();
        for (int i = -1; i <= 1; i++) {
            Vec3 dir = aim.add(side.scale(i * 0.12)).normalize();
            SmallFireball fb = new SmallFireball(sl, this, dir.scale(1.2));
            fb.setPos(from.add(dir.scale(1.5)));
            sl.addFreshEntity(fb);
        }
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.CINDER_CHARGE.get(), SoundSource.HOSTILE, 1.5f, 1f);
    }

    /** Marks five spots around the target with bubbling lava, then each bursts into a fire column a second later. */
    public void erupt(LivingEntity t) {
        if (!(level() instanceof ServerLevel sl)) return;
        sl.playSound(null, getX(), getY(), getZ(), com.jacob.jjk.registry.ModSounds.CINDER_ERUPT.get(), SoundSource.HOSTILE, 2f, 1f);
        List<Vec3> spots = new ArrayList<>();
        spots.add(ground(sl, t.getX(), t.getZ(), t.getY()));
        for (int i = 0; i < 4; i++) {
            double a = random.nextDouble() * Math.PI * 2, r = 1.8 + random.nextDouble() * 2;
            spots.add(ground(sl, t.getX() + Math.cos(a) * r, t.getZ() + Math.sin(a) * r, t.getY()));
        }
        for (Vec3 p : spots) {
            for (int k = 0; k < 20; k += 4) {
                CurseTasks.later(sl, k + 1, () -> {
                    sl.sendParticles(ParticleTypes.LAVA, p.x, p.y + 0.1, p.z, 2, 0.4, 0.05, 0.4, 0);
                    sl.sendParticles(ParticleTypes.SMOKE, p.x, p.y + 0.1, p.z, 6, 0.5, 0.05, 0.5, 0.01);
                });
            }
            CurseTasks.later(sl, 22, () -> burst(sl, p));
        }
    }

    private void burst(ServerLevel sl, Vec3 p) {
        if (!isAlive()) return;
        Fx.at(sl, FxType.ERUPTION, p, Vec3.ZERO, 1.8f);
        com.jacob.jjk.world.Terrain.groundCrater(sl, p, 1.8, 1.2, this, com.jacob.jjk.world.Terrain.SOFT);
        sl.playSound(null, p.x, p.y, p.z, com.jacob.jjk.registry.ModSounds.CINDER_FIREBALL.get(), SoundSource.HOSTILE, 1.4f, 1f);
        for (LivingEntity e : victims(new AABB(p.x - 1.8, p.y - 0.5, p.z - 1.8, p.x + 1.8, p.y + 4, p.z + 1.8))) {
            e.hurt(damageSources().mobAttack(this), 12);
            e.igniteForSeconds(5);
            e.setDeltaMovement(e.getDeltaMovement().add(0, 0.8, 0));
            e.hurtMarked = true;
        }
    }

    private static Vec3 ground(ServerLevel sl, double x, double z, double nearY) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, nearY + 3, z);
        for (int i = 0; i < 8; i++) {
            if (!sl.getBlockState(m).isAir() && sl.getBlockState(m.above()).isAir()) return new Vec3(x, m.getY() + 1, z);
            m.move(0, -1, 0);
        }
        return new Vec3(x, sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    @Override
    protected void onSealed() {
        pending = -1;
    }
}
