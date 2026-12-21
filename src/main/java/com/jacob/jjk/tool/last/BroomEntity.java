package com.jacob.jjk.tool.last;

import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Momo's broom, being ridden. The rider's own client flies it (like a boat): hold forward to fly where you look.
 * Flying costs cursed energy; with none left it only glides down. Get off (sneak) and it's back in your inventory.
 */
public class BroomEntity extends Entity {
    public static final double SPEED = 0.6, GLIDE = 0.35;
    /** Cursed energy per second while airborne. */
    public static final float DRAIN = 3f;

    /** Client-only: does the local rider have cursed energy to spend? Set by the client setup. */
    public static java.util.function.BooleanSupplier clientHasEnergy = () -> true;

    /** Client-only: the trail behind a flying broom (set by the client setup). Runs for everyone who can see it. */
    public static java.util.function.Consumer<BroomEntity> clientTrail = b -> {};

    private ItemStack item = ItemStack.EMPTY;

    public BroomEntity(EntityType<? extends BroomEntity> type, Level level) {
        super(type, level);
    }

    public void setItem(ItemStack s) {
        item = s.copyWithCount(1);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {}

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    public void tick() {
        super.tick();
        LivingEntity rider = getControllingPassenger();
        if (level().isClientSide) clientTrail.accept(this);
        if (!level().isClientSide) {
            if (rider == null) {   // nobody on it: back to being an item
                if (tickCount > 5) returnToOwner(null);
                return;
            }
            rider.fallDistance = 0;
            fallDistance = 0;
            if (tickCount % 20 == 1) com.jacob.jjk.fx.Fx.on(rider, com.jacob.jjk.fx.FxType.STANCE_SYNC, com.jacob.jjk.fx.AnimIds.BROOM_RIDE);
            if (rider instanceof ServerPlayer sp && !onGround() && tickCount % 20 == 0) {
                SorcererData d = Sorcery.data(sp);
                d.energy = Math.max(0, d.energy - DRAIN);
            }
        }
        if (isControlledByLocalInstance() && rider instanceof Player p) {
            fly(p);
            move(MoverType.SELF, getDeltaMovement());
        } else if (!isControlledByLocalInstance()) {
            setDeltaMovement(Vec3.ZERO);
        }
    }

    /** Steering: look where you want to go and hold forward. No energy: you can only glide down. */
    private void fly(Player p) {
        setYRot(p.getYRot());
        setXRot(p.getXRot());
        boolean energy = clientHasEnergy.getAsBoolean();
        Vec3 look = p.getLookAngle();
        double fwd = Mth.clamp(p.zza, -0.4f, 1f);
        Vec3 target;
        if (energy) {
            target = look.scale(fwd * SPEED);
            if (Math.abs(fwd) < 0.05) target = new Vec3(0, Math.sin(tickCount * 0.1) * 0.01, 0);   // hover
        } else {
            Vec3 flat = new Vec3(look.x, 0, look.z).normalize();
            target = flat.scale(Math.max(0, fwd) * GLIDE).add(0, -0.12, 0);
        }
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.add(target.subtract(v).scale(0.12)));
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide) {
            com.jacob.jjk.fx.Fx.on(passenger, com.jacob.jjk.fx.FxType.CAST_ANIM, -1);   // off the broom: stand back up
            returnToOwner(passenger instanceof Player p ? p : null);
        }
    }

    /** Give the broom back (or drop it if their pockets are full) and disappear. */
    void returnToOwner(Player p) {
        if (isRemoved()) return;
        ItemStack s = item.isEmpty() ? new ItemStack(ModItems.MOMO_BROOM.get()) : item;
        if (p == null || !p.getInventory().add(s)) spawnAtLocation(s);
        discard();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
        // a player's seat point is 0.6 above their feet: this puts their hips on the handle (drawn 0.35 up) with the legs hanging
        return new Vec3(0, 0.2, 0);
    }

    @Override
    public boolean canCollideWith(Entity e) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty() && passenger instanceof Player;
    }

    @Override
    public boolean shouldRiderSit() {
        return false;   // the broom_ride animation poses the legs instead of the vanilla sitting pose
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        if (t.contains("Item")) item = ItemStack.parseOptional(registryAccess(), t.getCompound("Item"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        if (!item.isEmpty()) t.put("Item", item.save(registryAccess()));
    }

    /** Right-click with the broom item: get on. */
    public static boolean mount(ServerPlayer sp, ItemStack stack) {
        SorcererData d = Sorcery.data(sp);
        if (d.restriction == Restriction.PHYSICAL) {
            Sorcery.bar(sp, "It needs cursed energy to fly, and you have none.", net.minecraft.ChatFormatting.GRAY);
            return false;
        }
        if (sp.isPassenger()) return false;
        BroomEntity b = com.jacob.jjk.registry.ModEntities.BROOM.get().create(sp.serverLevel());
        if (b == null) return false;
        b.setItem(stack);
        b.moveTo(sp.getX(), sp.getY() + 0.2, sp.getZ(), sp.getYRot(), 0);
        sp.serverLevel().addFreshEntity(b);
        if (!sp.startRiding(b, true)) {
            b.discard();
            return false;
        }
        stack.shrink(1);
        com.jacob.jjk.fx.Fx.on(sp, com.jacob.jjk.fx.FxType.BROOM_MOUNT);
        com.jacob.jjk.fx.Fx.on(sp, com.jacob.jjk.fx.FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.BROOM_RIDE);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), com.jacob.jjk.registry.ModSounds.BROOM_MOUNT.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1f);
        return true;
    }
}
