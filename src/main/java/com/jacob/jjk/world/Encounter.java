package com.jacob.jjk.world;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.curse.Kenjaku;
import com.jacob.jjk.registry.ModBlocks;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JJK Additions: one of the six encounters in the Nether and the End. Its ward (a seal block) wakes when a player comes
 * in, brings its curses out wave by wave, keeps them inside the structure, and opens the chests as the waves fall. It
 * happens once; a Curse Lure brings the curses back for half XP, never the loot.
 *
 * The templates mark things with blocks, so any rotation works: invisible light blocks of level n are where wave
 * "spot" n stands, and a chest's saved data "jjk_lock" says how many waves have to fall before it opens.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Encounter {
    /** START: as soon as it wakes. CLEAR: every wave before it is dead. HALF: half the wave before it is. NEAR: a player walks up to its spots. */
    enum When { START, CLEAR, HALF, NEAR }

    /** grades: 0 = Grade 4 ... 3 = Grade 1, one curse each. */
    record Wave(int spot, When when, String says, int... grades) {}

    private static final CurseType[][] POOL = {
            {CurseType.FLY_HEAD, CurseType.GNAWING_GRUB, CurseType.PAPER_LANTERN},
            {CurseType.LURKER, CurseType.WEEPING_DOLL, CurseType.HUNDRED_EYE, CurseType.GAKI},
            {CurseType.GLUTTON, CurseType.TEKE_TEKE, CurseType.ROKUROKUBI, CurseType.TENOME, CurseType.CLOTH_WRAITH},
            {CurseType.KUCHISAKE_ONNA, CurseType.TSUCHIGUMO, CurseType.RAINBOW_SERPENT}};
    static final String LOCK = "jjk_lock", FINGER = "jjk_finger";
    /** How close a player has to come to a NEAR wave's spots. */
    static final double NEAR_RANGE = 6;

    static List<Wave> waves(SiteKind k) {
        return switch (k) {
            case PIT -> List.of(new Wave(1, When.START, "The pit was never empty", 1, 1, 1, 1), new Wave(1, When.CLEAR, "Something heavier lets go of the wall", 2, 2),
                    new Wave(1, When.CLEAR, "The one they threw everyone else to", 3));
            case DETENTION -> List.of(new Wave(1, When.START, "The guards are still on shift", 2, 2), new Wave(2, When.NEAR, "The womb in the yard splits", 3));
            case PLATFORM -> List.of(new Wave(1, When.START, "The last train is full", 0, 0, 0, 0, 0, 0, 0, 0), new Wave(2, When.HALF, "Two more step off together", 3, 2));
            case PARADE -> List.of(new Wave(1, When.START, "The first drum", 1, 1, 1, 1), new Wave(1, When.CLEAR, "The second drum. You could still leave", 2, 2, 2), new Wave(1, When.CLEAR, "The head of the parade", 3, 3));
            case COLONY -> List.of(new Wave(1, When.START, "The barrier closes behind you", 3, 2, 2));
            case WAREHOUSE -> List.of(new Wave(1, When.START, "The night watch turns round", 2, 2), new Wave(2, When.NEAR, "The vault has guardians of its own", 3, 3));
            default -> List.of();
        };
    }

    // ---------------------------------------------------------------- saved

    /** Which curse belongs to which wave, and which waves have come out. */
    final Map<UUID, Integer> held = new HashMap<>();
    int out;
    boolean done, lured, shut;
    /** The Colony Barrier's doorway (saved: while it's shut it looks like the rest of the shell). */
    private final List<BlockPos> doors = new ArrayList<>();

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        ListTag l = new ListTag();
        held.forEach((id, w) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.putInt("wave", w);
            l.add(e);
        });
        t.put("held", l);
        t.putInt("out", out);
        t.putBoolean("done", done);
        t.putBoolean("lured", lured);
        t.putBoolean("shut", shut);
        t.putLongArray("doors", doors.stream().mapToLong(BlockPos::asLong).toArray());
        return t;
    }

    static Encounter load(CompoundTag t) {
        Encounter e = new Encounter();
        for (Tag x : t.getList("held", Tag.TAG_COMPOUND)) e.held.put(((CompoundTag) x).getUUID("id"), ((CompoundTag) x).getInt("wave"));
        e.out = t.getInt("out");
        e.done = t.getBoolean("done");
        e.lured = t.getBoolean("lured");
        e.shut = t.getBoolean("shut");
        for (long d : t.getLongArray("doors")) e.doors.add(BlockPos.of(d));
        return e;
    }

    // ---------------------------------------------------------------- the ward's clock (once a second)

    private transient AABB box;
    private final transient Map<Integer, List<BlockPos>> spots = new HashMap<>();
    private transient List<BlockPos> chests;
    private transient int steady, empty;

    public boolean done() {
        return done;
    }

    public boolean shut() {
        return shut;
    }

    public int alive(ServerLevel sl) {
        int n = 0;
        for (UUID id : held.keySet()) if (living(sl, id)) n++;
        return n;
    }

    static boolean living(ServerLevel sl, UUID id) {
        Entity e = sl.getEntity(id);
        return e != null && e.isAlive();
    }

    private int alive(ServerLevel sl, int wave) {
        int n = 0;
        for (var e : held.entrySet()) if (e.getValue() == wave && living(sl, e.getKey())) n++;
        return n;
    }

    /** Finds the marks the template left: spots, chests and the doorway. */
    private void survey(ServerLevel sl, CurseSealBlockEntity be) {
        if (box != null) return;
        box = be.arena(sl);
        chests = new ArrayList<>();
        SiteKind k = be.kind;
        BlockPos w = be.getBlockPos();
        // the structure's own box, or (for one built by hand) as far as it could reach from its ward
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(Math.max(box.minX, w.getX() - k.half * 2), box.minY, Math.max(box.minZ, w.getZ() - k.half * 2)),
                BlockPos.containing(Math.min(box.maxX, w.getX() + k.half * 2), box.maxY, Math.min(box.maxZ, w.getZ() + k.half * 2)))) {
            var s = sl.getBlockState(p);
            if (s.isAir()) continue;
            if (s.is(Blocks.LIGHT)) spots.computeIfAbsent(s.getValue(LightBlock.LEVEL), x -> new ArrayList<>()).add(p.immutable());
            else if (s.is(ModBlocks.COLONY_BARRIER.get()) && s.getValue(ColonyBarrierBlock.OPEN) && !doors.contains(p)) doors.add(p.immutable());
            else if (sl.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c && c.getPersistentData().contains(LOCK)) chests.add(p.immutable());
        }
    }

    static boolean inside(CurseSealBlockEntity be, Player p, double r) {
        Vec3 c = Vec3.atCenterOf(be.getBlockPos());
        double dx = p.getX() - c.x, dz = p.getZ() - c.z;
        return Kenjaku.atRisk(p) && dx * dx + dz * dz <= r * r && p.getY() > c.y - 5 && p.getY() < c.y + 8;
    }

    void tick(ServerLevel sl, CurseSealBlockEntity be, List<? extends Player> players) {
        List<Player> in = new ArrayList<>();
        for (Player p : players) if (inside(be, p, be.kind.wakeRadius)) in.add(p);
        if (!be.entitiesLoaded(sl)) return;
        if (!be.woken || done && lured) {
            if (sl.random.nextInt(3) == 0) sl.sendParticles(ParticleTypes.SOUL, be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 0.8, be.getBlockPos().getZ() + 0.5, 1, 0.2, 0.3, 0.2, 0.01);
            be.ambience(sl, be.getBlockPos());
            if (in.isEmpty() || sl.getDifficulty() == Difficulty.PEACEFUL) return;
            be.woken = true;
            done = false;
        } else if (done) return;
        survey(sl, be);
        List<Wave> waves = waves(be.kind);
        door(sl, be, !in.isEmpty(), players);
        leash(sl, waves);
        for (int i = 0; i < waves.size(); i++) if ((out & 1 << i) == 0 && due(sl, waves, i, in)) release(sl, be, waves.get(i), i);
        // a wave is only down once its curses have been gone for three looks running
        int down = 0;
        while (down < waves.size() && (out & 1 << down) != 0 && alive(sl, down) == 0) down++;
        if (down != steadyAt) {
            steadyAt = down;
            steady = 0;
        }
        if (++steady < 3 || down == 0) return;
        for (BlockPos c : List.copyOf(chests)) if (sl.getBlockEntity(c) instanceof RandomizableContainerBlockEntity b && b.getPersistentData().contains(LOCK)
                && b.getPersistentData().getInt(LOCK) <= down) unlock(sl, be, b);
        if (down == waves.size()) finish(sl, be);
    }

    private transient int steadyAt = -1;

    private boolean due(ServerLevel sl, List<Wave> waves, int i, List<Player> in) {
        return switch (waves.get(i).when) {
            case START -> true;
            case CLEAR -> (out & 1 << i - 1) != 0 && steadyAt >= i && steady >= 2;   // a breath between waves
            case HALF -> (out & 1 << i - 1) != 0 && alive(sl, i - 1) * 2 <= waves.get(i - 1).grades.length;
            case NEAR -> {
                for (Player p : in) for (BlockPos s : spots.getOrDefault(waves.get(i).spot, List.of())) if (p.distanceToSqr(Vec3.atCenterOf(s)) < NEAR_RANGE * NEAR_RANGE) yield true;
                yield false;
            }
        };
    }

    private void release(ServerLevel sl, CurseSealBlockEntity be, Wave w, int index) {
        out |= 1 << index;
        List<BlockPos> at = new ArrayList<>(spots.getOrDefault(w.spot, List.of(be.getBlockPos().above())));
        java.util.Collections.shuffle(at, new java.util.Random(sl.random.nextLong()));
        for (int i = 0; i < w.grades.length; i++) {
            CurseType[] pool = POOL[w.grades[i]];
            Entity e = CurseSealBlockEntity.spawn(sl, pool[sl.random.nextInt(pool.length)], Vec3.atBottomCenterOf(at.get(i % at.size())));
            if (e == null) continue;
            held.put(e.getUUID(), index);
            if (lured) Respawns.markLured(e);
            else if (i == 0 && w.grades[i] == 3) e.getPersistentData().putBoolean(com.jacob.jjk.curse.BossRewards.SITE_HEAD, true);   // its leader pays like a lesser boss
        }
        Vec3 c = Vec3.atCenterOf(at.get(0));
        sl.playSound(null, c.x, c.y, c.z, ModSounds.SEAL_BREAK.get(), SoundSource.HOSTILE, 2f, 1f - index * 0.12f);
        tell(sl, be, w.says, ChatFormatting.GRAY);
        be.setChanged();
    }

    /** Nothing it holds leaves the structure. */
    private void leash(ServerLevel sl, List<Wave> waves) {
        for (var h : held.entrySet()) {
            if (!(sl.getEntity(h.getKey()) instanceof CurseEntity c) || !c.isAlive() || box.contains(c.position())) continue;
            List<BlockPos> home = spots.getOrDefault(waves.get(h.getValue()).spot, List.of());
            if (home.isEmpty()) continue;
            Vec3 at = Vec3.atBottomCenterOf(home.get(sl.random.nextInt(home.size())));
            c.teleportTo(at.x, at.y, at.z);
            c.resetFallDistance();
        }
    }

    /** The Colony Barrier: shut while a fighter is inside, open again when they win, die or get out. */
    private void door(ServerLevel sl, CurseSealBlockEntity be, boolean deepInside, List<? extends Player> players) {
        if (doors.isEmpty()) return;
        boolean anyone = false;
        for (Player p : players) if (inside(be, p, be.kind.half - 2)) anyone = true;
        empty = anyone ? 0 : empty + 1;
        if (deepInside && !shut) set(sl, be, false);   // (well clear of the doorway: it never closes on someone)
        else if (shut && empty >= 3) set(sl, be, true);
    }

    private void set(ServerLevel sl, CurseSealBlockEntity be, boolean open) {
        for (BlockPos p : doors) sl.setBlock(p, ModBlocks.COLONY_BARRIER.get().defaultBlockState().setValue(ColonyBarrierBlock.OPEN, open), 3);
        shut = !open;
        sl.playSound(null, be.getBlockPos(), open ? ModSounds.DOMAIN_SHATTER.get() : ModSounds.DOMAIN_EXPAND.get(), SoundSource.BLOCKS, 2f, 1.2f);
        be.setChanged();
    }

    private void finish(ServerLevel sl, CurseSealBlockEntity be) {
        done = true;
        if (shut) set(sl, be, true);
        be.held.clear();
        be.held.addAll(held.keySet());   // (who gets the credit)
        be.credit(sl, lured ? 0 : CurseSealBlockEntity.clearXp(be.kind), lured ? "Quiet again" : "Every curse here is exorcised - the chests are open");
        held.clear();
        lured = false;
        be.setChanged();
    }

    /** A Curse Lure: the same curses again, for half XP. The chests stay as they are. */
    void rearm(CurseSealBlockEntity be) {
        out = 0;
        held.clear();
        lured = true;
        steadyAt = -1;
        steady = 0;
        be.setChanged();
    }

    private void tell(ServerLevel sl, CurseSealBlockEntity be, String what, ChatFormatting colour) {
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(be.getBlockPos()).inflate(40)))
            Sorcery.title(p, Component.empty(), Component.literal(what).withStyle(colour));
    }

    // ---------------------------------------------------------------- the chests

    private void unlock(ServerLevel sl, CurseSealBlockEntity be, RandomizableContainerBlockEntity chest) {
        BlockPos p = chest.getBlockPos();
        boolean finger = chest.getPersistentData().getBoolean(FINGER);
        chest.getPersistentData().remove(LOCK);
        fill(sl, be.kind, chest, finger);
        sl.playSound(null, p, ModSounds.OFFERING.get(), SoundSource.BLOCKS, 1.5f, 1.1f);
        sl.sendParticles(ParticleTypes.END_ROD, p.getX() + 0.5, p.getY() + 0.7, p.getZ() + 0.5, 30, 0.3, 0.4, 0.3, 0.06);
        for (ServerPlayer o : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(p).inflate(40))) Sorcery.bar(o, "A chest unlocks", ChatFormatting.GOLD);
    }

    /** One chest's loot: the encounter table (materials), and rolls of its own from the config for a cursed tool and a finger. */
    static void fill(ServerLevel sl, SiteKind kind, RandomizableContainerBlockEntity chest, boolean finger) {
        List<ItemStack> extra = new ArrayList<>();
        if (sl.random.nextDouble() < CurseNumbers.get("encounters." + kind.id + "ToolChance")) extra.addAll(tool(sl, Vec3.atCenterOf(chest.getBlockPos())));
        if (finger && sl.random.nextDouble() < CurseNumbers.get("encounters.detentionFingerChance")) extra.add(new ItemStack(ModItems.SUKUNA_FINGER.get()));
        for (int i = 0; i < extra.size(); i++) chest.setItem(4 + i * 9, extra.get(i));
        chest.setLootTable(CursedSitePiece.Site.table("encounter"), sl.random.nextLong());
        chest.unpackLootTable(null);   // now: a chest with a table still on it doesn't save what's already inside
        chest.setChanged();
    }

    /** The cursed tool table every site shares: cursedToolRate and the grade weights are applied to it like to any chest. */
    static List<ItemStack> tool(ServerLevel sl, Vec3 at) {
        ResourceKey<LootTable> key = CursedSitePiece.Site.table("cursed_tool");
        return sl.getServer().reloadableRegistries().getLootTable(key)
                .getRandomItems(new LootParams.Builder(sl).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST));
    }

    static boolean locked(net.minecraft.world.level.block.entity.BlockEntity b) {
        return b instanceof RandomizableContainerBlockEntity c && c.getPersistentData().contains(LOCK);
    }

    @SubscribeEvent
    public static void onOpen(PlayerInteractEvent.RightClickBlock event) {
        if (!locked(event.getLevel().getBlockEntity(event.getPos()))) return;   // (the client doesn't know: the server's answer wins)
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        if (event.getEntity() instanceof ServerPlayer p) {
            Sorcery.bar(p, "Locked. Its curses are still here", ChatFormatting.RED);
            p.level().playSound(null, event.getPos(), net.minecraft.sounds.SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1f, 1f);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockDropsEvent event) {
        if (locked(event.getBlockEntity())) event.setCanceled(true);
    }

    /** Nor does a stray blast (the Nether has ghasts) cost anyone their loot. */
    @SubscribeEvent
    public static void onBlast(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        event.getAffectedBlocks().removeIf(p -> locked(event.getLevel().getBlockEntity(p)));
    }

    Encounter() {}
}
