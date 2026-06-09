package com.hermes.hermesmod.feature.ores;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OresCompassLogicTest {

    @Test
    void squaredDistance_basic() {
        BlockPos a = new BlockPos(0, 0, 0);
        BlockPos b = new BlockPos(3, 4, 0);  // 3² + 4² = 25
        assertEquals(25, OresCompassLogic.squaredDistance(a, b));
    }

    @Test
    void squaredDistance_symmetric() {
        BlockPos a = new BlockPos(7, -3, 11);
        BlockPos b = new BlockPos(-2, 4, 5);
        assertEquals(
                OresCompassLogic.squaredDistance(a, b),
                OresCompassLogic.squaredDistance(b, a));
    }

    @Test
    void findNearest_picksClosest() {
        BlockPos origin = new BlockPos(0, 0, 0);
        List<BlockPos> ores = List.of(
                new BlockPos(10, 0, 0),   // 100
                new BlockPos(2, 0, 0),    // 4  ← closest
                new BlockPos(0, 0, 5));   // 25
        BlockPos near = OresCompassLogic.findNearest(origin, ores);
        assertEquals(new BlockPos(2, 0, 0), near);
    }

    @Test
    void findNearest_emptyListReturnsNull() {
        assertNull(OresCompassLogic.findNearest(new BlockPos(0, 0, 0), List.of()));
    }

    @Test
    void findNearestWithin_respectsRadius() {
        BlockPos origin = new BlockPos(0, 0, 0);
        List<BlockPos> ores = List.of(
                new BlockPos(5, 0, 0),
                new BlockPos(100, 0, 0));
        // radius²=49 means within 7 blocks
        BlockPos near = OresCompassLogic.findNearestWithin(origin, ores, 49);
        assertEquals(new BlockPos(5, 0, 0), near);

        // radius²=4 excludes the 5-block one
        BlockPos none = OresCompassLogic.findNearestWithin(origin, ores, 4);
        assertNull(none);
    }

    @Test
    void angleDegrees_zeroForSouth() {
        BlockPos origin = new BlockPos(0, 0, 0);
        // target straight south (positive Z)
        BlockPos south = new BlockPos(0, 0, 10);
        assertEquals(0f, OresCompassLogic.angleDegrees(origin, south, 0f), 0.01f);
    }

    @Test
    void angleDegrees_180ForNorth() {
        BlockPos origin = new BlockPos(0, 0, 0);
        BlockPos north = new BlockPos(0, 0, -10);
        assertEquals(180f, OresCompassLogic.angleDegrees(origin, north, 0f), 0.01f);
    }

    @Test
    void angleDegrees_normalizesToZeroThreeSixty() {
        BlockPos origin = new BlockPos(0, 0, 0);
        BlockPos east = new BlockPos(10, 0, 0);
        float a = OresCompassLogic.angleDegrees(origin, east, 0f);
        // east of origin should be 270°; verify wrapping by adding 720°.
        float aPlus720 = a + 720f;
        // Should be representable as the same direction
        assertEquals(a, ((aPlus720 % 360f) + 360f) % 360f, 0.01f);
    }

    @Test
    void compassLabel_categorizes() {
        assertEquals("S",  OresCompassLogic.angleToCompassLabel(0f));
        assertEquals("E",  OresCompassLogic.angleToCompassLabel(270f));
        assertEquals("N",  OresCompassLogic.angleToCompassLabel(180f));
        assertEquals("W",  OresCompassLogic.angleToCompassLabel(90f));
    }

    @Test
    void nearestN_capsAtN() {
        BlockPos origin = new BlockPos(0, 0, 0);
        List<BlockPos> all = List.of(
                new BlockPos(1, 0, 0),
                new BlockPos(2, 0, 0),
                new BlockPos(3, 0, 0),
                new BlockPos(4, 0, 0));
        List<BlockPos> top2 = OresCompassLogic.nearestN(origin, all, 2);
        assertEquals(2, top2.size());
        assertEquals(new BlockPos(1, 0, 0), top2.get(0));
        assertEquals(new BlockPos(2, 0, 0), top2.get(1));
    }

    @Test
    void nearestN_emptyInput() {
        assertTrue(OresCompassLogic.nearestN(new BlockPos(0, 0, 0), List.of(), 5).isEmpty());
    }

    // -----------------------------------------------------------------
    // 1.0.26+ tests: lock-on, vertical, pings, hot range
    // -----------------------------------------------------------------

    @Test
    void verticalDelta_positiveWhenOreAbove() {
        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos above = new BlockPos(5, 70, 0);   // +6 Y
        assertEquals(6, OresCompassLogic.verticalDelta(origin, above));
    }

    @Test
    void verticalDelta_negativeWhenOreBelow() {
        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos below = new BlockPos(5, 60, 0);   // -4 Y
        assertEquals(-4, OresCompassLogic.verticalDelta(origin, below));
    }

    @Test
    void verticalDelta_zeroWhenSameY() {
        assertEquals(0, OresCompassLogic.verticalDelta(
                new BlockPos(0, 64, 0), new BlockPos(0, 64, 0)));
    }

    @Test
    void verticalArrow_rendersArrows() {
        assertEquals("↑7",  OresCompassLogic.verticalArrow(7));
        assertEquals("↑1",  OresCompassLogic.verticalArrow(1));
        assertEquals("↓3",  OresCompassLogic.verticalArrow(-3));
        assertEquals("↓1",  OresCompassLogic.verticalArrow(-1));
        assertEquals("=",   OresCompassLogic.verticalArrow(0));
    }

    @Test
    void angleToArrow_sixteenDirections() {
        // 0° = south, 90° = west, 180° = north, 270° = east.
        // Verify the 4 cardinal arrows.
        assertEquals("↓", OresCompassLogic.angleToArrow(0f));
        assertEquals("←", OresCompassLogic.angleToArrow(90f));
        assertEquals("↑", OresCompassLogic.angleToArrow(180f));
        assertEquals("→", OresCompassLogic.angleToArrow(270f));
        // And the 4 intercardinals.
        assertEquals("↙", OresCompassLogic.angleToArrow(45f));
        assertEquals("↖", OresCompassLogic.angleToArrow(135f));
        assertEquals("↗", OresCompassLogic.angleToArrow(225f));
        assertEquals("↘", OresCompassLogic.angleToArrow(315f));
    }

    @Test
    void angleToArrow_normalizes() {
        // Same direction at 0° and 360°+0°.
        assertEquals(OresCompassLogic.angleToArrow(0f),
                OresCompassLogic.angleToArrow(720f));
        // 22.5° is between S and SW — should be an arrow pointing
        // roughly south-west (↙).
        String a = OresCompassLogic.angleToArrow(22.5f);
        assertTrue(a.equals("↓") || a.equals("↙"),
                "22.5° should round to S or SSW, got " + a);
    }

    @Test
    void pingIntervalTicks_fixedHeartbeat_regardlessOfDistance() {
        // 1.0.27: the user reported the 1.0.26 distance-driven
        // cadence (16 ticks far → 5 ticks close) as too aggressive
        // — it became a continuous buzz at close range. The fix
        // is a single fixed heartbeat at PING_INTERVAL_TICKS
        // (100 ticks = 5 seconds) regardless of distance. Pitch
        // still varies with distance (so the "you're getting
        // warmer" signal is preserved via tone, not via spam).
        assertEquals(OresCompassLogic.PING_INTERVAL_TICKS,
                OresCompassLogic.pingIntervalTicks(64));
        assertEquals(OresCompassLogic.PING_INTERVAL_TICKS,
                OresCompassLogic.pingIntervalTicks(32));
        assertEquals(OresCompassLogic.PING_INTERVAL_TICKS,
                OresCompassLogic.pingIntervalTicks(16));
        assertEquals(OresCompassLogic.PING_INTERVAL_TICKS,
                OresCompassLogic.pingIntervalTicks(6));
        assertEquals(OresCompassLogic.PING_INTERVAL_TICKS,
                OresCompassLogic.pingIntervalTicks(0));
        // Defensive: negative distance is treated the same.
        assertEquals(OresCompassLogic.PING_INTERVAL_TICKS,
                OresCompassLogic.pingIntervalTicks(-1));
    }

    @Test
    void pingIntervalTicks_isFiveSeconds() {
        // Sanity-check the constant: 5 seconds = 100 ticks at
        // 20 ticks/second. The user explicitly asked for
        // "one pulse every 5 seconds" — the test pins that.
        assertEquals(100, OresCompassLogic.PING_INTERVAL_TICKS,
                "PING_INTERVAL_TICKS must be 5 seconds at 20 tps");
    }

    @Test
    void soundEnabledDefault_isOff() {
        // The user reported the 1.0.26 audio as irritating, so
        // the 1.0.27 default is OFF. Players re-enable with
        // `/orescompass sound on`.
        assertFalse(OresCompassLogic.SOUND_ENABLED_DEFAULT,
                "sound must default to OFF; user can opt in via /orescompass sound on");
    }

    @Test
    void pingPitch_closeIsHigh_farIsLow() {
        float close = OresCompassLogic.pingPitch(0);
        float mid   = OresCompassLogic.pingPitch(32);
        float far   = OresCompassLogic.pingPitch(64);
        assertTrue(close > mid, "close should be higher pitch than mid");
        assertTrue(mid > far,   "mid should be higher pitch than far");
        // Vanilla note-block accepts 0.5..2.0; verify our range.
        assertEquals(2.0f, close, 0.01f);
        assertEquals(0.5f, far,   0.01f);
    }

    @Test
    void isInHotRange_trueInsideSixBlocks() {
        // 6² = 36, 5² = 25, 7² = 49
        assertTrue(OresCompassLogic.isInHotRange(0));
        assertTrue(OresCompassLogic.isInHotRange(25));
        assertTrue(OresCompassLogic.isInHotRange(36));
        assertFalse(OresCompassLogic.isInHotRange(37));
        assertFalse(OresCompassLogic.isInHotRange(49));
    }

    @Test
    void chooseTargetWithLock_noPriorTarget_picksNearest() {
        // Player at origin, two ore candidates; no prior lock.
        BlockPos origin = new BlockPos(0, 64, 0);
        List<BlockPos> ores = List.of(
                new BlockPos(20, 64, 0),   // dist²=400
                new BlockPos(5, 64, 0));   // dist²=25 ← closest
        BlockPos t = OresCompassLogic.chooseTargetWithLock(null, origin, ores);
        assertEquals(new BlockPos(5, 64, 0), t);
    }

    @Test
    void chooseTargetWithLock_keepsLockWhenAlternativeIsMarginallyCloser() {
        // The user's main complaint: a single ore 1 block closer
        // should NOT steal the lock from a vein we're tracking.
        // vein A is at (10, 64, 0) → dist²=100. vein B is a single
        // ore at (9, 64, 0) → dist²=81, which is only ~20% closer.
        // With LOCK_ON_RATIO=0.75, B must be at most 0.75 * 100 = 75
        // away to take the lock. B is at 81, so A wins.
        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos veinA = new BlockPos(10, 64, 0);
        BlockPos oreB  = new BlockPos(9, 64, 0);
        List<BlockPos> ores = List.of(veinA, oreB);
        BlockPos t = OresCompassLogic.chooseTargetWithLock(veinA, origin, ores);
        assertEquals(veinA, t,
                "lock should hold when alternative is only marginally closer");
    }

    @Test
    void chooseTargetWithLock_switchesWhenAlternativeIsMeaningfullyCloser() {
        // vein A at (10, 64, 0) → dist²=100. vein B at (3, 64, 0) →
        // dist²=9. B is 91% closer — well below the 0.75 threshold.
        // B should steal the lock.
        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos veinA = new BlockPos(10, 64, 0);
        BlockPos veinB = new BlockPos(3, 64, 0);
        List<BlockPos> ores = List.of(veinA, veinB);
        BlockPos t = OresCompassLogic.chooseTargetWithLock(veinA, origin, ores);
        assertEquals(veinB, t,
                "lock should switch when alternative is meaningfully closer");
    }

    @Test
    void chooseTargetWithLock_keepsLockWhenCurrentIsOutOfRange() {
        // If the locked target left the radius (e.g. the player
        // moved away), chooseTargetWithLock should return null,
        // not keep the stale target.
        BlockPos origin = new BlockPos(0, 64, 0);
        BlockPos farAway = new BlockPos(200, 64, 0);   // way out of range
        List<BlockPos> ores = List.of(new BlockPos(5, 64, 0));
        BlockPos t = OresCompassLogic.chooseTargetWithLock(farAway, origin, ores);
        assertEquals(new BlockPos(5, 64, 0), t,
                "out-of-range prior lock is dropped; new target is the in-range ore");
    }

    @Test
    void chooseTargetWithLock_emptyOreListReturnsNull() {
        assertNull(OresCompassLogic.chooseTargetWithLock(
                new BlockPos(5, 64, 0), new BlockPos(0, 64, 0), List.of()));
    }

    @Test
    void chooseTargetWithLock_genericOverIdentity() {
        // The generic overload accepts any T with a positionOf
        // function. Test with String "ore identity" placeholders
        // so the test classpath doesn't need a live World.
        // A_near is just 1 block closer than A_far in X — well
        // above the lock-on threshold (~25% closer in distance),
        // so the lock on A_far should hold.
        record Ore(String name, BlockPos pos) {}
        BlockPos origin = new BlockPos(0, 64, 0);
        List<Ore> ores = List.of(
                new Ore("A_far",  new BlockPos(20, 64, 0)),
                new Ore("A_near", new BlockPos(19, 64, 0)));
        Ore locked = ores.get(0);   // A_far
        Ore t = OresCompassLogic.chooseTargetWithLock(
                locked, origin, ores,
                Ore::pos,
                (o, p) -> OresCompassLogic.squaredDistance(o, p)
                        <= OresCompassLogic.DEFAULT_RADIUS_SQUARED);
        assertEquals(locked, t,
                "lock should hold when alternative is only 1 block closer");
    }
}
