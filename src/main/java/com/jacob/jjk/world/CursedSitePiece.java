package com.jacob.jjk.world;

import com.jacob.jjk.JJKMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * One cursed site, placed from its structure template. postProcess runs once per chunk the site overlaps; each run
 * places the template clipped to that chunk, so the pieces line up.
 */
public class CursedSitePiece extends StructurePiece {
    final SiteKind kind;
    final BlockPos origin;
    final long seed;
    final int orient, variant;
    /** JJK Additions: which dimension's ground it was built for (see CursedSite). */
    final String place;

    public CursedSitePiece(SiteKind kind, BlockPos origin, long seed, int orient, int variant) {
        this(kind, origin, seed, orient, variant, CursedSite.OVERWORLD);
    }

    public CursedSitePiece(SiteKind kind, BlockPos origin, long seed, int orient, int variant, String place) {
        super(ModWorld.CURSED_SITE_PIECE.get(), 0, box(kind, origin));
        this.kind = kind;
        this.origin = origin;
        this.seed = seed;
        this.orient = orient;
        this.variant = variant;
        this.place = place;
    }

    public CursedSitePiece(StructurePieceSerializationContext ctx, CompoundTag tag) {
        super(ModWorld.CURSED_SITE_PIECE.get(), tag);
        this.kind = SiteKind.byId(tag.getString("kind"));
        this.origin = new BlockPos(tag.getInt("ox"), tag.getInt("oy"), tag.getInt("oz"));
        this.seed = tag.getLong("seed");
        this.orient = tag.getInt("orient");
        this.variant = tag.getInt("variant");
        this.place = tag.contains("place") ? tag.getString("place") : CursedSite.OVERWORLD;
    }

    static BoundingBox box(SiteKind k, BlockPos o) {
        return new BoundingBox(o.getX() - k.half, o.getY() + k.below, o.getZ() - k.half, o.getX() + k.half, o.getY() + k.above, o.getZ() + k.half);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
        tag.putString("kind", kind.id);
        tag.putInt("ox", origin.getX());
        tag.putInt("oy", origin.getY());
        tag.putInt("oz", origin.getZ());
        tag.putLong("seed", seed);
        tag.putInt("orient", orient);
        tag.putInt("variant", variant);
        tag.putString("place", place);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        if (place.equals(CursedSite.NETHER)) hollow(level, box);
        if (!placeTemplate(level, box)) com.mojang.logging.LogUtils.getLogger().warn("No structure template for the cursed {} (variant {})", kind.id, variant);
    }

    /** Carves a domed room out of the netherrack, so the site doesn't generate with its walls full of rock. */
    void hollow(WorldGenLevel level, BoundingBox box) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), origin.getX() - kind.half); x <= Math.min(box.maxX(), origin.getX() + kind.half); x++)
            for (int z = Math.max(box.minZ(), origin.getZ() - kind.half); z <= Math.min(box.maxZ(), origin.getZ() + kind.half); z++) {
                double dx = x - origin.getX(), dz = z - origin.getZ(), r = (dx * dx + dz * dz) / (2.0 * kind.half * kind.half);   // (reaches the corners)
                int top = Math.min(CursedSite.NETHER_ROOF, origin.getY() + (int) Math.round(kind.above * Math.sqrt(Math.max(0, 1 - r))));
                for (int y = origin.getY() + 1; y <= top; y++)
                    if (!level.getBlockState(p.set(x, y, z)).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
    }

    /** What fills the gap under it here, and how deep: over the void it tapers off like an island's own underside. */
    BlockState foundation() {
        return place.equals(CursedSite.NETHER) ? Blocks.NETHERRACK.defaultBlockState() : place.equals(CursedSite.END) ? Blocks.END_STONE.defaultBlockState() : kind.foundation();
    }

    int foundationDepth(BlockPos at) {
        if (!place.equals(CursedSite.END)) return FOUNDATION_DEPTH;
        double r = Math.hypot(at.getX() - origin.getX(), at.getZ() - origin.getZ()) / kind.half;
        return 3 + (int) Math.round(18 * Math.max(0, 1 - r));
    }

    /** How far down foundations reach before giving up (a site only goes where the ground is within this of it). */
    static final int FOUNDATION_DEPTH = 32;

    /**
     * Places the site's structure template (data/jjk/structure/<kind>_<variant>.nbt, or <kind>.nbt), rotated about its
     * centre so that its ground layer (kind.ground) sits at the origin. Only the part inside this chunk is written; the
     * columns under it are then filled down to the ground so nothing hangs over a dip. False if there is no template.
     */
    boolean placeTemplate(WorldGenLevel level, BoundingBox box) {
        var mgr = level.getLevel().getServer().getStructureManager();
        var t = mgr.get(JJKMod.id(kind.id + "_" + variant)).or(() -> mgr.get(JJKMod.id(kind.id)));
        if (t.isEmpty()) return false;
        StructureTemplate tpl = t.get();
        Vec3i size = tpl.getSize();
        BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
        BlockPos offset = origin.offset(-pivot.getX(), -kind.ground, -pivot.getZ());
        StructurePlaceSettings set = new StructurePlaceSettings()
                .setRotation(rotation(orient))
                .setRotationPivot(pivot)
                .setBoundingBox(box)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK)
                .setKnownShape(false);   // let fences, windows, benches and roofs join up with their neighbours as they are placed
        RandomSource rnd = RandomSource.create(seed);
        tpl.placeInWorld(level, offset, offset, set, rnd, 2);
        // foundations: under every column the template fills, so nothing hangs over a dip or a slope. Two passes: from
        // the template's bottom layer, and from just under its ground layer (the womb's bottom layer is its cavern,
        // deep underground; what stands on its surface needs holding up too).
        BlockState fill = foundation();
        for (int layer : kind.ground > 2 ? new int[]{0, kind.ground - 2} : new int[]{0})
            for (int x = 0; x < size.getX(); x++)
                for (int z = 0; z < size.getZ(); z++) {
                    BlockPos bottom = StructureTemplate.calculateRelativePosition(set, new BlockPos(x, layer, z)).offset(offset);
                    if (!box.isInside(bottom) || level.getBlockState(bottom).isAir()) continue;
                    for (int d = 1, deep = foundationDepth(bottom); d <= deep; d++) {
                        BlockPos p = bottom.below(d);
                        if (!box.isInside(p)) break;
                        BlockState here = level.getBlockState(p);
                        if (!(here.isAir() || here.canBeReplaced() || !here.getFluidState().isEmpty())) break;
                        level.setBlock(p, fill, 2);
                    }
                }
        return true;
    }

    static Rotation rotation(int orient) {
        return switch (orient) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    public static final class Site {
        public static ResourceKey<LootTable> table(String name) {
            return ResourceKey.create(Registries.LOOT_TABLE, JJKMod.id("chests/" + name));
        }
    }
}
