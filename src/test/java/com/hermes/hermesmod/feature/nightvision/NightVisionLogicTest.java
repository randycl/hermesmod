package com.hermes.hermesmod.feature.nightvision;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NightVisionLogicTest {

    @Test
    void shouldRefresh_empty() {
        // No effect at all => refresh.
        assertTrue(NightVisionLogic.shouldRefresh(0, 0L));
    }

    @Test
    void shouldRefresh_lowDuration() {
        // 10s left (200 ticks) — well below the 30s threshold.
        assertTrue(NightVisionLogic.shouldRefresh(200, 0L));
    }

    @Test
    void shouldRefresh_highDuration() {
        // 9 minutes left (10800 ticks) — well above the 30s threshold.
        assertFalse(NightVisionLogic.shouldRefresh(10800, 0L));
    }

    @Test
    void shouldRefresh_atThreshold() {
        // Just below the threshold
        assertTrue(NightVisionLogic.shouldRefresh(20 * 30 - 1, 0L));
        // Just above the threshold
        assertFalse(NightVisionLogic.shouldRefresh(20 * 30 + 1, 0L));
    }

    @Test
    void recordRefresh_tracksPerPlayer() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        NightVisionLogic.recordRefresh(p1, 100L);
        assertTrue(NightVisionLogic.lastRefreshFor(p1) == 100L);
        assertTrue(NightVisionLogic.lastRefreshFor(p2) == null);
    }

    @Test
    void newEffectSpec_hasTenMinutes() {
        int[] spec = NightVisionLogic.newEffectSpec();
        org.junit.jupiter.api.Assertions.assertEquals(20 * 60 * 10, spec[1]);
    }
}
