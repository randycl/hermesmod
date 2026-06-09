package com.hermes.hermesmod.feature.lavasponge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LavaSpongeLogicTest {

    @Test
    void radiusIs1() {
        // ABSORB_RADIUS=1 means a 3×3×3 cube = 27 block positions.
        assertEquals(1, LavaSpongeLogic.ABSORB_RADIUS);
    }

    @Test
    void maxCapacityIs27() {
        assertEquals(27, LavaSpongeLogic.MAX_CAPACITY);
    }

    @Test
    void canAbsorb_lavaSource_true() {
        assertTrue(LavaSpongeLogic.isAbsorbable("lava", true));
    }

    @Test
    void canAbsorb_lavaFlowing_true() {
        // Both source and flowing lava are absorbed.
        assertTrue(LavaSpongeLogic.isAbsorbable("lava", false));
    }

    @Test
    void canAbsorb_water_false() {
        // Water is not lava — should not be absorbed.
        assertFalse(LavaSpongeLogic.isAbsorbable("water", true));
    }

    @Test
    void canAbsorb_air_false() {
        assertFalse(LavaSpongeLogic.isAbsorbable("air", false));
    }

    @Test
    void canAbsorb_stone_false() {
        assertFalse(LavaSpongeLogic.isAbsorbable("stone", true));
    }

    @Test
    void absorbCount_withinCapacity() {
        // 10 blocks of lava to absorb, capacity 27. Should return 10
        // (no overflow handling).
        int absorbed = LavaSpongeLogic.clampedAdd(0, 10, LavaSpongeLogic.MAX_CAPACITY);
        assertEquals(10, absorbed);
    }

    @Test
    void absorbCount_capsAtMax() {
        // 100 blocks requested, capacity 27. Should cap to 27.
        int absorbed = LavaSpongeLogic.clampedAdd(0, 100, LavaSpongeLogic.MAX_CAPACITY);
        assertEquals(27, absorbed);
    }

    @Test
    void absorbCount_accumulates() {
        // Absorb 5, then 5 more. Should accumulate to 10.
        int a = LavaSpongeLogic.clampedAdd(0, 5, LavaSpongeLogic.MAX_CAPACITY);
        int b = LavaSpongeLogic.clampedAdd(a, 5, LavaSpongeLogic.MAX_CAPACITY);
        assertEquals(10, b);
    }

    @Test
    void absorbCount_overflowAfterMultiple() {
        // Already at 25, try to add 10. Should cap to 27.
        int a = LavaSpongeLogic.clampedAdd(0, 25, LavaSpongeLogic.MAX_CAPACITY);
        int b = LavaSpongeLogic.clampedAdd(a, 10, LavaSpongeLogic.MAX_CAPACITY);
        assertEquals(27, b);
    }

    @Test
    void canRelease_withLava() {
        assertTrue(LavaSpongeLogic.canRelease(5));
    }

    @Test
    void canRelease_empty() {
        assertFalse(LavaSpongeLogic.canRelease(0));
    }

    @Test
    void releaseCount_decrements() {
        int after = LavaSpongeLogic.releaseOne(5);
        assertEquals(4, after);
    }

    @Test
    void releaseCount_atZero_clamps() {
        // Trying to release from 0 stays at 0 (no negative).
        int after = LavaSpongeLogic.releaseOne(0);
        assertEquals(0, after);
    }

    @Test
    void totalCubesIn3x3x3() {
        // Sanity: ensure the constants are consistent.
        int side = LavaSpongeLogic.ABSORB_RADIUS * 2 + 1;  // 3
        assertEquals(3, side);
        assertEquals(side * side * side, LavaSpongeLogic.MAX_CAPACITY);
    }
}
