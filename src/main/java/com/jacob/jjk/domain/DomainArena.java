package com.jacob.jjk.domain;

import com.jacob.jjk.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.phys.Vec3;

/**
 * The inside of each domain, built from real blocks in the domain dimension. Every domain type has its own row of
 * arenas (one per domain of that type open at once), each built the first time it's needed and kept after. The walls
 * are invisible barrier: from inside, the space just fades into the domain's own fog.
 */
public final class DomainArena {
    public static final int Y = 100, FLOOR_R = 22, WALL_R = 24, HEIGHT = 22;

    public static BlockPos center(DomainType type, int slot) {
        return new BlockPos(type.ordinal() * 4096 + slot * 256, Y, 0);
    }

    /** Where the caster stands. */
    public static Vec3 spawn(DomainType type, int slot) {
        BlockPos c = center(type, slot);
        return new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
    }

    static BlockPos marker(BlockPos c) {
        return c.offset(0, -6, 0);
    }

    /** Keep an arena's chunks loaded while its domain is open (entities in it mustn't be unloaded mid-fight). */
    static void keepLoaded(ServerLevel level, DomainType type, int slot, boolean on) {
        BlockPos c = center(type, slot);
        for (int cx = (c.getX() - 32) >> 4; cx <= (c.getX() + 32) >> 4; cx++)
            for (int cz = (c.getZ() - 32) >> 4; cz <= (c.getZ() + 32) >> 4; cz++) level.setChunkForced(cx, cz, on);
    }

    public static void ensure(ServerLevel level, DomainType type, int slot) {
        BlockPos c = center(type, slot);
        for (int cx = (c.getX() - 32) >> 4; cx <= (c.getX() + 32) >> 4; cx++)
            for (int cz = (c.getZ() - 32) >> 4; cz <= (c.getZ() + 32) >> 4; cz++) level.getChunk(cx, cz);
        if (level.getBlockState(marker(c)).is(Blocks.BARRIER) && upToDate(level, type, c)) return;
        build(level, type, c, RandomSource.create(type.ordinal() * 7919L + slot));
        level.setBlock(marker(c), Blocks.BARRIER.defaultBlockState(), 2);
        if (type == DomainType.IDLE_DEATH_GAMBLE) level.setBlock(marker(c).east(), HALL_STAMP, 2);
    }

    static void set(ServerLevel l, BlockPos p, BlockState s) {
        l.setBlock(p, s, 2);
    }

    static void build(ServerLevel l, DomainType type, BlockPos c, RandomSource r) {
        BlockState wall = Blocks.BARRIER.defaultBlockState();
        // the shell: invisible walls and ceiling
        for (int dx = -WALL_R; dx <= WALL_R; dx++)
            for (int dz = -WALL_R; dz <= WALL_R; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > WALL_R + 0.5) continue;
                set(l, c.offset(dx, HEIGHT, dz), wall);
                set(l, c.offset(dx, -2, dz), wall);
                if (d >= WALL_R - 1.0) for (int y = -1; y < HEIGHT; y++) set(l, c.offset(dx, y, dz), wall);
            }
        ImprovedNoise n = new ImprovedNoise(r);
        switch (type) {
            case INFINITE_VOID -> floor(l, c, (dx, dz) -> wall);   // nothing underfoot but the void
            case COFFIN_OF_THE_IRON_MOUNTAIN -> buildVolcano(l, c, r, n);
            case CHIMERA_SHADOW_GARDEN -> buildShadows(l, c, r, n);
            case SELF_EMBODIMENT_OF_PERFECTION -> buildFlesh(l, c, r, n);
            case TIME_CELL_MOON_PALACE -> buildPalace(l, c, r);
            case IDLE_DEATH_GAMBLE -> buildHall(l, c, r);
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> buildShore(l, c, r, n);
            case CANOPY_OF_TEN_THOUSAND_ROOTS -> buildGrove(l, c, r, n);
            case MAW_OF_THE_CHARNEL_PIT -> buildPit(l, c, r, n);
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> buildChapel(l, c, r);
        }
    }

    interface Floor {
        BlockState at(int dx, int dz);
    }

    static void floor(ServerLevel l, BlockPos c, Floor f) {
        for (int dx = -FLOOR_R; dx <= FLOOR_R; dx++)
            for (int dz = -FLOOR_R; dz <= FLOOR_R; dz++)
                if (dx * dx + dz * dz <= FLOOR_R * FLOOR_R) set(l, c.offset(dx, -1, dz), f.at(dx, dz));
    }

    /** The floor of a crater: black rock split by glowing seams, a ragged rim, basalt columns standing round it. */
    static void buildVolcano(ServerLevel l, BlockPos c, RandomSource r, ImprovedNoise n) {
        floor(l, c, (dx, dz) -> {
            double v = n.noise(dx * 0.12, 0, dz * 0.12), seam = Math.abs(n.noise(dx * 0.07, 5, dz * 0.07));
            if (seam < 0.05) return Blocks.MAGMA_BLOCK.defaultBlockState();
            return v > 0.15 ? Blocks.BASALT.defaultBlockState() : v < -0.3 ? Blocks.SMOOTH_BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
        });
        for (int dx = -FLOOR_R; dx <= FLOOR_R; dx++)   // the rim rises toward the edge
            for (int dz = -FLOOR_R; dz <= FLOOR_R; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < 18 || d > FLOOR_R) continue;
                int h = (int) ((d - 18) * 0.9 + n.noise(dx * 0.3, 9, dz * 0.3) * 2);
                for (int y = 0; y < h; y++) set(l, c.offset(dx, y, dz), (y == h - 1 && r.nextFloat() < 0.15 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE).defaultBlockState());
            }
        for (int k = 0; k < 12; k++) {
            double a = k * Mth.TWO_PI / 12 + r.nextFloat() * 0.3;
            double rad = 13 + r.nextFloat() * 4;
            int h = 3 + r.nextInt(6);
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * rad), 0, (int) Math.round(Math.sin(a) * rad));
            for (int y = 0; y < h; y++) {
                set(l, b.above(y), Blocks.POLISHED_BASALT.defaultBlockState());
                if (y < h - 2 && r.nextBoolean()) set(l, b.above(y).east(), Blocks.BASALT.defaultBlockState());
            }
            if (r.nextBoolean()) set(l, b.above(h), Blocks.MAGMA_BLOCK.defaultBlockState());
        }
    }

    /** A still black floor - the shadow everything rises from - with obsidian spires leaning in from the dark. */
    static void buildShadows(ServerLevel l, BlockPos c, RandomSource r, ImprovedNoise n) {
        floor(l, c, (dx, dz) -> {
            double v = n.noise(dx * 0.1, 0, dz * 0.1);
            if (v > 0.45 && r.nextFloat() < 0.15) return Blocks.CRYING_OBSIDIAN.defaultBlockState();
            return v > 0.2 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
        });
        for (int k = 0; k < 9; k++) {
            double a = k * Mth.TWO_PI / 9 + r.nextFloat() * 0.4;
            double rad = 15 + r.nextFloat() * 5;
            int h = 7 + r.nextInt(8);
            double lean = 0.12 + r.nextFloat() * 0.1;
            for (int y = 0; y < h; y++) {
                double w = 1.6 * (1 - y / (double) h) + 0.3;
                double cx = Math.cos(a) * (rad - y * lean * 3), cz = Math.sin(a) * (rad - y * lean * 3);
                for (int ox = -2; ox <= 2; ox++)
                    for (int oz = -2; oz <= 2; oz++)
                        if (ox * ox + oz * oz <= w * w) set(l, c.offset((int) Math.round(cx) + ox, y, (int) Math.round(cz) + oz),
                                (r.nextFloat() < 0.06 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
            }
        }
    }

    /** Living flesh underfoot, veins pulsing through it, and a ribcage arched overhead. */
    static void buildFlesh(ServerLevel l, BlockPos c, RandomSource r, ImprovedNoise n) {
        BlockState flesh = ModBlocks.FLESH.get().defaultBlockState(), dark = ModBlocks.FLESH_DARK.get().defaultBlockState(),
                vein = ModBlocks.VEIN.get().defaultBlockState(), pustule = ModBlocks.PUSTULE.get().defaultBlockState(), bone = ModBlocks.BONE.get().defaultBlockState();
        floor(l, c, (dx, dz) -> {
            double v = n.noise(dx * 0.11, 0, dz * 0.11), ridge = Math.abs(n.noise(dx * 0.06, 3, dz * 0.06));
            if (ridge < 0.04) return vein;
            if (r.nextFloat() < 0.008) return pustule;
            return v > 0.1 ? dark : flesh;
        });
        for (int x = -14; x <= 14; x += 4) {   // the ribs
            for (int i = 0; i <= 60; i++) {
                double t = Math.PI * i / 60;
                int z = (int) Math.round(Math.cos(t) * 19), y = (int) Math.round(Math.sin(t) * 14);
                set(l, c.offset(x, y, z), bone);
                set(l, c.offset(x, y + 1, z), bone);
            }
        }
        for (int x = -16; x <= 16; x++) {   // and the spine they hang from
            set(l, c.offset(x, 14, 0), bone);
            set(l, c.offset(x, 15, 0), bone);
            if (Math.floorMod(x, 4) == 2) set(l, c.offset(x, 16, 0), bone);
        }
    }

    /** A moonlit hall: tiled stone, rings of white inlay, and a circle of pale columns. */
    static void buildPalace(ServerLevel l, BlockPos c, RandomSource r) {
        floor(l, c, (dx, dz) -> {
            double d = Math.sqrt(dx * dx + dz * dz);
            for (int ring : new int[]{6, 12, 18}) if (Math.abs(d - ring) < 0.5) return Blocks.QUARTZ_BLOCK.defaultBlockState();
            if (d < 2) return Blocks.SEA_LANTERN.defaultBlockState();
            return ((dx + dz) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
        });
        for (int k = 0; k < 12; k++) {
            double a = k * Mth.TWO_PI / 12;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 19), 0, (int) Math.round(Math.sin(a) * 19));
            set(l, b, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            for (int y = 1; y < 10; y++) set(l, b.above(y), Blocks.QUARTZ_PILLAR.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y));
            set(l, b.above(10), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            set(l, b.offset(0, -1, 0), Blocks.SEA_LANTERN.defaultBlockState());
        }
    }

    /** White sand running down into shallows at the edge, rocks of prismarine, lights glowing up through the sand. */
    static void buildShore(ServerLevel l, BlockPos c, RandomSource r, ImprovedNoise n) {
        floor(l, c, (dx, dz) -> {
            double d = Math.sqrt(dx * dx + dz * dz), v = n.noise(dx * 0.15, 0, dz * 0.15);
            if (d > 17) return Blocks.PRISMARINE.defaultBlockState();
            if (r.nextFloat() < 0.01f) return Blocks.SEA_LANTERN.defaultBlockState();
            return v > 0.35 ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SAND.defaultBlockState();
        });
        for (int dx = -FLOOR_R; dx <= FLOOR_R; dx++)   // the shallows: the outer ring of the floor is water (sunk, so it can't spread over the sand)
            for (int dz = -FLOOR_R; dz <= FLOOR_R; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 17.5 && d <= FLOOR_R) set(l, c.offset(dx, -1, dz), Blocks.WATER.defaultBlockState());
            }
        for (int k = 0; k < 9; k++) {   // rocks standing in the shallows
            double a = k * Mth.TWO_PI / 9 + r.nextFloat() * 0.4;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 19), 0, (int) Math.round(Math.sin(a) * 19));
            int h = 1 + r.nextInt(3);
            for (int y = 0; y < h; y++) {
                set(l, b.above(y), (r.nextBoolean() ? Blocks.DARK_PRISMARINE : Blocks.PRISMARINE_BRICKS).defaultBlockState());
                if (r.nextBoolean()) set(l, b.above(y).east(), Blocks.DARK_PRISMARINE.defaultBlockState());
            }
        }
    }

    /** Moss and roots underfoot, trunks like towers round the edge with roots spreading from them, and leaves overhead. */
    static void buildGrove(ServerLevel l, BlockPos c, RandomSource r, ImprovedNoise n) {
        floor(l, c, (dx, dz) -> {
            double v = n.noise(dx * 0.12, 0, dz * 0.12);
            return v > 0.25 ? Blocks.ROOTED_DIRT.defaultBlockState() : v < -0.2 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
        });
        for (int dx = -FLOOR_R; dx <= FLOOR_R; dx++)
            for (int dz = -FLOOR_R; dz <= FLOOR_R; dz++)
                if (dx * dx + dz * dz <= 18 * 18 && r.nextFloat() < 0.12f)
                    set(l, c.offset(dx, 0, dz), (r.nextFloat() < 0.3f ? Blocks.FLOWERING_AZALEA : r.nextBoolean() ? Blocks.MOSS_CARPET : Blocks.FERN).defaultBlockState());
        for (int k = 0; k < 8; k++) {   // the trunks
            double a = k * Mth.TWO_PI / 8 + r.nextFloat() * 0.3;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 17), 0, (int) Math.round(Math.sin(a) * 17));
            for (int y = 0; y < HEIGHT - 2; y++)
                for (int ox = 0; ox <= 1; ox++)
                    for (int oz = 0; oz <= 1; oz++) set(l, b.offset(ox, y, oz), Blocks.DARK_OAK_LOG.defaultBlockState());
            for (int j = 0; j < 5; j++) {   // roots creeping out from the foot
                double ra = r.nextFloat() * Mth.TWO_PI;
                for (int s = 2; s < 5; s++) set(l, b.offset((int) Math.round(Math.cos(ra) * s), 0, (int) Math.round(Math.sin(ra) * s)), Blocks.MANGROVE_ROOTS.defaultBlockState());
            }
            for (int ox = -4; ox <= 5; ox++)   // a spread of leaves at the top
                for (int oz = -4; oz <= 5; oz++)
                    for (int y = HEIGHT - 5; y < HEIGHT - 1; y++)
                        if (ox * ox + oz * oz < 20 + r.nextInt(8) && r.nextFloat() < 0.75f)
                            set(l, b.offset(ox, y, oz), (r.nextFloat() < 0.2f ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES).defaultBlockState()
                                    .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        }
    }

    /** A pit floored with soul soil and bone, seamed red, ringed with great teeth of bone leaning in. */
    static void buildPit(ServerLevel l, BlockPos c, RandomSource r, ImprovedNoise n) {
        floor(l, c, (dx, dz) -> {
            double v = n.noise(dx * 0.13, 0, dz * 0.13), seam = Math.abs(n.noise(dx * 0.08, 7, dz * 0.08));
            if (seam < 0.04) return Blocks.RED_NETHER_BRICKS.defaultBlockState();
            return v > 0.3 ? Blocks.BONE_BLOCK.defaultBlockState() : v < -0.25 ? Blocks.BASALT.defaultBlockState() : Blocks.SOUL_SOIL.defaultBlockState();
        });
        for (int k = 0; k < 14; k++) {   // the teeth
            double a = k * Mth.TWO_PI / 14 + r.nextFloat() * 0.15;
            double rad = 18.5;
            int h = 7 + r.nextInt(5);
            for (int y = 0; y < h; y++) {
                double in = y * y * 0.035;
                double w = 1.3 * (1 - y / (double) h) + 0.2;
                double cx = Math.cos(a) * (rad - in), cz = Math.sin(a) * (rad - in);
                for (int ox = -1; ox <= 1; ox++)
                    for (int oz = -1; oz <= 1; oz++)
                        if (ox * ox + oz * oz <= w * w) set(l, c.offset((int) Math.round(cx) + ox, y, (int) Math.round(cz) + oz), Blocks.BONE_BLOCK.defaultBlockState());
            }
        }
        for (int k = 0; k < 10; k++) {   // skulls in the soil
            BlockPos b = c.offset(r.nextInt(31) - 15, 0, r.nextInt(31) - 15);
            if (b.distSqr(c) > 9) set(l, b, Blocks.SKELETON_SKULL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, r.nextInt(16)));
        }
    }

    /** A white chapel: pale stone, an aisle strewn with petals, pews on both sides, candles, and tall pillars round it. */
    static void buildChapel(ServerLevel l, BlockPos c, RandomSource r) {
        floor(l, c, (dx, dz) -> {
            if (Math.abs(dx) <= 1) return Blocks.PINK_TERRACOTTA.defaultBlockState();   // the aisle
            return ((dx + dz) & 1) == 0 ? Blocks.CALCITE.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
        });
        for (int dz = -16; dz <= 16; dz++)
            for (int dx = -1; dx <= 1; dx++)
                if (r.nextFloat() < 0.6f) set(l, c.offset(dx, 0, dz), Blocks.PINK_PETALS.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.PinkPetalsBlock.AMOUNT, 1 + r.nextInt(4)));
        BlockState pew = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.SOUTH);
        for (int dz = 4; dz <= 15; dz += 3)   // pews facing the altar, on both sides of the aisle
            for (int dx = 3; dx <= 10; dx++) {
                set(l, c.offset(dx, 0, dz), pew);
                set(l, c.offset(-dx, 0, dz), pew);
            }
        for (int k = 0; k < 10; k++) {   // the pillars
            double a = k * Mth.TWO_PI / 10;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 19), 0, (int) Math.round(Math.sin(a) * 19));
            for (int y = 0; y < 14; y++) set(l, b.above(y), Blocks.QUARTZ_PILLAR.defaultBlockState());
            set(l, b.above(14), Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
            set(l, b.offset(0, 0, 0).relative(Direction.Plane.HORIZONTAL.getRandomDirection(r)), Blocks.WHITE_CANDLE.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3).setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        }
        for (int dx = -2; dx <= 2; dx++)   // the altar behind where she stands
            set(l, c.offset(dx, 0, -5), Blocks.QUARTZ_BRICKS.defaultBlockState());
        for (int dx = -2; dx <= 2; dx += 2)
            set(l, c.offset(dx, 1, -5), Blocks.PINK_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 4)
                    .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
    }

    /** The hall was rebuilt (0.28.1): an older arena without this stamp under its marker is cleared and built again. */
    static final BlockState HALL_STAMP = Blocks.EMERALD_BLOCK.defaultBlockState();

    static boolean upToDate(ServerLevel l, DomainType type, BlockPos c) {
        return type != DomainType.IDLE_DEATH_GAMBLE || l.getBlockState(marker(c).east()).equals(HALL_STAMP);
    }

    /**
     * The gambling hall. A round room walled in black with bands of neon; a roulette wheel for a floor in the middle,
     * ringed in gold, then a patterned carpet; banks of slot cabinets round the walls with stools in front, four card
     * tables with chips on the felt, a chandelier overhead; and on the north side the base of the great machine whose
     * reels turn above it (those are drawn by the client).
     */
    static void buildHall(ServerLevel l, BlockPos c, RandomSource r) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = -WALL_R + 1; dx <= WALL_R - 1; dx++)   // clear whatever an older hall left behind
            for (int dz = -WALL_R + 1; dz <= WALL_R - 1; dz++)
                if (dx * dx + dz * dz < (WALL_R - 1) * (WALL_R - 1))
                    for (int y = 0; y < HEIGHT; y++) if (!l.getBlockState(c.offset(dx, y, dz)).isAir()) set(l, c.offset(dx, y, dz), air);
        BlockState[] neon = {Blocks.VERDANT_FROGLIGHT.defaultBlockState(), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                Blocks.OCHRE_FROGLIGHT.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState()};
        BlockState[] glass = {Blocks.LIME_STAINED_GLASS.defaultBlockState(), Blocks.MAGENTA_STAINED_GLASS.defaultBlockState(),
                Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()};
        BlockState black = Blocks.BLACK_CONCRETE.defaultBlockState(), gold = Blocks.GOLD_BLOCK.defaultBlockState(),
                bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        // ---- the floor: the wheel, a gold ring, the carpet, a dark border with a neon strip
        floor(l, c, (dx, dz) -> {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < 1.6) return gold;
            if (d < 2.5) return black;
            if (d < 7) {
                int sector = (int) Math.floor((Math.atan2(dz, dx) + Math.PI) / Mth.TWO_PI * 37) % 37;
                return sector == 0 ? Blocks.GREEN_CONCRETE.defaultBlockState() : sector % 2 == 0 ? Blocks.RED_CONCRETE.defaultBlockState() : black;
            }
            if (d < 8) return gold;
            if (d < 17) {
                int u = Math.floorMod(dx + dz, 6), v = Math.floorMod(dx - dz, 6);
                if (u == 0 || v == 0) return Blocks.YELLOW_TERRACOTTA.defaultBlockState();
                if (u == 3 && v == 3) return Blocks.PURPLE_TERRACOTTA.defaultBlockState();
                return Blocks.RED_TERRACOTTA.defaultBlockState();
            }
            if (Math.abs(d - 17.5) < 0.5) return neon[Math.floorMod((int) Math.round(Math.atan2(dz, dx) * 8), 4)];
            return Math.floorMod(dx + dz, 3) == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : black;
        });
        // ---- the wall: black, two bands of neon, gold pilasters
        for (int dx = -23; dx <= 23; dx++)
            for (int dz = -23; dz <= 23; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d < 21 || d >= 22.6) continue;
                double a = Math.atan2(dz, dx);
                boolean pilaster = Math.abs(((a / (Mth.TWO_PI / 16)) % 1 + 1) % 1 - 0.5) > 0.47;
                for (int y = 0; y <= 9; y++) {
                    BlockState st = pilaster ? gold : (y == 3 || y == 7) ? neon[Math.floorMod((int) Math.floor(a / (Mth.TWO_PI / 16)), 4)] : black;
                    set(l, c.offset(dx, y, dz), st);
                }
            }
        // ---- the great machine's base under the reels (north), and its lever
        for (int dx = -8; dx <= 8; dx++)
            for (int dz = -20; dz <= -16; dz++)
                for (int y = 0; y <= 5; y++) {
                    boolean front = dz == -16;
                    BlockState st = y == 5 ? gold : front && y == 2 ? neon[Math.floorMod(dx, 4)] : front && y == 4 && Math.abs(dx) <= 6 ? gold : bricks;
                    if (front && y == 1 && Math.abs(dx) <= 2) st = Blocks.GOLD_BLOCK.defaultBlockState();   // the payout tray
                    set(l, c.offset(dx, y, dz), st);
                }
        for (int y = 0; y <= 1; y++) set(l, c.offset(10, y, -17), bricks);
        for (int y = 2; y <= 8; y++) set(l, c.offset(10, y, -17), Blocks.END_ROD.defaultBlockState());
        set(l, c.offset(10, 9, -17), Blocks.RED_CONCRETE.defaultBlockState());
        // ---- banks of slot cabinets round the walls (not on the north side), each with a stool
        for (int k = 0; k < 16; k++) {
            double a = k * Mth.TWO_PI / 16;
            double ax = Math.cos(a), az = Math.sin(a);
            if (az < -0.55) continue;   // the north is the great machine's
            double tx = -az, tz = ax;
            int col = k % 4;
            for (int j = -1; j <= 2; j++) {
                BlockPos b = c.offset((int) Math.round(ax * 18.5 + tx * j), 0, (int) Math.round(az * 18.5 + tz * j));
                if (j == 2) {   // the lever
                    set(l, b, bricks);
                    set(l, b.above(), bricks);
                    set(l, b.above(2), Blocks.LIGHTNING_ROD.defaultBlockState());
                    continue;
                }
                set(l, b, bricks);
                set(l, b.above(), j == 0 ? gold : black);
                set(l, b.above(2), neon[(col + j + 1) % 4]);
                set(l, b.above(3), black);
                set(l, b.above(4), j == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : glass[col]);
                BlockPos screen = c.offset((int) Math.round(ax * 17.5 + tx * j), 2, (int) Math.round(az * 17.5 + tz * j));
                set(l, screen, glass[(col + 2) % 4]);
            }
            BlockPos stool = c.offset((int) Math.round(ax * 15.5), 0, (int) Math.round(az * 15.5));
            set(l, stool, Blocks.DARK_OAK_FENCE.defaultBlockState());
            set(l, stool.above(), Blocks.RED_CARPET.defaultBlockState());
        }
        // ---- four card tables: green felt in a dark-wood rail, chips stacked on it, stools round it
        for (int k = 0; k < 4; k++) {
            double a = Mth.PI / 4 + k * Mth.HALF_PI;
            int tx = (int) Math.round(Math.cos(a) * 11.5), tz = (int) Math.round(Math.sin(a) * 11.5);
            for (int dx = -2; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    boolean rail = dx == -2 || dx == 1 || dz == -1 || dz == 1;
                    set(l, c.offset(tx + dx, 0, tz + dz), rail ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.GREEN_WOOL.defaultBlockState());
                }
            set(l, c.offset(tx - 1, 1, tz), Blocks.RED_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 4)
                    .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            set(l, c.offset(tx, 1, tz), Blocks.WHITE_CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 2 + k % 2)
                    .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
            for (int[] o : new int[][]{{-3, 0}, {2, 0}, {-1, -2}, {0, 2}}) {
                set(l, c.offset(tx + o[0], 0, tz + o[1]), Blocks.DARK_OAK_FENCE.defaultBlockState());
                set(l, c.offset(tx + o[0], 1, tz + o[1]), Blocks.RED_CARPET.defaultBlockState());
            }
        }
        // ---- the chandelier: a ring of lanterns on chains round a glowing heart
        for (int y = 15; y <= 20; y++) set(l, c.offset(0, y, 0), Blocks.CHAIN.defaultBlockState());
        set(l, c.offset(0, 14, 0), gold);
        set(l, c.offset(0, 13, 0), Blocks.SHROOMLIGHT.defaultBlockState());
        for (int k = 0; k < 8; k++) {
            double a = k * Mth.TWO_PI / 8;
            BlockPos b = c.offset((int) Math.round(Math.cos(a) * 3.2), 0, (int) Math.round(Math.sin(a) * 3.2));
            for (int y = 16; y <= 20; y++) set(l, b.above(y), Blocks.CHAIN.defaultBlockState());
            set(l, b.above(15), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        }
    }

    private DomainArena() {}
}
