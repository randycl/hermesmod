package com.hermes.hermesmod.feature.daylight;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DaylightDetectorLogicTest {

    @Test
    void maxThresholdIs15() {
        assertEquals(15, DaylightDetectorLogic.MAX_THRESHOLD);
    }

    @Test
    void minThresholdIs0() {
        assertEquals(0, DaylightDetectorLogic.MIN_THRESHOLD);
    }

    @Test
    void cyclesThresholdAtMax_wrapsToMin() {
        // At max, cycling should wrap to 0.
        int next = DaylightDetectorLogic.cycleThreshold(15);
        assertEquals(0, next);
    }

    @Test
    void cyclesThresholdAtMin_advancesByOne() {
        int next = DaylightDetectorLogic.cycleThreshold(0);
        assertEquals(1, next);
    }

    @Test
    void cyclesThresholdMiddleAdvancesByOne() {
        int next = DaylightDetectorLogic.cycleThreshold(7);
        assertEquals(8, next);
    }

    @Test
    void isLit_brightSkyHighThreshold() {
        // 1.0.20: INVERTED. The block is a night light. At
        // sky=12 (still bright) with threshold=10, the sky is
        // NOT below the threshold (12 is not < 10), so the block
        // is NOT lit. A bright sky keeps the block dark.
        assertFalse(DaylightDetectorLogic.isLit(12, 10));
    }

    @Test
    void isLit_darkSkyLowThreshold() {
        // 1.0.20: INVERTED. At sky=0 (full dark) with threshold=0,
        // is 0 < 0? No — strict inequality. The block is NOT lit
        // at threshold 0 (the "disabled" floor). Useful as a
        // way to fully turn off the night light.
        assertFalse(DaylightDetectorLogic.isLit(0, 0));
    }

    @Test
    void isLit_brightnessEqualToThreshold_notLit() {
        // 1.0.20: INVERTED, strict. sky == threshold is the
        // "exactly at the floor" case. The block is NOT lit
        // (sky is not strictly below the threshold).
        assertFalse(DaylightDetectorLogic.isLit(7, 7));
    }

    @Test
    void isLit_brightnessOneUnderThreshold_isLit() {
        // 1.0.20: INVERTED. At sky=7 with threshold=8, the sky
        // is strictly below the threshold (7 < 8), so the block
        // IS lit. This is the standard night-light trigger.
        assertTrue(DaylightDetectorLogic.isLit(7, 8));
    }

    @Test
    void redstonePower_whenLit_is15() {
        // When lit, emits max redstone (15).
        assertEquals(15, DaylightDetectorLogic.redstonePower(true));
    }

    @Test
    void redstonePower_whenOff_is0() {
        assertEquals(0, DaylightDetectorLogic.redstonePower(false));
    }

    @Test
    void clampThreshold_clampsHigh() {
        assertEquals(15, DaylightDetectorLogic.clampThreshold(99));
    }

    @Test
    void clampThreshold_clampsLow() {
        assertEquals(0, DaylightDetectorLogic.clampThreshold(-5));
    }

    @Test
    void clampThreshold_inRangeUnchanged() {
        assertEquals(7, DaylightDetectorLogic.clampThreshold(7));
    }

    @Test
    void litComesFromSkyAndThreshold_invertedDirection() {
        // 1.0.20: pin the INVERTED semantics. The block is lit
        // when sky is strictly BELOW the threshold (night-light
        // direction). A refactor that flips back to `sky >
        // threshold` (the vanilla daylight-detector direction)
        // is caught by these assertions.
        // Threshold 7, sky 7: sky not below threshold → NOT lit.
        assertFalse(DaylightDetectorLogic.isLit(7, 7));
        // Threshold 7, sky 6: sky below threshold → lit.
        assertTrue(DaylightDetectorLogic.isLit(6, 7));
        // Threshold 0, sky 0: 0 is not < 0 → NOT lit.
        assertFalse(DaylightDetectorLogic.isLit(0, 0));
        // Threshold 1, sky 0: 0 < 1 → lit.
        assertTrue(DaylightDetectorLogic.isLit(0, 1));
        // Threshold 15, sky 15: 15 is not < 15 → NOT lit.
        assertFalse(DaylightDetectorLogic.isLit(15, 15));
        // Threshold 15, sky 0: full dark, well below → lit.
        assertTrue(DaylightDetectorLogic.isLit(0, 15));
    }

    // ---- 1.0.14 tests for the sky-darkening fix ----

    @Test
    void clampSky_negativeClampedToZero() {
        // 1.0.14+: when getAmbientDarkness > rawSky (block has
        // no sky access, or night + thunder), the subtraction
        // goes negative. Clamp to 0 so the threshold comparison
        // doesn't go haywire.
        assertEquals(0, DaylightDetectorLogic.clampSky(-5));
    }

    @Test
    void clampSky_over15ClampedTo15() {
        // Defensive: if anything ever feeds a value > 15 into the
        // sky check, clamp to 15 (max redstone strength).
        assertEquals(15, DaylightDetectorLogic.clampSky(20));
    }

    @Test
    void clampSky_inRangeUnchanged() {
        // 0-15 are valid sky brightness values, pass through.
        assertEquals(0, DaylightDetectorLogic.clampSky(0));
        assertEquals(7, DaylightDetectorLogic.clampSky(7));
        assertEquals(15, DaylightDetectorLogic.clampSky(15));
    }

    @Test
    void visibleSkyDaytime_blockIsUnlit() {
        // 1.0.20: INVERTED direction. Daytime visible sky = 15.
        // The block is a night light: it is NOT lit at full day
        // (15 is not below any reachable threshold). Only at
        // threshold > 15 would it be lit, but thresholds cap at
        // 15, so the block is always dark during clear midday.
        int rawSky = 15;
        int ambient = 0;       // clear day
        int visibleSky = DaylightDetectorLogic.clampSky(rawSky - ambient);
        assertEquals(15, visibleSky);
        for (int t = 0; t <= 15; t++) {
            assertFalse(DaylightDetectorLogic.isLit(visibleSky, t),
                    "1.0.20: clear-day sky=15 should never light the night light at any threshold");
        }
    }

    @Test
    void visibleSkyThunderNight_blockIsLit() {
        // 1.0.20: INVERTED direction. Thunder-night: rawSky=15
        // but ambient=11, so visibleSky = 4. A night light with
        // threshold > 4 is lit (the sky has dropped below it).
        int rawSky = 15;
        int ambient = 11;      // night + thunder
        int visibleSky = DaylightDetectorLogic.clampSky(rawSky - ambient);
        assertEquals(4, visibleSky);
        // Threshold 0: 4 not < 0 → not lit.
        assertFalse(DaylightDetectorLogic.isLit(visibleSky, 0));
        // Threshold 5: 4 < 5 → lit (sky has dropped below).
        assertTrue(DaylightDetectorLogic.isLit(visibleSky, 5));
        // Threshold 4: 4 not < 4 → not lit.
        assertFalse(DaylightDetectorLogic.isLit(visibleSky, 4));
    }

    @Test
    void visibleSkyNoSkyAccess_blockIsLit() {
        // 1.0.20: INVERTED direction. A block in a fully
        // enclosed space has rawSky = 0. From the block's
        // perspective it looks "dark" (sky=0). A night light
        // with threshold > 0 should light up. This is the
        // "interior night light" case — useful for a lamp that
        // turns on in a basement or indoors once it gets dark
        // outside, even if the block itself never sees the sky.
        int rawSky = 0;
        int ambient = 0;
        int visibleSky = DaylightDetectorLogic.clampSky(rawSky - ambient);
        assertEquals(0, visibleSky);
        // Threshold 0: 0 not < 0 → not lit (disabled state).
        assertFalse(DaylightDetectorLogic.isLit(visibleSky, 0));
        // Threshold 1..15: 0 < t → lit.
        for (int t = 1; t <= 15; t++) {
            assertTrue(DaylightDetectorLogic.isLit(visibleSky, t),
                    "1.0.20: interior block (sky=0) should be lit at threshold " + t);
        }
    }
}
