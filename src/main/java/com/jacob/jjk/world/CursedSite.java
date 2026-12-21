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
 */
public class CursedSite extends Structure {
    public static final MapCodec<CursedSite> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("kind").forGetter(s -> s.kind.id)
    ).apply(i, (settings, kind) -> new CursedSite(settings, SiteKind.byId(kind))));

    final SiteKind kind;

    public CursedSite(StructureSettings settings, SiteKind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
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
        BlockPos at = new BlockPos(x, Math.round((lo + hi + 2 * y) / 4f), z);   // between the high and low ground, leaning to the middle
        long seed = ctx.random().nextLong();
        int orient = ctx.random().nextInt(4);
        int variant = ctx.random().nextInt(4);
        return Optional.of(new GenerationStub(at, b -> b.addPiece(new CursedSitePiece(kind, at, seed, orient, variant))));
    }

    @Override
    public StructureType<?> type() {
        return ModWorld.CURSED_SITE.get();
    }
}
