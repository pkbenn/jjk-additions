package com.jacob.jjk.prison;

import com.jacob.jjk.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Grows one cell of the Prison Realm: a lumpy chamber of living flesh. Ribs arch over the ceiling, veins glow through
 * the walls, pustules give off a sick light, and eyes are set all round it, every one turned on whoever is inside.
 */
public final class PrisonCell {
    public static final int SPACING = 128, Y = 100;
    /** Interior half-sizes: wide and low, with a flat floor three blocks under the centre. */
    static final double RX = 7, RY = 4.6, RZ = 7;
    static final int FLOOR = -3;
    /** A prisoner further than this from the centre has left the cell somehow (the walls reach about 10.5). */
    public static final double LEASH = 12;

    public static BlockPos center(int cell) {
        return new BlockPos(cell * SPACING, Y, 0);
    }

    /** Where a prisoner stands: on the floor in the middle. */
    public static Vec3 spawn(int cell) {
        BlockPos c = center(cell);
        return new Vec3(c.getX() + 0.5, c.getY() + FLOOR + 1, c.getZ() + 0.5);
    }

    private static double field(ImprovedNoise n, int dx, int dy, int dz) {
        double f = Math.sqrt(sq(dx / RX) + sq(dy / RY) + sq(dz / RZ));
        return f + n.noise(dx * 0.23, dy * 0.23, dz * 0.23) * 0.2;
    }

    private static boolean inside(ImprovedNoise n, int dx, int dy, int dz) {
        return dy > FLOOR && field(n, dx, dy, dz) < 1.0;
    }

    public static void build(ServerLevel level, int cell) {
        BlockPos c = center(cell);
        RandomSource r = RandomSource.create(0x5EA1L * 31 + cell);
        ImprovedNoise n = new ImprovedNoise(r);
        ImprovedNoise mottle = new ImprovedNoise(r);
        Map<BlockPos, BlockState> out = new HashMap<>();
        Set<BlockPos> interior = new HashSet<>(), shell = new HashSet<>();
        for (int dx = -10; dx <= 10; dx++) for (int dy = -6; dy <= 8; dy++) for (int dz = -10; dz <= 10; dz++) {
            BlockPos p = c.offset(dx, dy, dz);
            if (inside(n, dx, dy, dz)) interior.add(p);
            else if (field(n, dx, dy, dz) < 1.45 && dy >= FLOOR - 2) shell.add(p);
        }
        BlockState flesh = ModBlocks.FLESH.get().defaultBlockState(), dark = ModBlocks.FLESH_DARK.get().defaultBlockState();
        for (BlockPos p : shell) {
            double m = mottle.noise(p.getX() * 0.18, p.getY() * 0.18, p.getZ() * 0.18);
            out.put(p, m > 0.18 ? dark : flesh);
        }
        // the inner surface: shell blocks touching the room
        List<BlockPos> surface = new ArrayList<>(), walls = new ArrayList<>();
        for (BlockPos p : shell) {
            for (Direction d : Direction.values()) {
                if (interior.contains(p.relative(d))) {
                    surface.add(p);
                    if (p.getY() > c.getY() + FLOOR) walls.add(p);
                    break;
                }
            }
        }
        surface.sort(Comparator.comparingLong(BlockPos::asLong));
        walls.sort(Comparator.comparingLong(BlockPos::asLong));
        // ribs: three arches across the ceiling, hanging a block into the room
        BlockState bone = ModBlocks.BONE.get().defaultBlockState();
        for (int rz : new int[]{-4, 0, 4}) {
            for (BlockPos p : surface) if (p.getZ() - c.getZ() == rz && p.getY() >= c.getY()) out.put(p, bone);
            for (BlockPos p : interior) {
                int dx = p.getX() - c.getX(), dy = p.getY() - c.getY(), dz = p.getZ() - c.getZ();
                if (dz == rz && dy >= 1 && field(n, dx, dy, dz) > 0.84) out.put(p, bone);
            }
        }
        // veins: wandering lines across the walls
        BlockState vein = ModBlocks.VEIN.get().defaultBlockState();
        Set<BlockPos> wallSet = new HashSet<>(walls);
        for (int v = 0; v < 16; v++) {
            BlockPos at = walls.get(r.nextInt(walls.size()));
            Direction last = Direction.UP;
            for (int step = 0, len = 10 + r.nextInt(14); step < len; step++) {
                if (out.get(at) != bone) out.put(at, vein);
                List<BlockPos> next = new ArrayList<>();
                for (Direction d : Direction.values()) if (wallSet.contains(at.relative(d))) next.add(at.relative(d));
                if (next.isEmpty()) break;
                BlockPos straight = at.relative(last);
                if (wallSet.contains(straight) && r.nextFloat() < 0.6f) at = straight;
                else {
                    BlockPos nx = next.get(r.nextInt(next.size()));
                    last = Direction.getNearest(nx.getX() - at.getX(), nx.getY() - at.getY(), nx.getZ() - at.getZ());
                    at = nx;
                }
            }
        }
        // pustules: a few glowing sacs
        BlockState pustule = ModBlocks.PUSTULE.get().defaultBlockState();
        for (int i = 0; i < 11; i++) {
            BlockPos p = walls.get(r.nextInt(walls.size()));
            if (out.get(p) != bone) out.put(p, pustule);
        }
        // eyes: spread out over the walls and ceiling, each looking into the room
        List<BlockPos> eyes = new ArrayList<>();
        for (int tries = 0; tries < 400 && eyes.size() < 18; tries++) {
            BlockPos p = walls.get(r.nextInt(walls.size()));
            if (out.get(p) == bone) continue;
            boolean crowded = false;
            for (BlockPos e : eyes) if (e.distSqr(p) < 7) { crowded = true; break; }
            if (crowded) continue;
            Direction face = null;
            for (Direction d : new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN})
                if (interior.contains(p.relative(d)) && !out.containsKey(p.relative(d))) { face = d; break; }
            if (face == null) continue;
            eyes.add(p);
            out.put(p, ModBlocks.EYE.get().defaultBlockState().setValue(ModBlocks.Eye.FACING, face));
        }
        // teeth: bone spurs rising from the edge of the floor
        List<BlockPos> rim = new ArrayList<>();
        for (BlockPos p : interior) {
            int dx = p.getX() - c.getX(), dy = p.getY() - c.getY(), dz = p.getZ() - c.getZ();
            if (dy == FLOOR + 1 && field(n, dx, dy, dz) > 0.8) rim.add(p);
        }
        rim.sort(Comparator.comparingLong(BlockPos::asLong));
        for (int i = 0; i < 6 && !rim.isEmpty(); i++) {
            BlockPos p = rim.remove(r.nextInt(rim.size()));
            out.put(p, bone);
            if (r.nextBoolean()) out.put(p.above(), bone);
        }
        for (BlockPos p : interior) if (!out.containsKey(p)) out.put(p, Blocks.AIR.defaultBlockState());
        for (var en : out.entrySet()) level.setBlock(en.getKey(), en.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static double sq(double v) {
        return v * v;
    }

    private PrisonCell() {}
}
