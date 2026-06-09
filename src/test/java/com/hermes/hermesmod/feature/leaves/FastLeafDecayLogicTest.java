package com.hermes.hermesmod.feature.leaves;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the pure-logic BFS used by Fast Leaf Decay.
 *
 * <p>These tests use {@code String} values (no Minecraft API in the
 * test classpath) by going through the generic
 * {@link FastLeafDecayLogic#distanceToNearest(Function, Predicate, BlockPos, int)}
 * method, which is what the production code calls too.
 */
class FastLeafDecayLogicTest {

    /** Convenience: a flat-3D map of positions → values. */
    private static Map<BlockPos, String> flat(String type, BlockPos... positions) {
        Map<BlockPos, String> m = new HashMap<>();
        for (BlockPos p : positions) {
            m.put(p, type);
        }
        return m;
    }

    @Test
    void distanceToNearest_findsAdjacentLog() {
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = new HashMap<>();
        world.put(origin, "leaf");
        world.put(new BlockPos(1, 0, 0), "log");
        Function<BlockPos, String> lookup = world::get;
        Predicate<String> isLog = "log"::equals;
        int distance = FastLeafDecayLogic.distanceToNearest(lookup, isLog, origin, 7);
        assertEquals(1, distance, "log at +x should be at distance 1");
    }

    @Test
    void distanceToNearest_returnsZeroWhenStartIsTarget() {
        BlockPos origin = new BlockPos(5, 5, 5);
        Map<BlockPos, String> world = flat("log", origin);
        int distance = FastLeafDecayLogic.distanceToNearest(
                world::get, "log"::equals, origin, 7);
        assertEquals(0, distance, "the start position itself counts as distance 0");
    }

    @Test
    void distanceToNearest_returnsMinusOneWhenOutOfRange() {
        BlockPos origin = new BlockPos(0, 0, 0);
        // No log anywhere nearby.
        Map<BlockPos, String> world = flat("leaf", origin);
        int distance = FastLeafDecayLogic.distanceToNearest(
                world::get, "log"::equals, origin, 2);
        assertEquals(-1, distance, "no log within radius => -1");
    }

    @Test
    void distanceToNearest_diagonalPath() {
        // Chain of leaves at (0,0,0) → (1,0,0) → (1,1,0) → (1,1,1) → log at (1,1,2)
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = new HashMap<>();
        world.put(origin, "leaf");
        world.put(new BlockPos(1, 0, 0), "leaf");
        world.put(new BlockPos(1, 1, 0), "leaf");
        world.put(new BlockPos(1, 1, 1), "leaf");
        world.put(new BlockPos(1, 1, 2), "log");
        int distance = FastLeafDecayLogic.distanceToNearest(
                world::get, "log"::equals, origin, 7);
        assertEquals(4, distance, "chain of length 4 to log");
    }

    @Test
    void distanceToNearest_choosesNearest() {
        // Two logs: one at +1 (distance 1) and one at +5 (distance 5).
        // BFS should return 1.
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = new HashMap<>();
        world.put(origin, "leaf");
        world.put(new BlockPos(1, 0, 0), "log");
        world.put(new BlockPos(5, 0, 0), "log");
        int distance = FastLeafDecayLogic.distanceToNearest(
                world::get, "log"::equals, origin, 7);
        assertEquals(1, distance);
    }

    @Test
    void neighbors_returnsSix() {
        BlockPos origin = new BlockPos(0, 0, 0);
        BlockPos[] ns = FastLeafDecayLogic.neighbors(origin);
        assertEquals(6, ns.length, "six-way neighborhood expected");
    }

    @Test
    void ticksUntilDecay_supportedLeaf_doesNotDecay() {
        // A leaf that still has a reachable log (any non-negative
        // BFS distance) must NOT decay. This is the 1.0.19 bugfix:
        // earlier versions returned a positive delay for distance
        // > 0, which caused the "cutting one tree decays another
        // tree's leaves" bug — the BFS found the OTHER tree's log
        // (distance 1..N), the buggy function said "decay".
        assertEquals(-1, FastLeafDecayLogic.ticksUntilDecay(0, 20, 0.3),
                "leaf directly on a log (distance 0) must not decay");
        assertEquals(-1, FastLeafDecayLogic.ticksUntilDecay(1, 20, 0.3),
                "1.0.19 bugfix: leaf connected through one other leaf must not decay");
        assertEquals(-1, FastLeafDecayLogic.ticksUntilDecay(5, 20, 0.3),
                "1.0.19 bugfix: leaf connected through 5 other leaves must not decay");
        assertEquals(-1, FastLeafDecayLogic.ticksUntilDecay(7, 20, 0.3),
                "1.0.19 bugfix: leaf at the maximum radius must not decay");
    }

    @Test
    void ticksUntilDecay_orphanedLeaf_decaysAfterBaseDelay() {
        // 1.0.19 bugfix: a leaf with no log within the BFS radius
        // (distance == -1) IS orphaned and SHOULD decay, with a
        // small delay for visual smoothing. Earlier versions
        // returned -1 for this case, which preserved orphaned
        // leaves forever.
        int delay = FastLeafDecayLogic.ticksUntilDecay(-1, 20, 0.3);
        assertEquals(20, delay,
                "1.0.19: orphaned leaf (no log in range) must decay after the base delay");
    }

    @Test
    void ticksUntilDecay_delayRespectsBaseDelay() {
        // The chosen base delay should flow through to the orphan
        // case. Doubling baseDelay should double the orphan delay,
        // so the difference is exactly the difference in baseDelays.
        int d20 = FastLeafDecayLogic.ticksUntilDecay(-1, 20, 0.3);
        int d40 = FastLeafDecayLogic.ticksUntilDecay(-1, 40, 0.3);
        assertEquals(20, d40 - d20,
                "doubling baseDelay from 20 to 40 should add 20 ticks to the orphan delay: "
                        + "d20=" + d20 + " d40=" + d40);
    }

    // ---- 1.0.21 tests for the local-orphan check ----

    @Test
    void isLocalOrphan_allNeighborsAir_returnsTrue() {
        // A leaf in the open air — no neighbors at all (all
        // air). Should be a local orphan and decay.
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = new HashMap<>();
        // No entries — every neighbor defaults to null/empty;
        // treat null as "air" via the isAir predicate.
        boolean orphan = FastLeafDecayLogic.isLocalOrphan(
                world::get,
                v -> v == null || "air".equals(v),
                "leaf"::equals,
                origin);
        assertTrue(orphan, "1.0.21: a leaf with all 6 neighbors = air is a local orphan");
    }

    @Test
    void isLocalOrphan_allNeighborsLeaves_returnsTrue() {
        // A leaf inside a clump of 7 leaves (origin + 6 neighbors
        // all leaves). Per the user spec, every leaf in the clump
        // is a local orphan and should decay.
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = flat("leaf",
                origin, origin.add(1, 0, 0), origin.add(-1, 0, 0),
                origin.add(0, 1, 0), origin.add(0, -1, 0),
                origin.add(0, 0, 1), origin.add(0, 0, -1));
        boolean orphan = FastLeafDecayLogic.isLocalOrphan(
                world::get,
                v -> v == null || "air".equals(v),
                "leaf"::equals,
                origin);
        assertTrue(orphan, "1.0.21: a leaf fully surrounded by other leaves is a local orphan");
    }

    @Test
    void isLocalOrphan_mixedAirAndLeaves_returnsTrue() {
        // A leaf in a 2-leaf clump: origin and +x neighbor are
        // leaves, the other 5 neighbors are air. Still a local
        // orphan.
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = flat("leaf", origin, origin.add(1, 0, 0));
        boolean orphan = FastLeafDecayLogic.isLocalOrphan(
                world::get,
                v -> v == null || "air".equals(v),
                "leaf"::equals,
                origin);
        assertTrue(orphan,
                "1.0.21: a leaf with some-leaf/some-air neighbors is a local orphan");
    }

    @Test
    void isLocalOrphan_oneNeighborIsLog_returnsFalse() {
        // A leaf on the side of a log. The +x neighbor is a log.
        // The leaf is locally supported and must NOT decay — even
        // though the other 5 neighbors are all air/leaves.
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = new HashMap<>();
        world.put(origin, "leaf");
        world.put(origin.add(1, 0, 0), "log");
        boolean orphan = FastLeafDecayLogic.isLocalOrphan(
                world::get,
                v -> v == null || "air".equals(v),
                "leaf"::equals,
                origin);
        assertFalse(orphan,
                "1.0.21: a leaf touching a log is locally supported (not an orphan)");
    }

    @Test
    void isLocalOrphan_oneNeighborIsStone_returnsFalse() {
        // A leaf embedded in a stone wall — the +y neighbor is
        // stone. The leaf is locally supported by the stone and
        // must NOT decay.
        BlockPos origin = new BlockPos(0, 0, 0);
        Map<BlockPos, String> world = new HashMap<>();
        world.put(origin, "leaf");
        world.put(origin.add(0, 1, 0), "stone");
        boolean orphan = FastLeafDecayLogic.isLocalOrphan(
                world::get,
                v -> v == null || "air".equals(v),
                "leaf"::equals,
                origin);
        assertFalse(orphan,
                "1.0.21: a leaf touching stone is locally supported (not an orphan)");
    }

    @Test
    void isLocalOrphan_oneNeighborIsAnySolid_returnsFalse() {
        // A leaf with one of MANY possible solid neighbors
        // (water, glass, fence, redstone wire, etc.). Any
        // non-air, non-leaf block is enough to count as support.
        // We only need to test a few representative cases.
        for (String solid : new String[]{"water", "glass", "fence", "wire", "torch"}) {
            BlockPos origin = new BlockPos(0, 0, 0);
            Map<BlockPos, String> world = new HashMap<>();
            world.put(origin, "leaf");
            world.put(origin.add(1, 0, 0), solid);
            boolean orphan = FastLeafDecayLogic.isLocalOrphan(
                    world::get,
                    v -> v == null || "air".equals(v),
                    "leaf"::equals,
                    origin);
            assertFalse(orphan,
                    "1.0.21: a leaf touching '" + solid + "' is locally supported");
        }
    }
}
