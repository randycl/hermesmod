package com.hermes.hermesmod.feature.treechopper;

import com.hermes.hermesmod.feature.veinminer.VeinMinerLogic;
import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the pure-logic BFS used by Tree Chopper.
 *
 * <p>These tests use {@code String} values (no Minecraft API in the
 * test classpath) by going through the generic
 * {@code VeinMinerLogic.findConnected} method, which is what
 * {@code TreeChopperBootstrap} calls in production. The Logic class
 * itself only contributes the {@link TreeChopperLogic#MAX_TREE_SIZE}
 * constant and the {@code isLog} predicate — we test the constant
 * here and verify that the bootstrap's "same-wood-type" predicate
 * behaves correctly when fed through the BFS.
 */
class TreeChopperLogicTest {

    @Test
    void maxTreeSize_isLargeEnoughForLargestVanillaTree() {
        // Dark oak trees can be ~80 log blocks; the largest modded
        // trees (Twilight Forest, etc.) push past 200. A cap of
        // 256 leaves a 3x safety margin for vanilla and headroom
        // for most modded trees.
        assertTrue(TreeChopperLogic.MAX_TREE_SIZE >= 200,
                "MAX_TREE_SIZE must accommodate large modded trees");
    }

    @Test
    void findTree_singleTrunk_allIncluded() {
        // A 1x10 vertical oak trunk: every log should be in the BFS
        // result. This is the "happy path" — a vanilla-style tree
        // with a straight trunk and no branches.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "oak_log");
        for (int y = 1; y < 10; y++) {
            world.put(new BlockPos(0, y, 0), "oak_log");
        }
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(10, tree.size(), "all 10 log blocks should be in the tree");
    }

    @Test
    void findTree_doesNotCrossWoodType() {
        // An oak log at y=0 and a spruce log at y=1 (touching
        // vertically). The BFS predicate is "same block type", so
        // the spruce should NOT be included.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "oak_log");
        world.put(new BlockPos(0, 1, 0), "spruce_log");
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(1, tree.size(),
                "tree should NOT cross wood-type boundaries");
        assertTrue(tree.contains(origin));
        assertFalse(tree.contains(new BlockPos(0, 1, 0)));
    }

    @Test
    void findTree_bifurcatedBranches_allIncluded() {
        // A T-shaped oak tree: trunk at (0,0,0)-(0,1,0) and two
        // branches at (0,2,0)→(1,2,0) and (0,2,0)→(-1,2,0).
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "oak_log");
        world.put(new BlockPos(0, 1, 0), "oak_log");
        world.put(new BlockPos(0, 2, 0), "oak_log");
        world.put(new BlockPos(1, 2, 0), "oak_log");
        world.put(new BlockPos(-1, 2, 0), "oak_log");
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(5, tree.size(), "all 5 branches should be in the tree");
    }

    @Test
    void findTree_isolatedLog_singleBlockTree() {
        // A single log floating in the air — no neighbors. Result
        // should be a tree of size 1. (This is the same
        // "no-tree-to-chop" case the vein miner has to handle.)
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(5, 64, -3);
        world.put(origin, "oak_log");
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(1, tree.size());
    }

    @Test
    void findTree_respectsMaxSize() {
        // A 5x5x5 cube of oak = 125 logs, capped at 4.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 5; z++) {
                    world.put(new BlockPos(x, y, z), "oak_log");
                }
            }
        }
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                4);
        assertEquals(4, tree.size(),
                "BFS must stop at the cap to protect the server");
    }

    @Test
    void findTree_diagonalNeighborExcluded() {
        // A diagonal log at (1,1,0) is NOT a six-way neighbor of
        // (0,0,0). Vanilla trees never produce diagonal trunks,
        // but a hacked world might. The BFS must not follow
        // diagonals.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "oak_log");
        world.put(new BlockPos(1, 1, 0), "oak_log");   // diagonal
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(1, tree.size(),
                "diagonal log should not be part of the same tree");
    }

    @Test
    void findTree_startValueIsAir_originStillIncluded() {
        // The CRITICAL case for PlayerBlockBreakEvents.AFTER: the
        // world at the origin is now air (the block was already
        // broken), but the BFS still needs to treat the origin
        // as a log so the rest of the tree is reachable. The
        // bootstrap passes the pre-break state as the start value.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "air");   // already broken by vanilla
        world.put(new BlockPos(0, 1, 0), "oak_log");
        world.put(new BlockPos(0, 2, 0), "oak_log");
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(3, tree.size(),
                "BFS must use startValue, not the (now-air) world, "
                        + "to seed the trunk walk");
        assertTrue(tree.contains(origin));
        assertTrue(tree.contains(new BlockPos(0, 1, 0)));
        assertTrue(tree.contains(new BlockPos(0, 2, 0)));
    }

    @Test
    void findTree_stopsAtNonLogMaterial() {
        // A common real-world case: a tree's lowest log is dirt
        // (a player placed the sapling on dirt and the trunk
        // didn't form), or a player built a floor under the
        // tree. The BFS must not extend into non-log blocks.
        // (In production we use BlockTags.LOGS as the gate; here
        // we use the same-type predicate as a proxy: stone is
        // not the same type as oak_log, so it stops the BFS.)
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 1, 0);
        world.put(origin, "oak_log");
        world.put(new BlockPos(0, 0, 0), "stone");  // floor under tree
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::get, origin, "oak_log", "oak_log"::equals,
                TreeChopperLogic.MAX_TREE_SIZE);
        assertEquals(1, tree.size(),
                "BFS should not include non-log blocks below the trunk");
    }
}
