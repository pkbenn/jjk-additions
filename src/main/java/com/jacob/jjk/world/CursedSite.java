package com.jacob.jjk.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * A cursed site placed in the world: one structure type for all four kinds (the "kind" field in its JSON picks which).
 * Surface kinds only go where the ground is dry and fairly level.
 * JJK Additions: "place" says which dimension's ground rules it follows. In the Nether it stands on a cavern floor and
 * hollows out its own room; in the End it needs an outer island and gets its own underside where it overhangs the void.
 */
public class CursedSite extends Structure {
    public static final String OVERWORLD = "overworld", NETHER = "nether", END = "end";
    public static final MapCodec<CursedSite> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("kind").forGetter(s -> s.kind.id),
            Codec.STRING.optionalFieldOf("place", OVERWORLD).forGetter(s -> s.place)
    ).apply(i, (settings, kind, place) -> new CursedSite(settings, SiteKind.byId(kind), place)));

    /** The Nether's lava sea, and the lowest its roof hangs; the main End island and the bare ring round it. */
    static final int NETHER_SEA = 32, NETHER_ROOF = 122, END_RING = 1024;

    final SiteKind kind;
    final String place;

    public CursedSite(StructureSettings settings, SiteKind kind, String place) {
        super(settings);
        this.kind = kind;
        this.place = place;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        if (kind.encounter() && !kept(ctx.random())) return Optional.empty();
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
        if (place.equals(NETHER)) return nether(ctx, x, z);
        if (place.equals(END)) return end(ctx, x, z);
        var gen = ctx.chunkGenerator();
        int y = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        int floor = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
        if (y - floor > 0 || y <= gen.getSeaLevel()) return Optional.empty();   // under water
        if (y + kind.below - 4 < ctx.heightAccessor().getMinBuildHeight()) return Optional.empty();   // no room below (the womb's cavern)
        // sample the ground across the whole footprint, the edges included: a site this big can hang off a cliff even
        // when its middle is flat. Water anywhere rules it out; so does a drop the foundations couldn't reach.
        int lo = y, hi = y;
        for (double f : new double[]{0.45, 1.0}) {
            int r = (int) Math.round((kind.half - 2) * f);
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI / 6;
                int ox = (int) Math.round(Math.cos(a) * r), oz = (int) Math.round(Math.sin(a) * r);
                int h = gen.getFirstOccupiedHeight(x + ox, z + oz, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
                int fl = gen.getFirstOccupiedHeight(x + ox, z + oz, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
                if (h - fl > 0) return Optional.empty();
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        }
        if (hi - lo > (kind == SiteKind.WOMB ? 12 : 10)) return Optional.empty();   // too steep to build on
        return at(ctx, new BlockPos(x, Math.round((lo + hi + 2 * y) / 4f), z));   // between the high and low ground, leaning to the middle
    }

    /** The grid the encounters are laid out on, in chunks (the structure sets): the config thins it out to the spacing asked for. */
    static final int ENCOUNTER_GRID = 14;

    private boolean kept(net.minecraft.util.RandomSource r) {
        double want = com.jacob.jjk.config.CurseNumbers.get(place.equals(END) ? "encounters.endSpacing" : "encounters.netherSpacing"), k = ENCOUNTER_GRID / Math.max(ENCOUNTER_GRID, want);
        // measured: about this share of grid spots have the ground (and, in the Nether, the biome) for one at all
        return r.nextDouble() < k * k / (place.equals(END) ? 0.27 : 0.21) && (kind != SiteKind.WAREHOUSE || r.nextDouble() < com.jacob.jjk.config.CurseNumbers.get("encounters.warehouseShare"));
    }

    /** A cavern floor above the lava sea with room for the whole site under the roof, and open on enough sides to be found. */
    private Optional<GenerationStub> nether(GenerationContext ctx, int x, int z) {
        int top = Math.min(NETHER_ROOF - kind.above, 100), bottom = Math.max(NETHER_SEA + 2, ctx.heightAccessor().getMinBuildHeight() + 4 - kind.below);
        var column = ctx.chunkGenerator().getBaseColumn(x, z, ctx.heightAccessor(), ctx.randomState());
        int y = -1;
        for (int k = top; k >= bottom && y < 0; k--) {
            if (!solid(column.getBlock(k))) continue;
            boolean open = true;
            for (int d = 1; d <= 10 && open; d++) open = column.getBlock(k + d).isAir();
            if (open) y = k;
        }
        if (y < 0) return Optional.empty();
        int clear = 0;
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            var side = ctx.chunkGenerator().getBaseColumn(x + (int) Math.round(Math.cos(a) * kind.half), z + (int) Math.round(Math.sin(a) * kind.half), ctx.heightAccessor(), ctx.randomState());
            if (side.getBlock(y + 4).isAir()) clear++;
        }
        return clear < 3 ? Optional.empty() : at(ctx, new BlockPos(x, y, z));
    }

    static boolean solid(net.minecraft.world.level.block.state.BlockState s) {
        return !s.isAir() && s.getFluidState().isEmpty();
    }

    /** An outer island with land under the middle and most of the footprint; the rest hangs over the void on its own underside. */
    private Optional<GenerationStub> end(GenerationContext ctx, int x, int z) {
        if ((long) x * x + (long) z * z < (long) END_RING * END_RING) return Optional.empty();
        var gen = ctx.chunkGenerator();
        int y = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
        if (y < 40 || y + kind.below - 4 < ctx.heightAccessor().getMinBuildHeight()) return Optional.empty();
        int land = 0;
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6, r = kind.half * (k % 2 == 0 ? 0.5 : 0.95);
            int h = gen.getFirstOccupiedHeight(x + (int) Math.round(Math.cos(a) * r), z + (int) Math.round(Math.sin(a) * r), Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
            if (h > y + 10) return Optional.empty();
            if (h > y - 16) land++;
        }
        return land < 7 ? Optional.empty() : at(ctx, new BlockPos(x, y, z));
    }

    private Optional<GenerationStub> at(GenerationContext ctx, BlockPos at) {
        long seed = ctx.random().nextLong();
        int orient = ctx.random().nextInt(4);
        int variant = ctx.random().nextInt(4);
        return Optional.of(new GenerationStub(at, b -> b.addPiece(new CursedSitePiece(kind, at, seed, orient, variant, place))));
    }

    @Override
    public StructureType<?> type() {
        return ModWorld.CURSED_SITE.get();
    }
}
