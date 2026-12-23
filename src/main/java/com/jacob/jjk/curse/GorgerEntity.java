package com.jacob.jjk.curse;

import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Grade 3, in a slime's body: it eats whatever is lying around and splits like a slime. One piece carries everything
 * eaten and hands it on when it dies; the last one drops it all. However it leaves the world, what it ate stays.
 */
public class GorgerEntity extends CursedMob {
    private static final EntityDataAccessor<Integer> DATA_SIZE = SynchedEntityData.defineId(GorgerEntity.class, EntityDataSerializers.INT);
    private static final int WHOLE = 4;

    private final List<ItemStack> eaten = new ArrayList<>();
    /** Shared by every piece of the same one. */
    private UUID brood = getUUID();
    private Vec3 lastGround;

    public GorgerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        moveControl = new Hop();
    }

    @Override
    public CurseType curseType() {
        return CurseType.GORGER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(124, 10, 0.35, 0, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SIZE, WHOLE);
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    // ---------------------------------------------------------------- size

    /** A slime's sizes: 4, 2, 1. */
    public int size() {
        return entityData.get(DATA_SIZE);
    }

    public boolean whole() {
        return size() >= WHOLE;
    }

    /** A piece: a quarter of the health for each halving, and a weaker bite. */
    private void piece(int size) {
        entityData.set(DATA_SIZE, size);
        double share = size / (double) WHOLE;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttributeBaseValue(Attributes.MAX_HEALTH) * share * share);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(getAttributeBaseValue(Attributes.ATTACK_DAMAGE) * (0.3 + 0.7 * share));
        xpReward = 0;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return super.getDefaultDimensions(pose).scale(size() / (float) WHOLE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (DATA_SIZE.equals(key)) refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    /** Gets about in hops, like a slime. */
    class Hop extends MoveControl {
        private int delay;

        Hop() {
            super(GorgerEntity.this);
        }

        @Override
        public void tick() {
            if (operation != Operation.MOVE_TO) {
                mob.setZza(0);
                return;
            }
            operation = Operation.WAIT;
            mob.setYRot(rotlerp(mob.getYRot(), (float) (Mth.atan2(wantedZ - mob.getZ(), wantedX - mob.getX()) * Mth.RAD_TO_DEG) - 90, 90));
            if (mob.onGround() && --delay > 0 && !mob.isInWater()) {   // gathering itself for the next one
                mob.setSpeed(0);
                mob.setZza(0);
                return;
            }
            mob.setSpeed((float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
            if (!mob.onGround()) return;
            delay = 5 + random.nextInt(mob.getTarget() == null ? 14 : 5);
            mob.getJumpControl().jump();
            mob.playSound(size() > 1 ? SoundEvents.SLIME_JUMP : SoundEvents.SLIME_JUMP_SMALL, 0.2f * size(), 0.7f);
        }
    }

    // ---------------------------------------------------------------- eating

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (onGround()) lastGround = position();
        if (tickCount % 10 == 0 && !isServant() && !isSealed() && EventHooks.canEntityGrief(level(), this)) eat();
    }

    public void eat() {
        for (ItemEntity i : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(n("eatBlocks")))) {
            if (eaten.size() >= n("stomach")) return;
            if (i.getClass() != ItemEntity.class || !i.isAlive() || i.hasPickUpDelay() || i.getTarget() != null || i.getItem().isEmpty() || !hasLineOfSight(i)) continue;
            sl().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, i.getItem()), i.getX(), i.getY() + 0.2, i.getZ(), 8, 0.1, 0.1, 0.1, 0.08);
            eaten.add(i.getItem().copy());
            i.discard();
            setPersistenceRequired();   // it isn't going anywhere with your things
            playSound(SoundEvents.GENERIC_EAT, 0.6f, 0.6f);
        }
    }

    public List<ItemStack> stomach() {
        return eaten;
    }

    private void spill() {
        Vec3 at = lastGround != null && getY() < level().getMinBuildHeight() ? lastGround : position();   // (never into the void)
        for (ItemStack s : eaten) {
            ItemEntity i = new ItemEntity(level(), at.x, at.y + 0.3, at.z, s);
            i.setDefaultPickUpDelay();
            i.setUnlimitedLifetime();
            level().addFreshEntity(i);
        }
        eaten.clear();
    }

    /** Killed, it splits, and what it ate passes to another piece. Gone any other way (despawned, absorbed, peaceful), it leaves it behind. */
    @Override
    public void remove(RemovalReason reason) {
        if (level().isClientSide || isRemoved() || !reason.shouldDestroy()) {
            super.remove(reason);
            return;
        }
        List<GorgerEntity> heirs = new ArrayList<>();
        if (reason == RemovalReason.KILLED && !isServant()) {
            if (size() > 1) split(heirs);
            if (heirs.isEmpty() && !eaten.isEmpty())
                heirs.addAll(level().getEntitiesOfClass(GorgerEntity.class, getBoundingBox().inflate(64), g -> g != this && g.isAlive() && !g.isServant() && g.brood.equals(brood)));
        }
        if (!heirs.isEmpty() && !eaten.isEmpty()) {
            heirs.get(0).eaten.addAll(eaten);
            heirs.get(0).setPersistenceRequired();
            eaten.clear();
        } else spill();
        super.remove(reason);
    }

    private void split(List<GorgerEntity> born) {
        List<Mob> pieces = new ArrayList<>();
        for (int i = 2 + random.nextInt(3); i > 0; i--) {
            GorgerEntity g = (GorgerEntity) getType().create(level());
            if (g == null) continue;
            g.piece(size() / 2);
            g.brood = brood;
            g.lastGround = lastGround;
            if (isPersistenceRequired()) g.setPersistenceRequired();
            g.moveTo(getX() + ((i % 2) - 0.5) * getBbWidth() / 2, getY() + 0.5, getZ() + ((i / 2) % 2 - 0.5) * getBbWidth() / 2, random.nextFloat() * 360, 0);
            pieces.add(g);
        }
        if (EventHooks.onMobSplit(this, pieces).isCanceled()) return;
        for (Mob m : pieces) {
            if (!level().addFreshEntity(m)) continue;
            born.add((GorgerEntity) m);
            if (getTarget() != null) m.setTarget(getTarget());
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Size", size());
        tag.putUUID("Brood", brood);
        ListTag list = new ListTag();
        for (ItemStack s : eaten) list.add(s.save(registryAccess()));
        tag.put("Eaten", list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Size")) entityData.set(DATA_SIZE, tag.getInt("Size"));
        if (tag.hasUUID("Brood")) brood = tag.getUUID("Brood");
        eaten.clear();
        for (Tag t : tag.getList("Eaten", Tag.TAG_COMPOUND)) ItemStack.parse(registryAccess(), t).ifPresent(eaten::add);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SLIME_DEATH;
    }
}
