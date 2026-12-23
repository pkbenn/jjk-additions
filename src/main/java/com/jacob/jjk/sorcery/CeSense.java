package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.network.SensePayload;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.world.Concealment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Sensing cursed energy. Anyone with cursed energy feels it through walls: curses, every player who has cursed energy,
 * and cursed objects that are held, worn or lying on the ground. Things stored away don't leak, except Sukuna's
 * Fingers, which leak wherever they are. Range doubles with each grade, 8 blocks at Grade 4 to 128 at Special Grade.
 * A body-restricted player (no cursed energy) can't sense, and has none of their own to give away; but a cursed object
 * anywhere on them leaks a little, so they're felt at half range. Anything kept inside an Inventory Curse can't be
 * felt at all, fingers included. Concealment Barriers hide what's near them.
 *
 * The server decides what each player senses (so barriers and hidden chests can't be peeked at by a modified client)
 * and sends the list; the client outlines those entities and marks those containers.
 */
public final class CeSense {
    public static final int CURSE = 0, PLAYER = 1, OBJECT = 2, FINGER = 3;
    /** A player's summon (a released curse, a shikigami, a puppet): its own outline colour. */
    public static final int SUMMON = 4;
    /** Seen by a Cursed Spirit Manipulation user: a curse they could absorb right now. */
    public static final int ABSORBABLE = 5;
    /** Items whose cursed energy can be felt when held, worn or dropped (cursed tools, the fingers, the Prison Realm...). */
    public static final TagKey<Item> CURSED_OBJECTS = TagKey.create(Registries.ITEM, JJKMod.id("cursed_objects"));
    static final int ENTITY_EVERY = 10, CONTAINER_EVERY = 40;
    /** A body-restricted player carrying a cursed object is felt from this fraction of the usual range. */
    public static final double RESTRICTED_RANGE = 0.5;

    /** What each player was last sent (to send only changes), and their last container scan. */
    static final Map<UUID, SensePayload> SENT = new HashMap<>();
    static final Map<UUID, long[]> CONTAINERS = new HashMap<>();

    /** How far a sorcerer of this grade senses cursed energy (0: they can't). */
    public static int range(SorcererData d) {
        if (d.restriction == Restriction.PHYSICAL) return 0;
        return 8 << Math.max(0, Math.min(Grades.SPECIAL, d.grade()));
    }

    /** However strong the sorcerer, no creature shows through walls from further than this. (Cursed objects and fingers still do.) */
    public static double throughWalls() {
        return com.jacob.jjk.config.CurseNumbers.get("sensing.creatureBlocks");
    }

    public static boolean isCursedObject(ItemStack s) {
        return !s.isEmpty() && s.is(CURSED_OBJECTS);
    }

    public static boolean isFinger(ItemStack s) {
        return s.is(ModItems.SUKUNA_FINGER.get());
    }

    /** A finger anywhere in this container (and in any shulker box or bundle inside it). */
    public static boolean holdsFinger(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) if (fingerIn(c.getItem(i))) return true;
        return false;
    }

    /** The Inventory Curse: whatever it has swallowed gives off nothing. */
    public static boolean isWorm(ItemStack s) {
        return s.getItem() instanceof com.jacob.jjk.tool.last.InventoryCurseItem;
    }

    static boolean fingerIn(ItemStack s) {
        if (s.isEmpty() || isWorm(s)) return false;
        if (isFinger(s)) return true;
        var inside = s.get(DataComponents.CONTAINER);
        if (inside != null) for (ItemStack t : inside.nonEmptyItems()) if (isFinger(t)) return true;
        var bundle = s.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) for (ItemStack t : bundle.items()) if (isFinger(t)) return true;
        return false;
    }

    /** Does a sorcerer feel this entity, and as what? -1 if not. */
    public static int kindOf(Entity e) {
        if (!e.isAlive()) return -1;
        if (e instanceof CurseEntity c) return c.isServant() ? SUMMON : CURSE;
        if (e instanceof com.jacob.jjk.shadows.ShikigamiEntity s) return s.isWild() || s.owner() == null ? -1 : SUMMON;
        if (e instanceof com.jacob.jjk.puppet.PuppetEntity pu && pu.owner() != null) return SUMMON;
        if (e instanceof ItemEntity it) return isFinger(it.getItem()) || fingerIn(it.getItem()) ? FINGER : isCursedObject(it.getItem()) ? OBJECT : -1;
        if (e instanceof Player p) {
            if (p.isSpectator()) return -1;
            var inv = p.getInventory();
            for (var list : List.of(inv.items, inv.armor, inv.offhand))
                for (ItemStack s : list) if (fingerIn(s)) return FINGER;
            if (Sorcery.data(p).restriction != Restriction.PHYSICAL) return PLAYER;
            // no cursed energy of their own: only a cursed object they carry (outside the worm) gives them away
            for (var list : List.of(inv.items, inv.armor, inv.offhand))
                for (ItemStack s : list) if (isCursedObject(s) && !isWorm(s)) return OBJECT;
            return -1;
        }
        if (e instanceof LivingEntity l) {
            for (EquipmentSlot slot : EquipmentSlot.values())
                if (isCursedObject(l.getItemBySlot(slot)) || fingerIn(l.getItemBySlot(slot))) return OBJECT;
            return -1;
        }
        if (e instanceof Container c && holdsFinger(c)) return FINGER;   // a chest minecart and the like
        return -1;
    }

    /** How far, as a fraction of the senser's range, this entity can be felt from. */
    public static double reach(Entity e, int kind) {
        return kind == OBJECT && e instanceof Player pl && Sorcery.data(pl).restriction == Restriction.PHYSICAL ? RESTRICTED_RANGE : 1;
    }

    /** Is something at `at` sensed by `p` (in range, and not hidden by a barrier)? */
    public static boolean senses(ServerPlayer p, Vec3 at, boolean storedFinger) {
        return senses(p, at, storedFinger, 1);
    }

    public static boolean senses(ServerPlayer p, Vec3 at, boolean storedFinger, double reach) {
        double r = range(Sorcery.data(p)) * reach;
        if (r <= 0 || p.isSpectator() || at.distanceToSqr(p.position()) > r * r) return false;
        return !Concealment.hides(p.level().dimension(), at, p.position(), storedFinger);
    }

    /** Per player, every tick: rescan on its turn, and send the result if it changed. */
    public static void tick(ServerPlayer p) {
        long t = p.level().getGameTime() + p.getId();
        if (t % ENTITY_EVERY != 0 || p instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        SensePayload next = compute(p, t % CONTAINER_EVERY == 0);
        SensePayload last = SENT.get(p.getUUID());
        if (last != null && Arrays.equals(last.ids(), next.ids()) && Arrays.equals(last.kinds(), next.kinds()) && Arrays.equals(last.blocks(), next.blocks()))
            return;
        SENT.put(p.getUUID(), next);
        PacketDistributor.sendToPlayer(p, next);
    }

    /** What this player senses right now. Containers are rescanned when asked (or never scanned yet), else the last scan stands. */
    public static SensePayload compute(ServerPlayer p, boolean rescanContainers) {
        SorcererData d = Sorcery.data(p);
        int r = range(d);
        List<Integer> ids = new ArrayList<>(), kinds = new ArrayList<>();
        long[] boxes = new long[0];
        if (r > 0 && !p.isSpectator()) {
            ServerLevel sl = p.serverLevel();
            double far = throughWalls();
            for (Entity e : sl.getEntities(p, p.getBoundingBox().inflate(r), e -> true)) {
                int k = kindOf(e);
                if (k < 0 || com.jacob.jjk.curse.CursedMob.hidden(e, d.sixEyes)) continue;
                if (k == CURSE && e instanceof CurseEntity c && Sorcery.data(p).innate == Innate.CURSED_SPIRIT_MANIPULATION
                        && Sorcery.data(p).restriction != Restriction.PHYSICAL
                        && com.jacob.jjk.innate.SpiritManipulation.absorbProblem(p, Sorcery.data(p), c) == null) k = ABSORBABLE;
                Vec3 at = e.position().add(0, e.getBbHeight() / 2, 0);
                if (e instanceof LivingEntity && at.distanceToSqr(p.position()) > far * far) continue;
                if (!senses(p, at, k == FINGER && e instanceof Container, reach(e, k))) continue;
                ids.add(e.getId());
                kinds.add(k);
            }
            boxes = CONTAINERS.get(p.getUUID());
            if (boxes == null || rescanContainers) {
                boxes = scanContainers(p, r);
                CONTAINERS.put(p.getUUID(), boxes);
            }
        }
        return new SensePayload(ids.stream().mapToInt(i -> i).toArray(), kinds.stream().mapToInt(i -> i).toArray(), boxes);
    }

    /** Containers within range holding a Sukuna Finger, as packed block positions. */
    public static long[] scanContainers(ServerPlayer p, int r) {
        ServerLevel sl = p.serverLevel();
        List<Long> out = new ArrayList<>();
        ChunkPos c = p.chunkPosition();
        int cr = (r >> 4) + 1;
        double r2 = (double) r * r;
        for (int cx = c.x - cr; cx <= c.x + cr; cx++)
            for (int cz = c.z - cr; cz <= c.z + cr; cz++) {
                LevelChunk ch = sl.getChunkSource().getChunkNow(cx, cz);
                if (ch == null) continue;
                for (BlockEntity be : ch.getBlockEntities().values()) {
                    if (!(be instanceof Container box)) continue;
                    BlockPos bp = be.getBlockPos();
                    Vec3 at = Vec3.atCenterOf(bp);
                    if (at.distanceToSqr(p.position()) > r2 || !holdsFinger(box)) continue;
                    if (Concealment.hides(sl.dimension(), at, p.position(), true)) continue;
                    out.add(bp.asLong());
                }
            }
        return out.stream().mapToLong(l -> l).toArray();
    }

    public static void forget(UUID id) {
        SENT.remove(id);
        CONTAINERS.remove(id);
    }

    public static void clear() {
        SENT.clear();
        CONTAINERS.clear();
    }

    private CeSense() {}
}
