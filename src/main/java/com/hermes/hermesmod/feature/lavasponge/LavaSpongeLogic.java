package com.hermes.hermesmod.feature.lavasponge;

/**
 * Pure-logic helpers for the <b>Lava Sponge</b> feature.
 *
 * <p>The lava sponge is a custom block that, when placed, absorbs
 * nearby lava into a block entity (capacity {@value #MAX_CAPACITY}
 * blocks). Sneak+use drains the stored lava back into the world.
 *
 * <p>This class is pure logic — the only mutable state is a single
 * integer (the stored lava count), so it's easy to unit test.
 */
public final class LavaSpongeLogic {

    /** Absorption radius in blocks (1 → 3×3×3 cube = 27 blocks). */
    public static final int ABSORB_RADIUS = 1;

    /**
     * Maximum number of lava blocks a single sponge can store —
     * the size of the 3×3×3 absorption cube.
     */
    public static final int MAX_CAPACITY = (ABSORB_RADIUS * 2 + 1)
            * (ABSORB_RADIUS * 2 + 1)
            * (ABSORB_RADIUS * 2 + 1);

    private LavaSpongeLogic() {}

    /**
     * @return true if the given block id corresponds to a lava block
     *         (either source or flowing). The id is the lower-case
     *         string path of the block's Identifier, e.g. {@code "lava"}.
     */
    public static boolean isAbsorbable(String blockId, boolean isSource) {
        return "lava".equals(blockId);
    }

    /**
     * Add {@code delta} to a stored count, capped at {@code capacity}.
     * Used both for accumulating absorption counts and (mutatis mutandis)
     * for clamping on overflow.
     */
    public static int clampedAdd(int current, int delta, int capacity) {
        long sum = (long) current + (long) delta;
        if (sum < 0) return 0;
        if (sum > capacity) return capacity;
        return (int) sum;
    }

    /**
     * @return true if the sponge has any stored lava to release.
     */
    public static boolean canRelease(int stored) {
        return stored > 0;
    }

    /**
     * Decrement the stored count by 1 (releasing one block of lava).
     * Clamps to 0.
     */
    public static int releaseOne(int stored) {
        return Math.max(0, stored - 1);
    }
}
