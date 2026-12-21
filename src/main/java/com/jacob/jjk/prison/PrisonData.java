package com.jacob.jjk.prison;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Players held in the Prison Realm, and which cells have been grown. Saved with the overworld. */
public class PrisonData extends SavedData {
    public static final String NAME = "jjk_prison";

    public static class Prisoner {
        public UUID uuid;
        public String name = "";
        public UUID cube;
        public boolean special;
        public long sealedAt;
        /** Game time they're let out, or -1 for Special Grades (held until they break out or are released). */
        public long releaseAt = -1;
        public int cell;
        public String originDim = "minecraft:overworld";
        public Vec3 origin = Vec3.ZERO;
        /** Break the Seal: phases won (0..3), and no new attempt before this time. */
        public int progress;
        public long lockoutUntil;
        /** Where the cube was last seen (holder or dropped item), and when. */
        public String cubeDim = "";
        public Vec3 cubePos = Vec3.ZERO;
        public long cubeSeen = -1;
        /** Released while offline: put them here when they log back in. */
        public boolean pending;
        public String pendingDim = "";
        public Vec3 pendingPos = Vec3.ZERO;

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putUUID("uuid", uuid);
            t.putString("name", name);
            if (cube != null) t.putUUID("cube", cube);
            t.putBoolean("special", special);
            t.putLong("sealedAt", sealedAt);
            t.putLong("releaseAt", releaseAt);
            t.putInt("cell", cell);
            t.putString("originDim", originDim);
            vec(t, "origin", origin);
            t.putInt("progress", progress);
            t.putLong("lockoutUntil", lockoutUntil);
            t.putString("cubeDim", cubeDim);
            vec(t, "cubePos", cubePos);
            t.putLong("cubeSeen", cubeSeen);
            t.putBoolean("pending", pending);
            t.putString("pendingDim", pendingDim);
            vec(t, "pendingPos", pendingPos);
            return t;
        }

        static Prisoner load(CompoundTag t) {
            Prisoner p = new Prisoner();
            p.uuid = t.getUUID("uuid");
            p.name = t.getString("name");
            p.cube = t.hasUUID("cube") ? t.getUUID("cube") : null;
            p.special = t.getBoolean("special");
            p.sealedAt = t.getLong("sealedAt");
            p.releaseAt = t.getLong("releaseAt");
            p.cell = t.getInt("cell");
            p.originDim = t.getString("originDim");
            p.origin = vec(t, "origin");
            p.progress = t.getInt("progress");
            p.lockoutUntil = t.getLong("lockoutUntil");
            p.cubeDim = t.getString("cubeDim");
            p.cubePos = vec(t, "cubePos");
            p.cubeSeen = t.getLong("cubeSeen");
            p.pending = t.getBoolean("pending");
            p.pendingDim = t.getString("pendingDim");
            p.pendingPos = vec(t, "pendingPos");
            return p;
        }
    }

    public final Map<UUID, Prisoner> prisoners = new LinkedHashMap<>();
    public final Set<Integer> built = new HashSet<>();

    public Prisoner byCube(UUID cube) {
        if (cube == null) return null;
        for (Prisoner p : prisoners.values()) if (cube.equals(p.cube) && !p.pending) return p;
        return null;
    }

    /** The lowest cell nobody is using. */
    public int freeCell() {
        Set<Integer> used = new HashSet<>();
        for (Prisoner p : prisoners.values()) used.add(p.cell);
        int i = 0;
        while (used.contains(i)) i++;
        return i;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Prisoner p : prisoners.values()) list.add(p.save());
        tag.put("prisoners", list);
        tag.putIntArray("built", built.stream().mapToInt(Integer::intValue).toArray());
        return tag;
    }

    static PrisonData load(CompoundTag tag, HolderLookup.Provider provider) {
        PrisonData d = new PrisonData();
        for (Tag t : tag.getList("prisoners", Tag.TAG_COMPOUND)) {
            Prisoner p = Prisoner.load((CompoundTag) t);
            d.prisoners.put(p.uuid, p);
        }
        for (int i : tag.getIntArray("built")) d.built.add(i);
        return d;
    }

    public static PrisonData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PrisonData::new, PrisonData::load, null), NAME);
    }

    static void vec(CompoundTag t, String k, Vec3 v) {
        t.putDouble(k + "X", v.x);
        t.putDouble(k + "Y", v.y);
        t.putDouble(k + "Z", v.z);
    }

    static Vec3 vec(CompoundTag t, String k) {
        return new Vec3(t.getDouble(k + "X"), t.getDouble(k + "Y"), t.getDouble(k + "Z"));
    }
}
