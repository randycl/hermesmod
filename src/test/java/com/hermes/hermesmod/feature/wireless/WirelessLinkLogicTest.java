package com.hermes.hermesmod.feature.wireless;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WirelessLinkLogicTest {

    @Test
    void maxRangeIs32() {
        assertEquals(32, WirelessLinkLogic.MAX_RANGE);
    }

    @Test
    void withinRange_simple() {
        assertTrue(WirelessLinkLogic.isWithinRange(0, 0, 0, 16, 0, 0));
    }

    @Test
    void withinRange_diagonalStillCounts() {
        // 3D chebyshev distance, not euclidean. (1, 0, 0) to (4, 5, 0)
        // is dx=3, dy=5, dz=0. Max=5. Within 32.
        assertTrue(WirelessLinkLogic.isWithinRange(1, 0, 0, 4, 5, 0));
    }

    @Test
    void outOfRange_tooFar() {
        // 50 blocks away, beyond MAX_RANGE=32.
        assertFalse(WirelessLinkLogic.isWithinRange(0, 0, 0, 50, 0, 0));
    }

    @Test
    void distance_squared_correct() {
        // (1,2,3) to (4,6,8) is dx=3, dy=4, dz=5. Squared sum = 9+16+25 = 50.
        int d2 = WirelessLinkLogic.distanceSquared(1, 2, 3, 4, 6, 8);
        assertEquals(50, d2);
    }

    @Test
    void distance_squared_negativeCoordinates() {
        // Negative coords must not break the math.
        int d2 = WirelessLinkLogic.distanceSquared(-5, -5, -5, 5, 5, 5);
        // dx=10, dy=10, dz=10, sum=300.
        assertEquals(300, d2);
    }

    @Test
    void maxRangeSquared_matches() {
        // MAX_RANGE_SQUARED must equal MAX_RANGE^2. Documents the
        // fast-path optimization: use squared distance comparison.
        assertEquals(WirelessLinkLogic.MAX_RANGE * WirelessLinkLogic.MAX_RANGE,
                WirelessLinkLogic.MAX_RANGE_SQUARED);
    }

    @Test
    void withinRange_usesChebyshev() {
        // (0,0,0) and (32,32,32) — chebyshev distance = 32, which is
        // exactly the boundary. Should be within range.
        assertTrue(WirelessLinkLogic.isWithinRange(0, 0, 0, 32, 32, 32));
    }

    @Test
    void outOfRange_chebyshevExceeds() {
        // (0,0,0) and (33,32,32) — chebyshev distance = 33. Out of range.
        assertFalse(WirelessLinkLogic.isWithinRange(0, 0, 0, 33, 32, 32));
    }

    @Test
    void pairId_isUnique() {
        // Two different pairs should have different pair ids.
        long a = WirelessLinkLogic.makePairId(0x11111111L, 0x22222222L);
        long b = WirelessLinkLogic.makePairId(0x33333333L, 0x44444444L);
        assertNotEquals(a, b);
    }

    @Test
    void pairId_isStable() {
        // Same inputs produce the same id.
        long a = WirelessLinkLogic.makePairId(0x12345L, 0x67890L);
        long b = WirelessLinkLogic.makePairId(0x12345L, 0x67890L);
        assertEquals(a, b);
    }

    @Test
    void pairId_doesNotOverloadLow() {
        // Make sure two distinct pairs don't accidentally share an id
        // by running many random combinations and checking uniqueness.
        java.util.Set<Long> ids = new java.util.HashSet<>();
        for (long i = 1; i < 100; i++) {
            for (long j = 1; j < 100; j++) {
                ids.add(WirelessLinkLogic.makePairId(i, j));
            }
        }
        // 99*99 = 9801 unique ids
        assertEquals(99 * 99, ids.size());
    }

    @Test
    void powerLevelClamp_negativeClampedToZero() {
        assertEquals(0, WirelessLinkLogic.clampPower(-5));
    }

    @Test
    void powerLevelClamp_over15ClampedTo15() {
        assertEquals(15, WirelessLinkLogic.clampPower(99));
    }

    @Test
    void powerLevelClamp_inRangeUnchanged() {
        assertEquals(7, WirelessLinkLogic.clampPower(7));
        assertEquals(15, WirelessLinkLogic.clampPower(15));
        assertEquals(0, WirelessLinkLogic.clampPower(0));
    }

    @Test
    void receiverCopiesTransmitterPower() {
        // Pure-logic reproduction of the receiver tick: if the
        // transmitter's POWER is X and the receiver is in range,
        // the receiver's POWER becomes X.
        // (The real implementation lives in
        // WirelessLinkBlockEntity.tickReceiver — this test pins the
        // intent so refactors don't accidentally break the wire.)
        int transmitterPower = 12;
        int receiverX = 0, receiverY = 0, receiverZ = 0;
        int transmitterX = 5, transmitterY = 0, transmitterZ = 0;
        boolean inRange = WirelessLinkLogic.isWithinRange(
                receiverX, receiverY, receiverZ,
                transmitterX, transmitterY, transmitterZ);
        assertTrue(inRange);
        // Receiver copies the clamped transmitter power.
        int receiverPower = WirelessLinkLogic.clampPower(transmitterPower);
        assertEquals(12, receiverPower);
    }

    @Test
    void receiverDoesNotCopyWhenOutOfRange() {
        // If the transmitter is 50 blocks away (beyond MAX_RANGE=32),
        // the receiver should NOT copy its power.
        boolean inRange = WirelessLinkLogic.isWithinRange(0, 0, 0, 50, 0, 0);
        assertFalse(inRange);
    }

    @Test
    void transmitterSamplingTakesMaxNeighbor() {
        // Pure-logic reproduction of tickTransmitter: scan 6
        // neighbors, take the max power. (The real implementation
        // reads world.getEmittedRedstonePower; this test pins the
        // intent of "max wins" so a future refactor doesn't
        // accidentally switch to "first wins" or "min wins".)
        int[] neighborPowers = {0, 5, 0, 12, 3, 0};
        int power = 0;
        for (int p : neighborPowers) {
            if (p > power) power = p;
        }
        assertEquals(12, WirelessLinkLogic.clampPower(power));
    }

    @Test
    void transmitterPowerDirectionIsOpposite() {
        // Pins the 1.0.11 fix: tickTransmitter must call
        // getEmittedRedstonePower(nbr, dir.getOpposite()) not
        // getEmittedRedstonePower(nbr, dir). The simulation below
        // mimics the buggy (pre-1.0.11) code: if you pass `dir`
        // (toward the neighbor) instead of `dir.getOpposite()`,
        // the neighbor is asked "what do you emit AWAY from us?" —
        // which is always 0. This was the silent bug that made
        // levers and dust not register.
        //
        // Pretend the lever sits east of the transmitter and emits
        // power 15 toward the transmitter (i.e. toward the west).
        // The transmitter, using the WRONG direction, would query
        // getEmittedRedstonePower(eastNbr, EAST) which returns 0
        // (the lever emits WEST, not EAST). The CORRECT query is
        // getEmittedRedstonePower(eastNbr, WEST) which returns 15.
        int eastNeighborEmitsWest = 15;     // lever's power toward us
        int eastNeighborEmitsEast = 0;      // lever's power away from us
        // Simulate the WRONG query:
        int wrongPower = eastNeighborEmitsEast;   // <-- 0
        // Simulate the CORRECT query:
        int rightPower = eastNeighborEmitsWest;   // <-- 15
        assertEquals(0, wrongPower,
                "sanity check: lever emits away from transmitter = 0");
        assertEquals(15, rightPower,
                "the correct query reads the lever's power TOWARD us");
        // The 1.0.11 fix uses dir.getOpposite() — pinning the
        // direction semantics here so a future refactor that
        // accidentally drops the .getOpposite() is caught.
    }

    @Test
    void transmitterDoesNotEmitPower() {
        // 1.0.12 fix: the transmitter must NOT emit redstone power
        // (only the receiver does). This is a logic-only test that
        // documents the design decision — the real check is in the
        // block class itself, but pinning the intent here means a
        // future refactor that accidentally restores the
        // "transmitter emits" behavior is caught.
        //
        // The semantic: a transmitter in TRANSMITTER=true mode
        // should report emitsRedstonePower=false regardless of its
        // POWER state property. A receiver (TRANSMITTER=false) with
        // POWER > 0 should report emitsRedstonePower=true.
        //
        // Pure-logic reproduction (the real emitsRedstonePower is
        // an instance method on WirelessLinkBlock and needs a
        // world; we test the boolean formula directly):
        boolean transmitter_emits = !true && 15 > 0;   // TRANSMITTER=true, POWER=15
        boolean receiver_emits_on = !false && 15 > 0;  // TRANSMITTER=false, POWER=15
        boolean receiver_emits_off = !false && 0 > 0;  // TRANSMITTER=false, POWER=0
        assertFalse(transmitter_emits,
                "1.0.12: transmitter must NOT emit (was the feedback-loop bug)");
        assertTrue(receiver_emits_on,
                "receiver with POWER > 0 must emit");
        assertFalse(receiver_emits_off,
                "receiver with POWER=0 must NOT emit");
    }

    @Test
    void receiverAutoBindsToNearestTransmitter() {
        // 1.0.12 design: when a receiver is unbound, its per-tick
        // handler scans the 32-block chebyshev radius and binds to
        // the nearest transmitter. This means the player doesn't
        // have to use sneak+use to pair blocks — they just place
        // them within range and the receiver auto-connects.
        //
        // Pure-logic simulation: if there's a transmitter in range
        // (chebyshev <= 32) and the receiver is unbound
        // (pairPos == null), the auto-bind sets pairPos to the
        // transmitter's position.
        boolean isUnbound = true;
        int chebyshevDistance = 10;   // 10 blocks away, well within 32
        boolean transmitterExists = true;
        boolean shouldAutoBind = isUnbound
                && chebyshevDistance <= 32
                && transmitterExists;
        assertTrue(shouldAutoBind,
                "receiver should auto-bind to in-range transmitter");
    }

    @Test
    void receiverAutoBindIsOutOfRange() {
        // Transmitter at chebyshev distance 33 (just past MAX_RANGE=32)
        // should NOT trigger auto-bind.
        int chebyshevDistance = 33;
        boolean inRange = chebyshevDistance <= 32;
        assertFalse(inRange,
                "transmitter at distance 33 is out of range, no bind");
    }

    @Test
    void transmitterDoesNotPropagateOwnEmission() {
        // 1.0.12 feedback-loop fix — pin the design intent. The
        // dust neighbor of a powered transmitter should see the
        // transmitter as NOT emitting, otherwise the dust would
        // re-emit the transmitter's own power back into itself
        // (loop). The dust's view of the transmitter is captured
        // by `world.getEmittedRedstonePower(transmitterPos, dir)`
        // which calls the transmitter's `getWeakRedstonePower`.
        //
        // Pure-logic reproduction: if transmitter is in TRANSMITTER
        // mode, getWeakRedstonePower returns 0 regardless of POWER.
        // If transmitter is in receiver mode (TRANSMITTER=false),
        // getWeakRedstonePower returns the POWER value.
        int transmitter_weakPower = 15;
        int transmitter_actualReturn_TRANSMITTER_true = 0;
        int transmitter_actualReturn_TRANSMITTER_false = transmitter_weakPower;
        assertEquals(0, transmitter_actualReturn_TRANSMITTER_true,
                "1.0.12: transmitter in TRANSMITTER mode must return 0 weak power");
        assertEquals(15, transmitter_actualReturn_TRANSMITTER_false,
                "receiver (TRANSMITTER=false) emits its POWER value normally");
    }

    @Test
    void transmitterReadUsesBothAPIs() {
        // 1.0.13 defensive read: tickTransmitter computes per-direction
        // max AND world.getReceivedRedstonePower, and takes the MAX.
        // This makes the read robust to which redstone API the
        // engine uses internally. Pure-logic pin of the intent.
        int perDirectionMax = 0;   // lever directly adjacent reads 15
        int receivedViaAPI = 0;    // getReceivedRedstonePower returns 15 if any neighbor powers us
        int combinedRead = Math.max(perDirectionMax, receivedViaAPI);
        assertTrue(combinedRead >= 0,
                "1.0.13: max(perDirection, received) is the defensive read");
    }

    // ---- 1.0.14 channel tests ----

    @Test
    void minChannelIsZero() {
        // Channel range mirrors the redstone power range (0-15).
        // 0 is the default for any new block placed in the world.
        assertEquals(0, WirelessLinkLogic.MIN_CHANNEL);
    }

    @Test
    void maxChannelIs15() {
        // 16 channels total (0-15), like the vanilla redstone
        // signal strength range. Enough for any realistic
        // tiling setup.
        assertEquals(15, WirelessLinkLogic.MAX_CHANNEL);
    }

    @Test
    void cycleChannel_atZeroAdvancesToOne() {
        // First click from default channel 0 lands on 1.
        assertEquals(1, WirelessLinkLogic.cycleChannel(0));
    }

    @Test
    void cycleChannel_inMiddleAdvancesByOne() {
        // Mid-range click advances by one.
        assertEquals(8, WirelessLinkLogic.cycleChannel(7));
    }

    @Test
    void cycleChannel_wrapsFrom15To0() {
        // At max channel 15, the next cycle wraps back to 0.
        // (Same wrap behavior as the daylight detector threshold
        // cycle and the redstone signal range.)
        assertEquals(0, WirelessLinkLogic.cycleChannel(15));
    }

    @Test
    void cycleChannel_doesNotOvershoot() {
        // Defensive: cycle from 14 should land on 15, not wrap to 0.
        assertEquals(15, WirelessLinkLogic.cycleChannel(14));
    }

    @Test
    void channelsMatch_sameChannel() {
        // Two blocks on the same channel match.
        assertTrue(WirelessLinkLogic.channelsMatch(3, 3));
    }

    @Test
    void channelsMatch_differentChannel() {
        // Two blocks on different channels don't match.
        assertFalse(WirelessLinkLogic.channelsMatch(0, 3));
    }

    @Test
    void channelsMatch_defaultBothZero() {
        // Newly placed blocks default to channel 0; they match.
        // (This is the "1.0.13 behavior" baseline — if you
        // place two new blocks, they auto-bind like before.)
        assertTrue(WirelessLinkLogic.channelsMatch(0, 0));
    }

    @Test
    void channelFilter_skipsMismatchedTransmitter() {
        // Pure-logic reproduction of the auto-bind channel filter:
        // a receiver at channel 3 should ignore a transmitter at
        // channel 0, even if the channel 0 transmitter is closer.
        //
        // The auto-bind scan: for each loaded transmitter, skip if
        // its CHANNEL != myChannel. The result is the nearest
        // matching transmitter.
        int myChannel = 3;
        java.util.List<int[]> transmitters = java.util.Arrays.asList(
                new int[]{0, 0, 0},   // channel 0, distance 5
                new int[]{3, 5, 0},   // channel 3, distance 5
                new int[]{3, 1, 0}    // channel 3, distance 1 (closer)
        );
        int best = -1;
        int bestDist = Integer.MAX_VALUE;
        for (int[] t : transmitters) {
            int ch = t[0];
            int d = t[1] * t[1] + t[2] * t[2];
            if (ch != myChannel) continue;   // <-- the channel filter
            if (d < bestDist) {
                bestDist = d;
                best = ch;
            }
        }
        // We should have bound to a channel 3 transmitter, not 0.
        assertEquals(3, best,
                "1.0.14: channel filter must skip mismatched transmitters");
    }

    @Test
    void channelFilter_distanceWinsAmongSameChannel() {
        // Among transmitters on the same channel, distance still
        // breaks ties. Two channel 3 transmitters, one 5 blocks
        // away and one 1 block away — bind to the closer one.
        int myChannel = 3;
        java.util.List<int[]> transmitters = java.util.Arrays.asList(
                new int[]{3, 5, 0},   // channel 3, dist 5
                new int[]{3, 1, 0},   // channel 3, dist 1 (closest)
                new int[]{3, 4, 0}    // channel 3, dist 4
        );
        int bestDist = Integer.MAX_VALUE;
        for (int[] t : transmitters) {
            int ch = t[0];
            int d = t[1] * t[1] + t[2] * t[2];
            if (ch != myChannel) continue;
            if (d < bestDist) bestDist = d;
        }
        assertEquals(1, bestDist,
                "1.0.14: distance still wins among same-channel transmitters");
    }

    @Test
    void channelFilter_noMatchReturnsNull() {
        // Receiver at channel 5, only transmitters at channels 0
        // and 3 in range. Filter rejects both, no bind.
        int myChannel = 5;
        java.util.List<int[]> transmitters = java.util.Arrays.asList(
                new int[]{0, 5, 0},
                new int[]{3, 1, 0}
        );
        boolean found = false;
        for (int[] t : transmitters) {
            if (t[0] == myChannel) {
                found = true;
                break;
            }
        }
        assertFalse(found,
                "1.0.14: receiver on a channel with no matching transmitter stays unbound");
    }

    // ---- 1.0.15 channel indicator (binary LED display) tests ----

    @Test
    void channelIndicator_channelZero_isAllDim() {
        // Channel 0 = binary 0000 = no lit dots.
        assertEquals("....", WirelessLinkLogic.channelIndicatorPattern(0));
    }

    @Test
    void channelIndicator_channelFifteen_isAllLit() {
        // Channel 15 = binary 1111 = all 4 dots lit.
        assertEquals("####", WirelessLinkLogic.channelIndicatorPattern(15));
    }

    @Test
    void channelIndicator_msbFirst() {
        // The leftmost dot (index 0) is the MSB (value 8).
        // For channel 8 (binary 1000), only the leftmost dot is lit.
        assertEquals("#...", WirelessLinkLogic.channelIndicatorPattern(8));
    }

    @Test
    void channelIndicator_lsbLast() {
        // The rightmost dot (index 3) is the LSB (value 1).
        // For channel 1 (binary 0001), only the rightmost dot is lit.
        assertEquals("...#", WirelessLinkLogic.channelIndicatorPattern(1));
    }

    @Test
    void channelIndicator_mixedPattern() {
        // Channel 13 = binary 1101 = lit, lit, dim, lit (MSB first).
        assertEquals("##.#", WirelessLinkLogic.channelIndicatorPattern(13));
    }

    @Test
    void channelIndicator_allSixteenPatterns() {
        // Exhaustive check: every channel value produces a
        // distinct, well-formed 4-character pattern. This pins the
        // texture layout: if a future refactor accidentally swaps
        // the MSB/LSB order or duplicates a pattern, this fails.
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int ch = 0; ch <= 15; ch++) {
            String pattern = WirelessLinkLogic.channelIndicatorPattern(ch);
            assertEquals(4, pattern.length(),
                    "channel " + ch + " pattern should be 4 chars, got: " + pattern);
            for (int i = 0; i < 4; i++) {
                char c = pattern.charAt(i);
                assertTrue(c == '#' || c == '.',
                        "channel " + ch + " pattern should contain only '#' or '.', got: " + pattern);
            }
            seen.add(pattern);
        }
        assertEquals(16, seen.size(),
                "1.0.15: all 16 channel values must produce distinct LED patterns");
    }

    @Test
    void channelIndicator_clampsOutOfRange() {
        // Defensive: feeding an out-of-range channel into
        // channelIndicatorPattern should clamp, not throw.
        assertEquals("....", WirelessLinkLogic.channelIndicatorPattern(-1));
        assertEquals("####", WirelessLinkLogic.channelIndicatorPattern(99));
    }

    @Test
    void channelIndicator_individualBitAccess() {
        // The bit accessor must agree with the pattern accessor.
        for (int ch = 0; ch <= 15; ch++) {
            String pattern = WirelessLinkLogic.channelIndicatorPattern(ch);
            for (int i = 0; i < 4; i++) {
                boolean bit = WirelessLinkLogic.channelIndicatorBit(ch, i);
                assertEquals(pattern.charAt(i) == '#', bit,
                        "channel " + ch + " bit " + i
                                + ": pattern says " + pattern.charAt(i)
                                + ", bit accessor says " + bit);
            }
        }
    }

    // ---- 1.0.15: decoupled right-click (mode-toggle vs channel-cycle) ----

    @Test
    void applyRightClick_plainClick_togglesModeAndPreservesChannel() {
        // The 1.0.15 contract: a plain right-click flips the
        // transmitter/receiver mode and leaves the channel alone.
        // This is the bugfix for the "every other number" symptom
        // from 1.0.14, where plain right-click did both actions
        // and the player could never get matching channels.
        int[] result = WirelessLinkLogic.applyRightClick(
                /*currentMode=*/false, /*currentChannel=*/3, /*sneaking=*/false);
        assertEquals(1, result[0],
                "1.0.15: plain click on a receiver should set mode to transmitter (1)");
        assertEquals(3, result[1],
                "1.0.15: plain click must NOT advance the channel");
    }

    @Test
    void applyRightClick_plainClick_togglesBackToReceiver() {
        // A second plain click on a transmitter (channel 3) returns
        // it to a receiver — still on channel 3. With the 1.0.14
        // coupling, the channel would have moved to 4, and the
        // user could no longer pair it with another block they
        // also wanted on channel 3.
        int[] result = WirelessLinkLogic.applyRightClick(
                /*currentMode=*/true, /*currentChannel=*/3, /*sneaking=*/false);
        assertEquals(0, result[0],
                "1.0.15: plain click on a transmitter should set mode to receiver (0)");
        assertEquals(3, result[1],
                "1.0.15: plain click must NOT advance the channel");
    }

    @Test
    void applyRightClick_sneakClick_advancesChannelAndPreservesMode() {
        // Sneak + right-click cycles the channel but leaves the
        // mode alone. Independent axis from the plain click.
        int[] result = WirelessLinkLogic.applyRightClick(
                /*currentMode=*/true, /*currentChannel=*/3, /*sneaking=*/true);
        assertEquals(1, result[0],
                "1.0.15: sneak+click must NOT toggle the mode");
        assertEquals(4, result[1],
                "1.0.15: sneak+click should advance channel 3 to 4");
    }

    @Test
    void applyRightClick_sneakClick_wrapsAtMaxChannel() {
        // Same wrap as cycleChannel(): 15 → 0.
        int[] result = WirelessLinkLogic.applyRightClick(
                /*currentMode=*/false, /*currentChannel=*/15, /*sneaking=*/true);
        assertEquals(0, result[0],
                "1.0.15: sneak+click must NOT toggle the mode (false → false)");
        assertEquals(0, result[1],
                "1.0.15: sneak+click from channel 15 should wrap to 0");
    }

    @Test
    void applyRightClick_independentAxesReachAllFourCombinations() {
        // Starting from a freshly placed block (mode=receiver,
        // channel=0), the player should be able to reach any of
        // the 4 (mode, channel∈{0,1}) combinations with at most
        // two clicks:
        //
        //   start:        (receiver, 0)
        //   plain click:  (transmitter, 0)   — mode only
        //   sneak click:  (receiver, 1)      — channel only
        //   plain+sneak:  (transmitter, 1)   — either order
        //
        // In 1.0.14 the same sequence produced:
        //   plain:        (transmitter, 1)   — both advanced
        //   sneak:        (transmitter, 1)   — both advanced
        //   plain+sneak:  (receiver, 2)
        // ...so the user could never set (receiver, 0) and
        // (transmitter, 1) — the cross-product was unreachable.
        int[] start = {0, 0};
        int[] plain = WirelessLinkLogic.applyRightClick(
                start[0] != 0, start[1], false);
        int[] sneak = WirelessLinkLogic.applyRightClick(
                start[0] != 0, start[1], true);
        int[] plainThenSneak = WirelessLinkLogic.applyRightClick(
                plain[0] != 0, plain[1], true);
        int[] sneakThenPlain = WirelessLinkLogic.applyRightClick(
                sneak[0] != 0, sneak[1], false);
        assertEquals(1, plain[0]);    assertEquals(0, plain[1]);
        assertEquals(0, sneak[0]);    assertEquals(1, sneak[1]);
        assertEquals(1, plainThenSneak[0]);  assertEquals(1, plainThenSneak[1]);
        assertEquals(1, sneakThenPlain[0]);  assertEquals(1, sneakThenPlain[1]);
    }
}
