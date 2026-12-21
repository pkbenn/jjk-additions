package com.jacob.jjk.world;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Blocks broken by techniques, and their healing. Every block a technique breaks is remembered (saved with the world,
 * so a restart doesn't lose them) and rebuilt after a delay, bottom layer first, a few hundred a tick at most. Breaking
 * respects protection: a player's blast fires the normal block-break event, so spawn protection and claim mods can stop
 * it, and a curse's blast needs mobGriefing. Block entities (chests, furnaces...), fluids, two-part blocks and
 * unbreakable blocks are never touched, so nothing is ever lost.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Terrain {
    /** A break needs a hardness at most this to go (stone is 1.5, deepslate 3, obsidian 50). */
    public static final float SOFT = 2.0f, STONE = 3.5f, ANY = 60f;

    // ---------------------------------------------------------------- breaking

    /** Who is responsible for a blast: the player behind it (their shikigami, puppet or mech count), or null. */
    static ServerPlayer player(Entity cause) {
        return com.jacob.jjk.sorcery.JjkDamage.credit(cause);
    }

    /** May this block go? Never changes anything. */
    public static boolean breakable(ServerLevel level, BlockPos pos, BlockState state, float maxHardness) {
        if (level.dimension() == com.jacob.jjk.domain.Domains.DIM) return false;   // a domain's inside is the caster's: nothing breaks it
        if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity()) return false;
        float h = state.getDestroySpeed(level, pos);
        if (h < 0 || h > maxHardness) return false;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || state.hasProperty(BlockStateProperties.BED_PART)) return false;
        return !"jjk".equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());   // barriers, seals...
    }

    /** Protection: a player's blast must pass spawn protection and the break event (claim mods); a mob's needs mobGriefing. */
    static boolean allowed(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer p, Entity cause) {
        if (p != null) {
            if (!level.mayInteract(p, pos)) return false;
            return !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, p)).isCanceled();
        }
        return cause == null || level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    /**
     * Break one block for a technique if everything allows it. permanent = Hollow Purple with healing off.
     * Returns true if it went.
     */
    public static boolean breakAt(ServerLevel level, BlockPos pos, Entity cause, float maxHardness, boolean purple) {
        if (!ServerConfig.get(ServerConfig.TERRAIN_BREAKS, true) || !level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!breakable(level, pos, state, maxHardness)) return false;
        if (!allowed(level, pos, state, player(cause), cause)) return false;
        boolean heals = ServerConfig.get(ServerConfig.TERRAIN_HEALS, true) && (!purple || ServerConfig.get(ServerConfig.PURPLE_HEALS, false));
        if (heals) data(level).add(pos.immutable(), state, level.getGameTime() + ServerConfig.get(ServerConfig.HEAL_SECONDS, 60) * 20L);
        // 2|16: tell clients, skip neighbour updates, so a blast can't cascade into falling sand, popped torches, etc.
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
        return true;
    }

    /**
     * A crater: a bowl of radius r (horizontal) and depth d around c, with a ragged edge. The clients get the debris
     * effect first (they read the blocks before they vanish), so even with breaking off the blast still throws rock.
     * Returns how many blocks broke.
     */
    public static int crater(ServerLevel level, Vec3 c, double r, double d, Entity cause, float maxHardness) {
        Fx.at(level, FxType.CRATER, c, new Vec3(d, maxHardness, 0), (float) r, 96);
        if (!ServerConfig.get(ServerConfig.TERRAIN_BREAKS, true)) return 0;
        int budget = ServerConfig.get(ServerConfig.MAX_BLOCKS_PER_BLAST, 600), broken = 0;
        var rand = level.getRandom();
        int ir = Mth.ceil(r), id = Mth.ceil(d);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockPos base = BlockPos.containing(c);
        for (int dy = id; dy >= -id && broken < budget; dy--) {
            for (int dx = -ir; dx <= ir && broken < budget; dx++) {
                for (int dz = -ir; dz <= ir && broken < budget; dz++) {
                    double k = (dx * dx + dz * dz) / (r * r) + (dy * dy) / (d * d);
                    double edge = 0.82 + rand.nextDouble() * 0.36;     // ragged rim
                    if (k > edge) continue;
                    m.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                    if (breakAt(level, m, cause, maxHardness, false)) broken++;
                }
            }
        }
        return broken;
    }

    /**
     * A crater where something hits the ground: finds the surface under at (within 3 blocks) and craters there.
     * Hits in the air, or high above the ground, break nothing.
     */
    public static int groundCrater(ServerLevel level, Vec3 at, double r, double d, Entity cause, float maxHardness) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(Mth.floor(at.x), Mth.floor(at.y + 0.5), Mth.floor(at.z));
        for (int i = 0; i < 5; i++, m.move(0, -1, 0)) {
            BlockState s = level.getBlockState(m);
            if (!s.isAir() && s.isSolid()) return crater(level, new Vec3(at.x, m.getY() + 0.6, at.z), r, d, cause, maxHardness);
        }
        return 0;
    }

    // ---------------------------------------------------------------- healing

    /**
     * Pending holes, stored compactly: blocks broken in the same tick share one batch (packed positions and global
     * state ids), so even a mountain-sized Purple (hundreds of thousands of blocks) costs a few MB, not hundreds.
     * Batches heal in order; within one, bottom layer first. Blocks that couldn't go back yet (someone standing in the
     * hole, chunk unloaded) wait in a small retry list.
     */
    static final class Batch {
        final long healAt;
        long[] pos = new long[16];
        int[] state = new int[16];
        int size, next;
        boolean sorted;

        Batch(long healAt) {
            this.healAt = healAt;
        }

        void add(long p, int st) {
            if (size == pos.length) {
                pos = java.util.Arrays.copyOf(pos, size * 2);
                state = java.util.Arrays.copyOf(state, size * 2);
            }
            pos[size] = p;
            state[size++] = st;
        }

        /** Bottom layer first, so nothing heals floating. */
        void sort() {
            if (sorted) return;
            Integer[] idx = new Integer[size];
            for (int i = 0; i < size; i++) idx[i] = i;
            java.util.Arrays.sort(idx, Comparator.comparingInt(i -> BlockPos.getY(pos[i])));
            long[] p2 = new long[size];
            int[] s2 = new int[size];
            for (int i = 0; i < size; i++) { p2[i] = pos[idx[i]]; s2[i] = state[idx[i]]; }
            pos = p2;
            state = s2;
            sorted = true;
        }

        int left() {
            return size - next;
        }
    }

    record Retry(long pos, int state, long at) {}

    /** The pending holes in one world. */
    public static final class Data extends SavedData {
        final java.util.ArrayDeque<Batch> batches = new java.util.ArrayDeque<>();
        final List<Retry> retries = new ArrayList<>();

        void add(BlockPos pos, BlockState state, long at) {
            Batch last = batches.peekLast();
            if (last == null || last.healAt != at) batches.add(last = new Batch(at));
            last.add(pos.asLong(), Block.getId(state));
            setDirty();
        }

        public int pending() {
            int n = retries.size();
            for (Batch b : batches) n += b.left();
            return n;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            // a palette of the states actually used, so saves survive the block registry's ids changing between versions
            java.util.Map<Integer, Integer> palette = new java.util.HashMap<>();
            ListTag pal = new ListTag();
            java.util.function.IntUnaryOperator idx = id -> palette.computeIfAbsent(id, k -> {
                pal.add(NbtUtils.writeBlockState(Block.stateById(k)));
                return pal.size() - 1;
            });
            ListTag list = new ListTag();
            for (Batch b : batches) {
                if (b.left() == 0) continue;
                CompoundTag e = new CompoundTag();
                e.putLong("t", b.healAt);
                e.putLongArray("p", java.util.Arrays.copyOfRange(b.pos, b.next, b.size));
                int[] st = new int[b.left()];
                for (int i = 0; i < st.length; i++) st[i] = idx.applyAsInt(b.state[b.next + i]);
                e.putIntArray("s", st);
                list.add(e);
            }
            for (Retry r : retries) {
                CompoundTag e = new CompoundTag();
                e.putLong("t", r.at);
                e.putLongArray("p", new long[]{r.pos});
                e.putIntArray("s", new int[]{idx.applyAsInt(r.state)});
                list.add(e);
            }
            tag.put("palette", pal);
            tag.put("batches", list);
            return tag;
        }

        public static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            var blocks = registries.lookupOrThrow(Registries.BLOCK);
            ListTag pal = tag.getList("palette", Tag.TAG_COMPOUND);
            int[] ids = new int[pal.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = Block.getId(NbtUtils.readBlockState(blocks, pal.getCompound(i)));
            List<Batch> all = new ArrayList<>();
            for (Tag t : tag.getList("batches", Tag.TAG_COMPOUND)) {
                CompoundTag e = (CompoundTag) t;
                Batch b = new Batch(e.getLong("t"));
                long[] p = e.getLongArray("p");
                int[] s = e.getIntArray("s");
                for (int i = 0; i < p.length && i < s.length; i++) b.add(p[i], s[i] >= 0 && s[i] < ids.length ? ids[s[i]] : 0);
                all.add(b);
            }
            all.sort(Comparator.comparingLong(b -> b.healAt));
            d.batches.addAll(all);
            return d;
        }
    }

    public static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), "jjk_terrain");
    }

    /** Can the old block go back here? 1 yes, 0 not yet (someone's standing in it), -1 never (something was built there). */
    static int fit(ServerLevel level, BlockPos pos) {
        BlockState now = level.getBlockState(pos);
        boolean free = now.isAir() || now.canBeReplaced() && !now.getFluidState().isSource();
        if (!free) return -1;
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(pos)).isEmpty()) return 0;
        return 1;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 2 != 0) return;
        Data d = data(level);
        if (d.batches.isEmpty() && d.retries.isEmpty()) return;
        long now = level.getGameTime();
        int[] budget = {ServerConfig.get(ServerConfig.HEAL_PER_TICK, 120) * 2};
        int[] fx = {0};
        List<Retry> again = new ArrayList<>();
        for (Retry r : d.retries) {
            if (budget[0] <= 0 || r.at > now) { again.add(r); continue; }
            budget[0]--;
            heal(level, r.pos, r.state, now, again, fx);
        }
        d.retries.clear();
        d.retries.addAll(again);
        // every due crater rebuilds at once, each as a visible rising wave lasting about 3 seconds, layer by layer
        for (var it = d.batches.iterator(); it.hasNext() && budget[0] > 0; ) {
            Batch b = it.next();
            if (b.healAt > now) break;
            b.sort();
            int step = Math.max(6, b.size / 30);
            while (budget[0] > 0 && b.next < b.size && step-- > 0) {
                budget[0]--;
                heal(level, b.pos[b.next], b.state[b.next], now, d.retries, fx);
                b.next++;
            }
            if (b.next >= b.size) it.remove();
        }
        d.setDirty();
    }

    static void heal(ServerLevel level, long p, int st, long now, List<Retry> retry, int[] fx) {
        BlockPos pos = BlockPos.of(p);
        if (!level.isLoaded(pos)) { retry.add(new Retry(p, st, now + 200)); return; }   // when someone's near again
        int f = fit(level, pos);
        if (f == 0) retry.add(new Retry(p, st, now + 40));
        if (f != 1) return;
        BlockState state = Block.stateById(st);
        level.setBlock(pos, state, 2);
        if (fx[0]++ < 24) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.02);
            if (fx[0] % 6 == 1) level.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.35f, 0.8f);
            if (fx[0] == 1) level.playSound(null, pos, com.jacob.jjk.registry.ModSounds.TERRAIN_HEAL.get(), SoundSource.BLOCKS, 0.9f, 1f);
        }
    }

    /** Heal everything now (used when the server stops, and by /jjk terrain heal). Returns the count. */
    public static int healAll(ServerLevel level) {
        Data d = data(level);
        int n = 0;
        List<long[]> all = new ArrayList<>();
        for (Batch b : d.batches) { b.sort(); for (int i = b.next; i < b.size; i++) all.add(new long[]{b.pos[i], b.state[i]}); }
        for (Retry r : d.retries) all.add(new long[]{r.pos, r.state});
        all.sort(Comparator.comparingInt(a -> BlockPos.getY(a[0])));
        for (long[] a : all) {
            BlockPos pos = BlockPos.of(a[0]);
            BlockState now = level.getBlockState(pos);
            if (now.isAir() || now.canBeReplaced() && !now.getFluidState().isSource()) {
                level.setBlock(pos, Block.stateById((int) a[1]), 2 | 16);
                n++;
            }
        }
        d.batches.clear();
        d.retries.clear();
        d.setDirty();
        return n;
    }

    /** A clean shutdown leaves no holes behind (a crash still keeps them, saved, to heal on the next start). */
    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) healAll(level);
    }

    private Terrain() {}
}
