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
    GATE("gate", 24, -2, 22, 24, 2);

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

    /** What fills the gap under a site built over a dip. */
    public net.minecraft.world.level.block.state.BlockState foundation() {
        return (this == WOMB ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState();
    }

    public static SiteKind byId(String id) {
        for (SiteKind k : values()) if (k.id.equals(id)) return k;
        return SHRINE;
    }
}
