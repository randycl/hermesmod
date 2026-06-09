package com.hermes.hermesmod.feature.veinminer;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VeinMinerLogicTest {

    @Test
    void isOreBlock_oreTag() {
        // We can't easily test against a real BlockState in JUnit, but
        // we test the predicate against stubs.
        Predicate<String> isOre = "ore"::equals;
        assertTrue(isOre.test("ore"));
        assertFalse(isOre.test("stone"));
    }

    @Test
    void findConnected_sameType() {
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "ore");
        world.put(new BlockPos(1, 0, 0), "ore");
        world.put(new BlockPos(0, 1, 0), "ore");
        world.put(new BlockPos(5, 0, 0), "stone");   // gap
        Predicate<String> isOre = "ore"::equals;
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, isOre, 16);
        assertEquals(3, vein.size());
        assertTrue(vein.contains(origin));
        assertTrue(vein.contains(new BlockPos(1, 0, 0)));
        assertTrue(vein.contains(new BlockPos(0, 1, 0)));
        assertFalse(vein.contains(new BlockPos(5, 0, 0)));
    }

    @Test
    void findConnected_respectsMaxSize() {
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        // A 5x5 grid of ore = 25 cells, capped at 4.
        for (int x = 0; x < 5; x++) {
            for (int y = 0; y < 5; y++) {
                world.put(new BlockPos(x, y, 0), "ore");
            }
        }
        Predicate<String> isOre = "ore"::equals;
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, isOre, 4);
        assertEquals(4, vein.size(), "should cap at max");
    }

    @Test
    void findConnected_isolatedBlock() {
        // A single ore with no neighbors should still be a vein of size 1.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 64, 0);
        world.put(origin, "ore");
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, "ore"::equals, 16);
        assertEquals(1, vein.size());
    }

    @Test
    void findConnected_noMatchingBlock() {
        // Origin is "stone" — not an ore. Result should be empty.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "stone");
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, "ore"::equals, 16);
        assertTrue(vein.isEmpty());
    }

    @Test
    void findConnected_diagonalExcluded() {
        // Six-way neighbors only: a diagonal block is NOT included.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "ore");
        world.put(new BlockPos(1, 1, 0), "ore");  // diagonal
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, "ore"::equals, 16);
        assertEquals(1, vein.size(), "diagonal should not connect");
    }

    @Test
    void findConnected_startValueIsAir_originStillIncluded() {
        // This is the "after-block-break" scenario: the world at the
        // start position is now air (because the block was already
        // broken), but we know the original block was an ore, so
        // the BFS should still treat the origin as a match.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "air");   // already broken
        world.put(new BlockPos(1, 0, 0), "ore");
        world.put(new BlockPos(0, 1, 0), "ore");
        // Caller knows the origin was "ore" pre-break.
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, "ore", "ore"::equals, 16);
        assertEquals(3, vein.size(),
                "origin should count even though world says air");
        assertTrue(vein.contains(origin));
    }

    @Test
    void findConnected_startValueIsAir_overloadFails() {
        // The old overload (which queries the world for the start)
        // does the wrong thing in the after-block-break scenario.
        // We document that as a known limitation.
        Map<BlockPos, String> world = new HashMap<>();
        BlockPos origin = new BlockPos(0, 0, 0);
        world.put(origin, "air");
        world.put(new BlockPos(1, 0, 0), "ore");
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::get, origin, "ore"::equals, 16);
        assertEquals(0, vein.size(),
                "old overload skips origin (sees air); new overload uses startValue");
    }
}
