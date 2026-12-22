package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Special Grade: a fox-court lady from the far side of the End, nine tails fanned behind her. She splits into copies that burn whoever strikes them. Count the tails: the copies only have six. */
public class NineTailedCourtesanEntity extends SkilledCurse {
    public NineTailedCourtesanEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.NINE_TAILED_COURTESAN;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2000, 26, 0.33, 6, 64).add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.PINK;
    }

    private static final EntityDataAccessor<Boolean> FALSE_ONE = SynchedEntityData.defineId(NineTailedCourtesanEntity.class, EntityDataSerializers.BOOLEAN);
    private int splits;
    private final List<NineTailedCourtesanEntity> copies = new ArrayList<>();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FALSE_ONE, false);
    }

    public boolean isCopy() {
        return entityData.get(FALSE_ONE);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("foxfire", 16, 70, 4, 26, ModSounds.EMBER_SWARM, t -> {
            for (int i = 0; i < 3; i++) CurseTasks.later(sl(), 1 + i * 9, () -> {
                if (isAlive() && validTarget(getTarget())) foxfire(floor(getTarget().position()));
            });
        }), new Skill("lash", 14, 60, 0, 5, ModSounds.RIKA_SWEEP, t -> {
            ring(position(), 4.5, ParticleTypes.CRIT);
            hitRound(position(), 4.5, 2.5, n("lashDamage"), 0.4);
        }));
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (anim.equals("lash") && left % 4 == 0) ring(position(), 4.5, ParticleTypes.SOUL_FIRE_FLAME);
    }

    @Override
    protected boolean ready(String anim, LivingEntity t) {
        return !isCopy();
    }

    private void foxfire(Vec3 at) {
        for (int i = 0; i < 4; i++) CurseTasks.later(sl(), 1 + i * 4, () -> ring(at, 1.8, ParticleTypes.SOUL_FIRE_FLAME));
        CurseTasks.later(sl(), 17, () -> {
            if (!isAlive()) return;
            sl().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.6, at.z, 50, 0.5, 0.9, 0.5, 0.06);
            sl().playSound(null, at.x, at.y, at.z, ModSounds.EMBER_POP.get(), SoundSource.HOSTILE, 1.4f, 0.7f);
            hitRound(at, 1.8, 2, n("foxfireDamage"), 0.2);
        });
    }

    /** She and her copies trade places in a ring. */
    public List<NineTailedCourtesanEntity> split() {
        int k = (int) n("copies");
        List<Vec3> spots = new ArrayList<>();
        Vec3 c = position();
        for (int i = 0; i <= k; i++) {
            double a = i * Math.PI * 2 / (k + 1) + random.nextDouble() * 0.5;
            Vec3 f = floor(c.add(Math.cos(a) * 5, 1.5, Math.sin(a) * 5));
            spots.add(Math.abs(f.y - c.y) < 4 ? f : c);
        }
        java.util.Collections.shuffle(spots, new java.util.Random(random.nextLong()));
        jumpTo(spots.remove(0));
        for (Vec3 at : spots) {
            var e = (NineTailedCourtesanEntity) com.jacob.jjk.registry.ModEntities.<NineTailedCourtesanEntity>type(CurseType.NINE_TAILED_COURTESAN).create(level());
            if (e == null) continue;
            e.entityData.set(FALSE_ONE, true);
            e.moveTo(at.x, at.y, at.z, getYRot(), 0);
            BossArena.setLeash(e, BossArena.home(this));
            sl().addFreshEntity(e);
            e.setHealth(Math.max(1, getHealth()));
            e.setTarget(getTarget());
            e.bossBar.setVisible(false);
            copies.add(e);
        }
        playSound(ModSounds.KUCHISAKE_BLINK.get(), 2f, 0.8f);
        for (Vec3 at : spots) sl().sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y + 1.5, at.z, 40, 0.5, 1, 0.5, 0.05);
        return copies;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (isCopy()) {
            if (tickCount > seconds("copySeconds")) vanish();
            return;
        }
        copies.removeIf(Entity::isRemoved);
        float left = getHealth() / getMaxHealth();
        if (splits < 3 && !isServant() && !isSealed() && validTarget(getTarget()) && left < 0.75f - splits * 0.25f) {
            splits++;
            split();
        }
    }

    private void vanish() {
        if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.3, getZ(), 40, 0.3, 0.8, 0.3, 0.05);
        discard();
    }

    /** A copy is only fire in her shape. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!isCopy() || level().isClientSide) return super.hurt(source, amount);
        if (source.getEntity() instanceof CurseEntity c && !c.isServant()) return false;
        if (JjkDamage.credit(source.getEntity()) instanceof ServerPlayer p) {
            p.igniteForSeconds(3);
            p.hurt(JjkDamage.technique(this, this), (float) n("copyBurnDamage"));
        }
        vanish();
        return true;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!isCopy()) return super.doHurtTarget(target);
        playAction("attack");
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return !isCopy() && super.shouldBeSaved();
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("splits", splits);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        splits = tag.getInt("splits");
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        for (var c : List.copyOf(copies)) if (!c.isRemoved()) c.discard();
    }
}
