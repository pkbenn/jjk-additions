package com.jacob.jjk.world;

/** The kinds of cursed site, from the most common and weakest to the rarest and deadliest. */
public enum SiteKind {
    SHRINE("shrine", 41, -2, 43, 20, 2),
    SCHOOL("school", 36, -2, 37, 20, 2),
    WOMB("womb", 34, -46, 33, 20, 46),
    SANCTUM("sanctum", 38, -3, 48, 24, 3),
    /** The Ruined Chapel: Rika's. The rarest of all, and the only place she's ever found. */
    CHAPEL("chapel", 40, -2, 57, 24, 2),
    /** JJK Additions: the Sealed Gate, Kenjaku's. */
    GATE("gate", 24, -2, 22, 24, 2),
    /** JJK Additions 0.61: the Hatching Cocoon (crimson forest) and the Floating Pavilion (the End), each with a boss of its own. */
    COCOON("cocoon", 20, -3, 26, 16, 3),
    PAVILION("pavilion", 22, -2, 40, 11, 2),
    // the six encounters: waves of ordinary curses and locked chests (see Encounter)
    PIT("pit", 16, -26, 12, 11, 26),
    DETENTION("detention", 18, -2, 14, 15, 2),
    PLATFORM("platform", 20, -16, 10, 16, 16),
    PARADE("parade", 20, -2, 16, 13, 2),
    COLONY("colony", 16, -2, 16, 9, 2),
    WAREHOUSE("warehouse", 18, -2, 12, 14, 2);

    public final String id;
    /** Half-width of its footprint, how far below and above its base it reaches, and how close a player wakes it. */
    public final int half, below, above, wakeRadius;
    /** The template layer that sits at ground level (the layers under it are foundation). */
    public final int ground;

    SiteKind(String id, int half, int below, int above, int wakeRadius, int ground) {
        this.ground = ground;
        this.id = id;
        this.half = half;
        this.below = below;
        this.above = above;
        this.wakeRadius = wakeRadius;
    }

    public boolean encounter() {
        return ordinal() >= PIT.ordinal();
    }

    /** What fills the gap under a site built over a dip. */
    public net.minecraft.world.level.block.state.BlockState foundation() {
        return (this == WOMB ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState();
    }

    public static SiteKind byId(String id) {
        for (SiteKind k : values()) if (k.id.equals(id)) return k;
        return SHRINE;
    }
}
