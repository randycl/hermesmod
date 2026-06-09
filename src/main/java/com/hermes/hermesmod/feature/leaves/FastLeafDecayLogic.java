package com.hermes.hermesmod.feature.leaves;

import net.minecraft.block.BlockState;
import net.minecraft.block.LeavesBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Pure-logic helpers for the <b>Fast Leaf Decay</b> feature.
 *
 * <p>When a player breaks a log block, the vanilla game keeps nearby
 * leaves alive for ~30 seconds (random-tick decay, plus the {@code
 * persistent} bit on leaf blocks). For trees, that means leaves hang
 * in the air long after the trunk is gone, producing ugly "ghost
 * trees" and forcing the player to clean up manually.
 *
 * <p>Fast Leaf Decay re-runs the same persistent-bit check that vanilla
 * does, but performs an explicit BFS spread of "should decay" to every
 * connected leaf and decays them on a short schedule.
 *
 * <h2>Pure functions exposed for testing</h2>
 * <ul>
 *   <li>{@link #isLog(BlockState)} — does this state count as a log?</li>
 *   <li>{@link #isDecayingLeaf(BlockState)} — is this a leaf that should
 *       be considered for fast-decay propagation?</li>
 *   <li>{@link #distanceToNearestLog(World, BlockPos, int)} — graph
 *       distance from a leaf to its nearest log within {@code maxRadius}.</li>
 *   <li>{@link #ticksUntilDecay(int, int, double)} — given a distance
 *       and a per-tick chance, how many ticks until this leaf should be
 *       removed?</li>
 *   <li>{@link #neighbors(BlockPos)} — six-way neighbors (used in tests).</li>
 * </ul>
 *
 * <p>All methods are pure: same inputs → same outputs, no Fabric API
 * mutation. The {@link FastLeafDecay} bootstrap class is the only place
 * that registers event handlers.
 */
public final class FastLeafDecayLogic {
    /** Per-leaf chance to actually decay on a given eligible tick. */
    public static final double DEFAULT_DECAY_CHANCE = 0.30;

    /** Vanilla-style decay radius (7 = matches {@code BlockUpdateType#1}). */
    public static final int DEFAULT_RADIUS = 7;

    private FastLeafDecayLogic() {}

    /** Six-way neighbors of a block position. */
    public static BlockPos[] neighbors(BlockPos pos) {
        return new BlockPos[]{
                pos.add(1, 0, 0),
                pos.add(-1, 0, 0),
                pos.add(0, 1, 0),
                pos.add(0, -1, 0),
                pos.add(0, 0, 1),
                pos.add(0, 0, -1),
        };
    }

    /** Does this block state count as a "log" for leaf-decay purposes? */
    public static boolean isLog(BlockState state) {
        return state.isIn(BlockTags.LOGS);
    }

    /**
     * Does this state represent a leaf that should participate in the
     * fast-decay propagation? Vanilla leaves tagged with
     * {@link BlockTags#LEAVES} qualify, plus a few
     * modded leaves. The {@code persistent} bit is respected: a leaf
     * placed by a player (or via shears) keeps {@code persistent=true}
     * and is <b>not</b> picked up.
     */
    public static boolean isDecayingLeaf(BlockState state) {
        if (!state.isIn(BlockTags.LEAVES)) {
            return false;
        }
        if (state.getBlock() instanceof LeavesBlock leaves) {
            return !state.get(LeavesBlock.PERSISTENT);
        }
        return true;
    }

    /**
     * BFS distance from {@code start} to the nearest value matching
     * {@code target}, using a caller-supplied lookup. Generic so the
     * algorithm is fully testable without a live {@link World} (tests
     * can use {@code String} or any other plain type).
     *
     * @param lookup   maps positions to values (e.g. {@code world::getBlockState})
     * @param target   predicate that decides when the BFS has found what it wants
     * @param start    the position to start from
     * @param maxRadius maximum BFS depth before giving up
     * @param <T>      type of values produced by {@code lookup}
     * @return graph distance to the nearest match, or {@code -1} if
     *         none is found within {@code maxRadius} blocks.
     */
    public static <T> int distanceToNearest(Function<BlockPos, T> lookup,
                                            Predicate<T> target,
                                            BlockPos start, int maxRadius) {
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        int depth = 0;
        while (!queue.isEmpty()) {
            int layerSize = queue.size();
            for (int i = 0; i < layerSize; i++) {
                BlockPos p = queue.poll();
                T s = lookup.apply(p);
                if (target.test(s)) {
                    return depth;
                }
                if (depth < maxRadius) {
                    for (BlockPos n : neighbors(p)) {
                        if (visited.add(n)) {
                            queue.add(n);
                        }
                    }
                }
            }
            depth++;
        }
        return -1;
    }

    /**
     * Local-orphan check (1.0.21): is the leaf at {@code pos}
     * a candidate for fast decay based on its IMMEDIATE
     * neighborhood?
     *
     * <p>A leaf is a "local orphan" — and therefore a candidate
     * for fast decay — if and only if <b>all six of its direct
     * neighbors are either air or other leaves</b>. If even one
     * neighbor is a non-air, non-leaf block (wood, solid,
     * anything), the leaf is locally supported and stays put.
     *
     * <p>This is the user's spec: <em>"the leaf should not
     * decay if touching anything but air; the leaf should
     * decay if touching only air or other leaves and no
     * nearby log."</em> The check is local (no BFS), runs in
     * 6 world reads, and is independent of any radius — it's
     * purely about the leaf's immediate support.
     *
     * <p>The persistent bit is still respected: a leaf that
     * has been placed by a player (or sheared) keeps
     * {@code PERSISTENT=true} and is filtered out by
     * {@link #isDecayingLeaf} before this check is called, so
     * player-placed leaves never enter the schedule regardless
     * of their neighbors.
     *
     * <p>Generic over the value type so unit tests can use
     * {@code String} placeholders for "air" and "leaf" and
     * "log"/"solid" without instantiating a Minecraft
     * {@link World}.
     *
     * @param lookup      maps positions to values
     * @param isAir       predicate for "this value is air"
     * @param isLeaf      predicate for "this value is a leaf"
     * @param pos         the leaf's position
     * @param <T>         type of values produced by {@code lookup}
     * @return {@code true} if the leaf has no non-air, non-leaf
     *         neighbor (a "local orphan"); {@code false} if the
     *         leaf is touching at least one non-air, non-leaf
     *         block.
     */
    public static <T> boolean isLocalOrphan(Function<BlockPos, T> lookup,
                                            Predicate<T> isAir,
                                            Predicate<T> isLeaf,
                                            BlockPos pos) {
        for (BlockPos n : neighbors(pos)) {
            T s = lookup.apply(n);
            if (isAir.test(s)) {
                continue;
            }
            if (isLeaf.test(s)) {
                continue;
            }
            // Non-air, non-leaf neighbor — the leaf is locally
            // supported by something solid.
            return false;
        }
        return true;
    }

    /**
     * Convenience overload that uses a live {@link World}: a
     * neighbor is "air" if its block state is air, "leaf" if
     * it's tagged with {@link BlockTags#LEAVES}, and anything
     * else is "solid" (a support).
     */
    public static boolean isLocalOrphan(World world, BlockPos pos) {
        return isLocalOrphan(
                world::getBlockState,
                s -> s.isAir(),
                s -> s.isIn(BlockTags.LEAVES),
                pos);
    }

    /** Convenience: BFS for the nearest log using a live {@link World}. */
    public static int distanceToNearestLog(World world, BlockPos start, int maxRadius) {
        return distanceToNearest(world::getBlockState, FastLeafDecayLogic::isLog, start, maxRadius);
    }

    /**
     * Returns the number of ticks a leaf should wait before its
     * scheduled removal, or {@code -1} if the leaf should <b>not</b>
     * decay.
     *
     * <p>The decision rule is: a leaf decays if it has NO remaining
     * log/wood block within {@code distance} BFS steps. A leaf that
     * is still connected to a log (directly adjacent, distance 0,
     * or through a chain of leaves, distance 1..N) is "supported"
     * and stays put. Only truly freestanding leaves — those with
     * no log within reach — decay.
     *
     * <p>This matches the vanilla leaf-decay rule (a leaf with a
     * non-zero distance to the nearest log keeps its place; the
     * log-removal update only marks truly orphaned leaves for
     * decay). It also matches the user's reported expectation:
     * <em>"the leaf should not decay if touching anything but air;
     * the leaf should decay if touching only air or other
     * leaves and no nearby log."</em>
     *
     * <h2>1.0.19 bugfix</h2>
     *
     * <p>Earlier versions of this function (1.0.18 and below) had
     * the polarity backwards: they returned {@code -1} for
     * {@code distance == -1} (no log in range) and a positive
     * delay for {@code distance > 0} (log still in range). That
     * meant leaves that were still connected to a log were the
     * ones being broken, and orphaned leaves were preserved. The
     * in-game symptom was "I cut down one tree and leaves from a
     * different tree decay too" — the BFS found the OTHER tree's
     * log (distance 1..N), the buggy function returned "decay",
     * and the leaf was destroyed. The fix inverts the condition:
     * a positive {@code distance} (log reachable) means supported;
     * a {@code distance} of {@code -1} (no log reachable) means
     * orphaned and should decay.
     *
     * @param distance  BFS distance to the nearest log, where
     *                  {@code -1} means "no log within range" and
     *                  any non-negative value means "a log is
     *                  reachable in N steps".
     * @param baseDelay ticks to wait before a decayed leaf is
     *                  removed; gives a small visual smoothing so
     *                  the whole tree doesn't vanish in one frame.
     * @param chance    reserved for future per-tick jitter; not
     *                  used in the current implementation.
     * @return a positive tick count if the leaf should be removed,
     *         or {@code -1} if the leaf should be preserved.
     */
    public static int ticksUntilDecay(int distance, int baseDelay, double chance) {
        if (distance >= 0) {
            // Log is reachable in N steps (0 = leaf itself is a
            // log, rare; 1+ = connected through other leaves).
            // The leaf is supported and must NOT decay.
            return -1;
        }
        // distance == -1: no log within the BFS radius. The leaf
        // is truly orphaned and should decay. The base delay is
        // a small smoothing window so a freshly-felled tree's
        // leaves pop in a wave rather than a single frame.
        return baseDelay;
    }
}
