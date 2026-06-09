package com.hermes.hermesmod.feature.ores;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure-logic helpers for the <b>Ores Compass</b> feature.
 *
 * <p>The Ores Compass points the player toward the nearest ore of a
 * configured type (diamond, deepslate diamond, ancient debris,
 * emerald, gold) within a 64-block radius. The list of ores is
 * given as {@code List<BlockPos>} — the test suite uses a fixed
 * list, the runtime uses a streamed world scan.
 *
 * <h2>1.0.26 rewrite: lock-on, vertical, pings</h2>
 *
 * <p>Prior to 1.0.26, the compass had three problems the user
 * reported repeatedly:
 * <ol>
 *   <li><b>No vertical indicator.</b> The action-bar text said
 *       "Closest ore: 23 blocks N" but never whether the ore was
 *       up or down. 1.0.26 adds a {@link #verticalDelta} and
 *       {@link #verticalArrow} helper so the text reads
 *       "23 blocks NE  ↑5" (5 blocks up).</li>
 *   <li><b>Coarse NESW labels were unreliable.</b> When two veins
 *       were at similar distances on different axes, the label
 *       flipped between N and E every update, giving the player
 *       no useful direction. 1.0.26 keeps the 8-way cardinals
 *       for the text but additionally uses a fine-grained
 *       16-direction arrow glyph (↑↗→↘↓↙←↖) via
 *       {@link #angleToArrow(float)} so the player can read the
 *       direction at a glance without parsing English.</li>
 *   <li><b>Vein-flip near ore.</b> The hardest problem: when the
 *       player walked past a single ore in vein A, the "nearest"
 *       sometimes flipped to a single ore in vein B on the other
 *       side of the player that happened to be at the same
 *       distance. The indicator jerked without giving useful
 *       guidance. 1.0.26 fixes this with two mechanisms:
 *       <ul>
 *         <li><b>Lock-on / hysteresis</b>: {@link #chooseTargetWithLock}
 *             keeps tracking the previous target unless a
 *             different ore is at least {@link #LOCK_ON_RATIO}
 *             closer (default 0.75x — i.e. 25% closer). A
 *             single ore one block closer than vein A cannot
 *             steal the lock from vein A; a vein B that's
 *             meaningfully closer can.</li>
 *         <li><b>Metal-detector pings</b>: continuous audio
 *             feedback via {@link #pingIntervalTicks} whose
 *             interval shrinks as the player approaches. Once
 *             inside the {@link #HOT_RADIUS} (6 blocks), the
 *             action bar switches to a "FOUND!" message and the
 *             pings accelerate. The pings are the
 *             "are we still on the right vein" signal — the
 *             player walks toward the source of the pings, not
 *             the text label.</li>
 *       </ul></li>
 * </ol>
 *
 * <h2>Pure functions exposed for testing</h2>
 * <ul>
 *   <li>{@link #squaredDistance(BlockPos, BlockPos)}</li>
 *   <li>{@link #findNearest(BlockPos, List)}</li>
 *   <li>{@link #findNearestWithin(BlockPos, List, int)}</li>
 *   <li>{@link #angleDegrees(BlockPos, BlockPos, float)} — converts
 *       a vector to a compass bearing (0° = +Z, 90° = -X, etc.).</li>
 *   <li>{@link #angleToCompassLabel(float)}</li>
 *   <li>{@link #angleToArrow(float)} — 16-direction arrow glyph
 *       for fine-grained direction readout (1.0.26+).</li>
 *   <li>{@link #verticalDelta(BlockPos, BlockPos)}</li>
 *   <li>{@link #verticalArrow(int)}</li>
 *   <li>{@link #chooseTargetWithLock(BlockPos, BlockPos, BlockPos, List)}
 *       — lock-on hysteresis (1.0.26+).</li>
 *   <li>{@link #pingIntervalTicks(int)} — metal-detector cadence
 *       (1.0.26+).</li>
 *   <li>{@link #pingPitch(int)} — note-block pitch (1.0.26+).</li>
 *   <li>{@link #isInHotRange(int)} — true if a squared distance is
 *       inside the "FOUND!" radius (1.0.26+).</li>
 * </ul>
 */
public final class OresCompassLogic {

    /** Default search radius in blocks. */
    public static final int DEFAULT_RADIUS = 64;

    /** Squared radius for {@link #findNearestWithin}. */
    public static final int DEFAULT_RADIUS_SQUARED = DEFAULT_RADIUS * DEFAULT_RADIUS;

    /**
     * Squared radius inside which the player is "on top of" an
     * ore and the action bar switches to a "FOUND!" message
     * (1.0.26+). 6 blocks is small enough that the player knows
     * they're literally standing on the vein and should start
     * mining, but large enough that the trigger fires before
     * they walk past the vein.
     */
    public static final int HOT_RADIUS = 6;
    public static final int HOT_RADIUS_SQUARED = HOT_RADIUS * HOT_RADIUS;

    /**
     * Lock-on ratio (1.0.26+). A different ore can only steal
     * the lock from the current target if its <b>squared</b>
     * distance is at most {@code LOCK_ON_RATIO_SQUARED} times
     * the current target's squared distance. 0.75 (squared
     * ≈0.5625) means the candidate must be at least ~25% closer
     * in straight-line terms — generous enough that a stray
     * single ore in a different vein can't flip the indicator,
     * strict enough that walking toward a different vein will
     * eventually re-target.
     */
    public static final double LOCK_ON_RATIO = 0.75;

    /**
     * Squared form of {@link #LOCK_ON_RATIO}. We compare squared
     * distances (cheap integer math, no sqrt) so the lock-on
     * check stays a single multiplication.
     */
    public static final double LOCK_ON_RATIO_SQUARED = LOCK_ON_RATIO * LOCK_ON_RATIO;

    /**
     * Minimum ticks between pings (1.0.26+). The pings
     * accelerate as the player gets closer; this is the floor so
     * the sound doesn't become a continuous buzz at zero range.
     */
    public static final int MIN_PING_INTERVAL_TICKS = 5;

    /**
     * Fixed ping interval in ticks (1.0.27+). The 1.0.26 distance-
     * driven cadence (16 ticks at 64 blocks, 5 ticks at close
     * range) was reported by the user as too aggressive — the
     * pings became a continuous buzz at close range and were
     * irritating. The 1.0.27 design uses a single fixed
     * heartbeat regardless of distance: 100 ticks = 5 seconds.
     * Pitch still varies with distance (closer = higher) so the
     * player gets a "you're getting warmer" signal via tone, not
     * via spam.
     */
    public static final int PING_INTERVAL_TICKS = 100;

    /**
     * Default state of the per-mod sound toggle (1.0.27+). The
     * user reported the 1.0.26 sound as irritating, so the new
     * default is OFF. Players re-enable with
     * {@code /orescompass sound on} (see
     * {@code OresCompassBootstrap#registerCommand}).
     */
    public static final boolean SOUND_ENABLED_DEFAULT = false;

    private OresCompassLogic() {}

    /** Squared euclidean distance between two positions. */
    public static int squaredDistance(BlockPos a, BlockPos b) {
        int dx = a.getX() - b.getX();
        int dy = a.getY() - b.getY();
        int dz = a.getZ() - b.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Return the nearest ore position to {@code from}, or {@code null}
     * if {@code ores} is empty.
     */
    public static BlockPos findNearest(BlockPos from, List<BlockPos> ores) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(ores, "ores");
        if (ores.isEmpty()) {
            return null;
        }
        BlockPos best = null;
        int bestDist = Integer.MAX_VALUE;
        for (BlockPos p : ores) {
            int d = squaredDistance(from, p);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    /** Same as {@link #findNearest} but only considers ores within the given squared radius. */
    public static BlockPos findNearestWithin(BlockPos from, List<BlockPos> ores, int radiusSquared) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(ores, "ores");
        if (ores.isEmpty()) {
            return null;
        }
        BlockPos best = null;
        int bestDist = Integer.MAX_VALUE;
        for (BlockPos p : ores) {
            int d = squaredDistance(from, p);
            if (d <= radiusSquared && d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    /**
     * Bearing in degrees (0..360) from {@code origin} to {@code target}.
     * 0° = +Z (south), 90° = -X (west), 180° = -Z (north), 270° = +X (east).
     * Yaw is ignored (we want a 2D bearing for the compass).
     */
    public static float angleDegrees(BlockPos origin, BlockPos target, float yawOffset) {
        double dx = target.getX() - origin.getX();
        double dz = target.getZ() - origin.getZ();
        double deg = Math.toDegrees(Math.atan2(-dx, dz));
        // rotate by yaw offset (player's facing) so 0° = "straight ahead"
        deg += yawOffset;
        // normalize to [0, 360)
        while (deg < 0) deg += 360;
        while (deg >= 360) deg -= 360;
        return (float) deg;
    }

    /** Convert a bearing (0..360) to a cardinal direction label. */
    public static String angleToCompassLabel(float deg) {
        // Use 8 cardinal/intercardinal labels.
        float normalized = ((deg % 360) + 360) % 360;
        String[] labels = {
                "S",  // 0
                "SW", // 45
                "W",  // 90
                "NW", // 135
                "N",  // 180
                "NE", // 225
                "E",  // 270
                "SE", // 315
        };
        int idx = (int) Math.round(normalized / 45.0) % 8;
        return labels[idx];
    }

    /**
     * Convert a bearing to one of 16 arrow glyphs (1.0.26+).
     * 22.5° steps give the player a fine-grained direction at a
     * glance without parsing English — the arrow points the way
     * even if the player can't read the chat line quickly.
     *
     * <p>The glyph set is the 8 cardinal arrows plus the 8
     * intercardinals (↑↗→↘↓↙←↖). The angle-to-glyph mapping is
     * aligned with {@link #angleToCompassLabel} so a 0° bearing
     * maps to "S" and "↓" simultaneously.
     */
    public static String angleToArrow(float deg) {
        float normalized = ((deg % 360) + 360) % 360;
        String[] arrows = {
                "↓",   // 0   (S)
                "↙",  // 22.5 (SSW)
                "↙",  // 45  (SW)
                "↙",  // 67.5 (WSW)
                "←",   // 90  (W)
                "↖",  // 112.5 (WNW)
                "↖",  // 135 (NW)
                "↖",  // 157.5 (NNW)
                "↑",   // 180 (N)
                "↗",  // 202.5 (NNE)
                "↗",  // 225 (NE)
                "↗",  // 247.5 (ENE)
                "→",   // 270 (E)
                "↘",  // 292.5 (ESE)
                "↘",  // 315 (SE)
                "↘",  // 337.5 (SSE)
        };
        int idx = (int) Math.round(normalized / 22.5) % 16;
        return arrows[idx];
    }

    /**
     * Vertical delta from {@code origin} to {@code target} (1.0.26+).
     * Positive = ore is above the player; negative = below.
     * This is a signed integer, not squared.
     */
    public static int verticalDelta(BlockPos origin, BlockPos target) {
        return target.getY() - origin.getY();
    }

    /**
     * Convert a vertical delta to a compact arrow + magnitude
     * string for the action bar (1.0.26+).
     *
     * <p>Output examples:
     * <ul>
     *   <li>{@code verticalArrow(7)} = {@code "↑7"}</li>
     *   <li>{@code verticalArrow(-3)} = {@code "↓3"}</li>
     *   <li>{@code verticalArrow(0)} = {@code "="}</li>
     * </ul>
     */
    public static String verticalArrow(int dy) {
        if (dy > 0) return "↑" + dy;
        if (dy < 0) return "↓" + (-dy);
        return "=";
    }

    /**
     * Lock-on / hysteresis (1.0.26+).
     *
     * <p>Choose the new compass target given:
     * <ul>
     *   <li>{@code origin} — the player's current position</li>
     *   <li>{@code currentTarget} — the vein the compass is
     *       currently locked onto (or {@code null} for "no lock
     *       yet")</li>
     *   <li>{@code allOres} — every ore position the scan found</li>
     * </ul>
     *
     * <p>The return value is:
     * <ul>
     *   <li>The same as {@code currentTarget} if the current
     *       target is still within {@link #DEFAULT_RADIUS_SQUARED}
     *       AND no other ore is at least {@code 1 - LOCK_ON_RATIO}
     *       closer (i.e. at most {@code LOCK_ON_RATIO} times the
     *       current target's squared distance).</li>
     *   <li>Otherwise, the nearest ore within
     *       {@link #DEFAULT_RADIUS_SQUARED}.</li>
     *   <li>{@code null} if no ore is within range.</li>
     * </ul>
     *
     * <p>This is the function the runtime calls every update
     * tick. By keeping the current target when a new candidate
     * is only marginally closer, the indicator stops
     * "flickering" between two veins at similar distance. The
     * 0.75 ratio is aggressive enough that walking toward a
     * different vein (which gets progressively closer) WILL
     * re-target, but a single ore one block closer than the
     * current vein CANNOT.
     *
     * <p>Pure for testability. Tests use {@code String}
     * placeholders for ore identities to exercise the
     * lock-on logic without Minecraft API in the classpath.
     */
    public static <T> T chooseTargetWithLock(T currentTarget,
                                              BlockPos origin,
                                              List<T> allOres,
                                              java.util.function.Function<T, BlockPos> positionOf,
                                              java.util.function.BiPredicate<BlockPos, BlockPos> withinRange) {
        if (allOres == null || allOres.isEmpty()) {
            return null;
        }
        // Find the absolute nearest in range.
        T nearest = null;
        int nearestDist = Integer.MAX_VALUE;
        for (T ore : allOres) {
            BlockPos p = positionOf.apply(ore);
            if (!withinRange.test(origin, p)) {
                continue;
            }
            int d = squaredDistance(origin, p);
            if (d < nearestDist) {
                nearestDist = d;
                nearest = ore;
            }
        }
        if (nearest == null) {
            return null;
        }
        // Apply lock-on: if the current target is still in range,
        // keep it unless a different ore is meaningfully closer.
        // We compare SQUARED distances (cheap, no sqrt) against
        // LOCK_ON_RATIO_SQUARED so "meaningfully closer" is the
        // straight-line distance ratio. The candidate steals the
        // lock when nearestDist² < curDist² * LOCK_ON_RATIO_SQUARED
        // (i.e. the candidate is at least LOCK_ON_RATIO as close in
        // straight-line terms). Otherwise the lock holds.
        if (currentTarget != null) {
            BlockPos curPos = positionOf.apply(currentTarget);
            if (withinRange.test(origin, curPos)) {
                int curDist = squaredDistance(origin, curPos);
                if (nearestDist >= (int) (curDist * LOCK_ON_RATIO_SQUARED)) {
                    return currentTarget;
                }
            }
        }
        return nearest;
    }

    /**
     * Convenience overload for the live-world case: the
     * "ore" IS its {@code BlockPos}.
     */
    public static BlockPos chooseTargetWithLock(BlockPos currentTarget,
                                                 BlockPos origin,
                                                 List<BlockPos> allOres) {
        return chooseTargetWithLock(
                currentTarget, origin, allOres,
                p -> p,                 // ore IS its position
                (o, p) -> squaredDistance(o, p) <= DEFAULT_RADIUS_SQUARED);
    }

    /**
     * Ticks between proximity pings (1.0.27+). The 1.0.26 version
     * used a distance-driven interval (16 ticks at 64 blocks,
     * 5 ticks at close range) which the user reported as too
     * aggressive. The 1.0.27 version uses a single fixed
     * heartbeat (5 seconds = {@link #PING_INTERVAL_TICKS} ticks)
     * regardless of distance. The {@code distance} parameter is
     * kept for signature stability and is ignored.
     */
    public static int pingIntervalTicks(int distance) {
        return PING_INTERVAL_TICKS;
    }

    /**
     * Note-block pitch for the proximity ping (1.0.26+).
     * Higher pitch = closer ore. Mapped from distance to a
     * 0.5..2.0 range (the note-block sound accepts pitches in
     * roughly that range). At 64 blocks: 0.5. At 0: 2.0.
     */
    public static float pingPitch(int distance) {
        if (distance < 0) distance = 0;
        if (distance > DEFAULT_RADIUS) distance = DEFAULT_RADIUS;
        float t = (float) distance / DEFAULT_RADIUS;   // 0..1
        return 2.0f - 1.5f * t;                          // 2.0 (close) .. 0.5 (far)
    }

    /**
     * True if the squared distance is within the "FOUND!" hot
     * radius (1.0.26+). The action bar switches to a "FOUND!"
     * message and a louder "discovery" sound plays once.
     */
    public static boolean isInHotRange(int squaredDistance) {
        return squaredDistance <= HOT_RADIUS_SQUARED;
    }

    /**
     * Sort positions by distance to {@code from} (ascending), then
     * return the first {@code n}.
     */
    public static List<BlockPos> nearestN(BlockPos from, List<BlockPos> positions, int n) {
        if (positions == null || positions.isEmpty() || n <= 0) {
            return new ArrayList<>();
        }
        List<BlockPos> sorted = new ArrayList<>(positions);
        sorted.sort(Comparator.comparingInt(p -> squaredDistance(from, p)));
        return sorted.subList(0, Math.min(n, sorted.size()));
    }
}
