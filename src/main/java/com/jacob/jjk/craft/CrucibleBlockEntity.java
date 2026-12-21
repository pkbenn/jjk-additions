package com.jacob.jjk.craft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What sits in a Cursed Crucible, and how much cursed energy it has taken so far. Synced so the item shows on top. */
public class CrucibleBlockEntity extends BlockEntity {
    public ItemStack held = ItemStack.EMPTY;
    public float progress;
    /** When something was last taken out (not saved): a held right-click right after shouldn't complain about what's now in hand. */
    long takenAt = -100;

    public CrucibleBlockEntity(BlockPos pos, BlockState state) {
        super(Crucible.BE.get(), pos, state);
    }

    /** 0-1: how far the current infusion has got (0 when idle or finished), for the renderer and the glow. */
    public float fraction() {
        if (level == null || held.isEmpty()) return 0;
        return Crucible.recipe(level, held).map(r -> Math.min(1f, progress / r.value().energy())).orElse(0f);
    }

    void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState s = getBlockState();
            boolean lit = progress > 0;
            if (s.getValue(CrucibleBlock.LIT) != lit) level.setBlock(worldPosition, s.setValue(CrucibleBlock.LIT, lit), 3);
            level.sendBlockUpdated(worldPosition, s, s, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (!held.isEmpty()) tag.put("held", held.save(reg));
        tag.putFloat("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        held = tag.contains("held") ? ItemStack.parseOptional(reg, tag.getCompound("held")) : ItemStack.EMPTY;
        progress = tag.getFloat("progress");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        saveAdditional(t, reg);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
