package com.jacob.jjk.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/** Remembers whose barrier this is, and registers it with {@link Concealment} while it's loaded. */
public class ConcealmentBarrierBlockEntity extends BlockEntity {
    UUID owner;
    String ownerName = "";

    public ConcealmentBarrierBlockEntity(BlockPos pos, BlockState state) {
        super(ModWorld.CONCEALMENT_BARRIER.get(), pos, state);
    }

    public void setOwner(Player p) {
        owner = p.getUUID();
        ownerName = p.getGameProfile().getName();
        setChanged();
        Concealment.loaded(level, worldPosition, owner);
    }

    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null) Concealment.loaded(level, worldPosition, owner);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) Concealment.unloaded(level, worldPosition);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level != null) Concealment.unloaded(level, worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
    }
}
