package com.jacob.jjk.curse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.entity.PartEntity;

/** JJK Additions: a hitbox on a big curse's body. Every hit goes to the curse. Offsets turn with the body. */
public class CursePart extends PartEntity<SkilledCurse> {
    private final EntityDimensions size;
    final double side, up, forward;

    CursePart(SkilledCurse parent, float width, float height, double side, double up, double forward) {
        super(parent);
        this.size = EntityDimensions.scalable(width, height);
        this.side = side;
        this.up = up;
        this.forward = forward;
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean isPickable() {
        return !getParent().isInvisible();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return getParent().hurt(source, amount);
    }

    @Override
    public boolean is(Entity e) {
        return this == e || getParent() == e;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
