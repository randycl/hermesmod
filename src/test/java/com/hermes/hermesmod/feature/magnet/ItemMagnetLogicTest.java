package com.hermes.hermesmod.feature.magnet;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemMagnetLogicTest {

    @BeforeEach
    void resetCooldowns() {
        ItemMagnetLogic.clearCooldowns();
    }

    @Test
    void pullVelocity_zeroDistance_returnsZero() {
        double[] v = ItemMagnetLogic.pullVelocity(new double[]{0, 0, 0},
                new double[]{0, 0, 0}, 1.0);
        assertArrayEquals(new double[]{0, 0, 0}, v);
    }

    @Test
    void pullVelocity_pullsTowardTarget() {
        // Item at origin, player 5 blocks east. Velocity should be
        // a positive x value.
        double[] v = ItemMagnetLogic.pullVelocity(new double[]{0, 64, 0},
                new double[]{5, 64, 0}, 4.0);
        assertTrue(v[0] > 0, "x should pull east: " + v[0]);
        assertEquals(0, v[2], 1e-9, "z should be 0 (no north/south pull)");
    }

    @Test
    void pullVelocity_closerItemsGetBiggerPull() {
        // Same target, two items at different distances.
        // Closer item should get a larger velocity magnitude.
        double[] farV  = ItemMagnetLogic.pullVelocity(new double[]{0, 64, 0},
                new double[]{8, 64, 0}, 4.0);
        double[] nearV = ItemMagnetLogic.pullVelocity(new double[]{0, 64, 0},
                new double[]{2, 64, 0}, 4.0);
        double farMag  = Math.hypot(farV[0],  farV[2]);
        double nearMag = Math.hypot(nearV[0], nearV[2]);
        assertTrue(nearMag > farMag,
                "closer item should be pulled harder; near=" + nearMag + " far=" + farMag);
    }

    @Test
    void pullVelocity_verticalIsDampened() {
        // Player is 5 blocks above. Vertical component should be
        // dampened (0.3× the horizontal magnitude scaling).
        double[] v = ItemMagnetLogic.pullVelocity(new double[]{0, 0, 0},
                new double[]{0, 5, 0}, 4.0);
        // Raw y pull = 5/(5+1) * 4.0 = 3.33; dampened 0.3× = 1.0.
        // We don't assert exact value, just that |v_y| < |v_x| in
        // equivalent-distance cases.
        double[] v2 = ItemMagnetLogic.pullVelocity(new double[]{0, 0, 0},
                new double[]{5, 0, 0}, 4.0);
        assertTrue(Math.abs(v[1]) < Math.abs(v2[0]) * 0.5,
                "vertical pull should be dampened: |v_y|=" + Math.abs(v[1])
                + " |v_x|=" + Math.abs(v2[0]));
    }

    @Test
    void capHorizontal_noChangeWhenUnderMax() {
        double[] v = {1.0, 0.5, 1.0};
        double[] capped = ItemMagnetLogic.capHorizontal(v, 2.0);
        // |v_h| = sqrt(2) ≈ 1.41 < 2, so unchanged.
        assertArrayEquals(v, capped);
    }

    @Test
    void capHorizontal_scalesWhenOverMax() {
        double[] v = {3.0, 5.0, 4.0};   // horiz speed 5
        double[] capped = ItemMagnetLogic.capHorizontal(v, 2.0);
        // horiz speed should be exactly 2
        double h = Math.hypot(capped[0], capped[2]);
        assertEquals(2.0, h, 1e-9);
        // vertical unchanged
        assertEquals(5.0, capped[1], 1e-9);
    }

    @Test
    void capHorizontal_zeroVector_returnsZero() {
        double[] v = {0, 0, 0};
        double[] capped = ItemMagnetLogic.capHorizontal(v, 1.0);
        assertArrayEquals(v, capped);
    }

    @Test
    void pullVelocity_matchesPrecomputedValue() {
        // Item at (0, 0, 0), player at (3, 0, 4), strength = 5.0.
        // dist = 5. s = 5 * (1 - 5/8) = 5 * 3/8 = 1.875.
        // v_x = 3 * 1.875 = 5.625; v_z = 4 * 1.875 = 7.5; v_y = 0.
        double[] v = ItemMagnetLogic.pullVelocity(new double[]{0, 0, 0},
                new double[]{3, 0, 4}, 5.0);
        assertEquals(5.625, v[0], 1e-9);
        assertEquals(0.0, v[1], 1e-9);
        assertEquals(7.5, v[2], 1e-9);
    }

    @Test
    void pullVelocity_atRadius_givesZero() {
        // Item at distance == RADIUS. Should pull strength = 0.
        double[] v = ItemMagnetLogic.pullVelocity(new double[]{0, 0, 0},
                new double[]{ItemMagnetLogic.RADIUS, 0, 0}, 4.0);
        assertArrayEquals(new double[]{0, 0, 0}, v);
    }

    @Test
    void pullVelocity_beyondRadius_givesZero() {
        // Item farther than RADIUS. Linear falloff clamps to 0.
        double[] v = ItemMagnetLogic.pullVelocity(new double[]{0, 0, 0},
                new double[]{20, 0, 0}, 4.0);
        assertArrayEquals(new double[]{0, 0, 0}, v);
    }

    @Test
    void radiusIsEightBlocks() {
        // Document the design choice: 8 block pull radius.
        assertEquals(8.0, ItemMagnetLogic.RADIUS, 1e-9);
    }
}
