package com.jacob.jjk.tool.last;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A Veil (a "curtain"): a black dome that falls over an area for a while. Curses inside can't get out, and ordinary
 * mobs outside can't get in. Players pass freely. It's an entity so everyone nearby (and anyone arriving later) sees it.
 */
public class VeilEntity extends Entity {
    public static final float RADIUS = 14;
    public static final int DURATION = 1200, FALL = 40, FADE = 40;

    static final EntityDataAccessor<Float> DATA_RADIUS = SynchedEntityData.defineId(VeilEntity.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Integer> DATA_AGE = SynchedEntityData.defineId(VeilEntity.class, EntityDataSerializers.INT);

    /** Curses that have been inside (and so are kept in); mobs that started inside (they may leave, not come back). */
    private final Set<UUID> keptIn = new HashSet<>(), startedIn = new HashSet<>();
    private boolean primed;

    public VeilEntity(EntityType<? extends VeilEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(DATA_RADIUS, RADIUS);
        b.define(DATA_AGE, 0);
    }

    public float radius() {
        return entityData.get(DATA_RADIUS);
    }

    public int age() {
        return entityData.get(DATA_AGE);
    }

    public void setRadius(float r) {
        entityData.set(DATA_RADIUS, r);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        int age = age() + 1;
        entityData.set(DATA_AGE, age);
        if (age >= DURATION) {
            level().playSound(null, getX(), getY(), getZ(), ModSounds.VEIL_LIFT.get(), SoundSource.PLAYERS, 2f, 1f);
            discard();
            return;
        }
        if (age < FALL) return;   // still coming down
        enforce();
    }

    /** The boundary: a sphere of this radius around the veil's centre. */
    void enforce() {
        float r = radius();
        Vec3 c = position();
        if (!primed) {
            primed = true;
            for (Mob m : level().getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(r))) {
                if (m.position().distanceTo(c) >= r) continue;
                if (m instanceof CurseEntity) keptIn.add(m.getUUID());
                else startedIn.add(m.getUUID());
            }
        }
        // curses that were inside are tracked wherever they went: a knockback or a teleport can't carry one out
        if (level() instanceof net.minecraft.server.level.ServerLevel sl) {
            for (java.util.Iterator<UUID> it = keptIn.iterator(); it.hasNext(); ) {
                Entity e = sl.getEntity(it.next());
                if (!(e instanceof Mob m) || !m.isAlive()) {
                    it.remove();
                    continue;
                }
                Vec3 off = m.position().subtract(c);
                double d = off.length();
                if (d > r - 0.6) push(m, c.add((d < 1e-3 ? new Vec3(1, 0, 0) : off.scale(1 / d)).scale(r - 0.8)), off.normalize(), -1);
            }
        }
        for (Mob m : level().getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(r + 3))) {
            Vec3 off = m.position().subtract(c);
            double d = off.length();
            Vec3 dir = d < 1e-3 ? new Vec3(1, 0, 0) : off.scale(1 / d);
            if (m instanceof CurseEntity) {
                if (d < r - 0.5) keptIn.add(m.getUUID());
            } else {
                if (startedIn.contains(m.getUUID())) {
                    if (d > r + 0.5) startedIn.remove(m.getUUID());
                    continue;
                }
                if (d < r + 0.6) push(m, c.add(dir.scale(r + 0.8)), dir, 1);
            }
        }
    }

    /** Put it back on its side of the curtain and stop it pushing through (sign -1 = keep in, 1 = keep out). */
    private static void push(Mob m, Vec3 to, Vec3 dir, int sign) {
        m.teleportTo(to.x, m.getY(), to.z);
        Vec3 v = m.getDeltaMovement();
        double along = v.x * dir.x + v.z * dir.z;
        if (along * sign < 0) m.setDeltaMovement(v.x - dir.x * along + dir.x * 0.1 * sign, v.y, v.z - dir.z * along + dir.z * 0.1 * sign);
        m.getNavigation().stop();
        m.hurtMarked = true;
    }

    public static boolean inside(Entity e, VeilEntity v) {
        return e.position().distanceTo(v.position()) < v.radius();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(radius() + 2);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        double r = radius() + 128;
        return d < r * r;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        entityData.set(DATA_AGE, t.getInt("Age"));
        if (t.contains("Radius")) entityData.set(DATA_RADIUS, t.getFloat("Radius"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("Age", age());
        t.putFloat("Radius", radius());
    }
}
