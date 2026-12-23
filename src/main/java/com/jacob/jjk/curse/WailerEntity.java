package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.protect.JoinProtection;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Grade 3, in a creeper's body: it screams itself apart. No block is hurt; what's left hangs in the air and drinks cursed energy. */
public class WailerEntity extends CursedMob {
    private static final EntityDataAccessor<Boolean> DATA_SWELLING = SynchedEntityData.defineId(WailerEntity.class, EntityDataSerializers.BOOLEAN);

    private int swell, oldSwell;

    public WailerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.WAILER;
    }

    @Override
    public EntityType<? extends Mob> base() {
        return EntityType.CREEPER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(120, 10, 0.25, 0, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SWELLING, false);
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(2, new Swell());
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    /** Like a creeper: it only walks up to you. */
    @Override
    public boolean doHurtTarget(Entity target) {
        return true;
    }

    /** A creeper's own rule: starts within 3 blocks, gives up past 7 or out of sight. */
    class Swell extends Goal {
        Swell() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !isSealed() && validTarget(getTarget()) && distanceToSqr(getTarget()) < 9;
        }

        @Override
        public boolean canContinueToUse() {
            return !isSealed() && validTarget(getTarget()) && distanceToSqr(getTarget()) <= 49 && getSensing().hasLineOfSight(getTarget());
        }

        @Override
        public void start() {
            getNavigation().stop();
            entityData.set(DATA_SWELLING, true);
            playSound(ModSounds.WAILER_CRY.get(), 1.4f, 1);
            telegraph(getTarget(), fuse() - swell);
        }

        @Override
        public void stop() {
            entityData.set(DATA_SWELLING, false);
        }
    }

    private static int fuse() {
        return CurseNumbers.ticks("wailer.fuseSeconds");
    }

    /** How far it has swollen, 0 to 1 (the client draws it). */
    public float swelling(float partial) {
        return Mth.lerp(partial, oldSwell, swell) / fuse();
    }

    @Override
    public void tick() {
        super.tick();
        if (!isAlive()) return;
        oldSwell = swell;
        swell = Mth.clamp(swell + (entityData.get(DATA_SWELLING) ? 1 : -1), 0, fuse());
        if (swell >= fuse() && !level().isClientSide) burst();
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        entityData.set(DATA_SWELLING, false);
        swell = 0;
    }

    public void burst() {
        ServerLevel sl = sl();
        Vec3 at = position();
        double r = n("blastRadius");
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2f, 0.75f);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        for (LivingEntity e : victims(new AABB(at, at).inflate(r)))
            if (e.distanceToSqr(at) <= r * r && hasLineOfSight(e)) hit(e, n("blastDamage"));
        cloud(sl, at, master());
        onSealed();
        if (!isServant()) discard();   // (one that serves someone pulls itself together again)
    }

    /** What's left of it: stand in it and it drinks your cursed energy. */
    static void cloud(ServerLevel sl, Vec3 at, ServerPlayer master) {
        int ticks = CurseNumbers.ticks("wailer.cloudSeconds");
        double r = CurseNumbers.get("wailer.cloudRadius");
        AreaEffectCloud c = new AreaEffectCloud(sl, at.x, at.y, at.z);
        c.setRadius((float) r);
        c.setWaitTime(0);
        c.setDuration(ticks);
        c.setParticle(ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, 0xB07A4FD0));
        sl.addFreshEntity(c);
        for (int i = 10; i <= ticks; i += 10) CurseTasks.later(sl, i, () -> drain(sl, at, r, master));
    }

    /** Half a second of it. */
    public static void drain(ServerLevel sl, Vec3 at, double r, ServerPlayer master) {
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(at, at).inflate(r, 2, r))) {
            if (p == master || p.isCreative() || p.isSpectator() || JoinProtection.isProtected(p) || p.position().subtract(at).horizontalDistance() > r) continue;
            var d = Sorcery.data(p);
            d.energy = (float) Math.max(0, d.energy - d.maxEnergy() * CurseNumbers.get("wailer.cloudDrain") / 2);
            Sorcery.sync(p);
        }
    }
}
