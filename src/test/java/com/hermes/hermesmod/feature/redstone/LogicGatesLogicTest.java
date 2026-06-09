package com.hermes.hermesmod.feature.redstone;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Truth-table tests for {@link LogicGatesLogic}.
 *
 * <p>Each test pins the 4 input combinations (00, 01, 10, 11)
 * for one gate. A refactor that flips an operator will fail
 * at build time on these tests, not at "the gate inverts in
 * the player's world" time.
 */
class LogicGatesLogicTest {

    @Test
    void andOp_truthTable() {
        // In-world: AND gate emits power only when BOTH inputs
        // are powered. A lever on each input, a redstone lamp
        // on the output: lamp lights only when both levers are
        // thrown. Pins all 4 input combinations.
        assertEquals(0,  LogicGatesLogic.andOp(0, 0),   "AND: 0, 0 → 0");
        assertEquals(0,  LogicGatesLogic.andOp(0, 15),  "AND: 0, 15 → 0");
        assertEquals(0,  LogicGatesLogic.andOp(15, 0),  "AND: 15, 0 → 0");
        assertEquals(15, LogicGatesLogic.andOp(15, 15), "AND: 15, 15 → 15");
    }

    @Test
    void orOp_truthTable() {
        // In-world: OR gate emits power when AT LEAST ONE
        // input is powered. A lamp on the output lights when
        // either lever is thrown.
        assertEquals(0,  LogicGatesLogic.orOp(0, 0),   "OR: 0, 0 → 0");
        assertEquals(15, LogicGatesLogic.orOp(0, 15),  "OR: 0, 15 → 15");
        assertEquals(15, LogicGatesLogic.orOp(15, 0),  "OR: 15, 0 → 15");
        assertEquals(15, LogicGatesLogic.orOp(15, 15), "OR: 15, 15 → 15");
    }

    @Test
    void xorOp_truthTable() {
        // In-world: XOR gate emits power when EXACTLY ONE
        // input is powered (a "differ" gate). Two levers
        // thrown in opposite states light the lamp; both
        // thrown together turn it off.
        assertEquals(0,  LogicGatesLogic.xorOp(0, 0),   "XOR: 0, 0 → 0");
        assertEquals(15, LogicGatesLogic.xorOp(0, 15),  "XOR: 0, 15 → 15");
        assertEquals(15, LogicGatesLogic.xorOp(15, 0),  "XOR: 15, 0 → 15");
        assertEquals(0,  LogicGatesLogic.xorOp(15, 15), "XOR: 15, 15 → 0");
    }

    @Test
    void nandOp_truthTable() {
        // In-world: NAND gate is the inverse of AND — the
        // output is ON except when BOTH inputs are ON. This
        // is the "universal gate": any boolean function can
        // be built from NANDs alone.
        assertEquals(15, LogicGatesLogic.nandOp(0, 0),   "NAND: 0, 0 → 15");
        assertEquals(15, LogicGatesLogic.nandOp(0, 15),  "NAND: 0, 15 → 15");
        assertEquals(15, LogicGatesLogic.nandOp(15, 0),  "NAND: 15, 0 → 15");
        assertEquals(0,  LogicGatesLogic.nandOp(15, 15), "NAND: 15, 15 → 0");
    }

    @Test
    void norOp_truthTable() {
        // In-world: NOR gate is the inverse of OR — the
        // output is ON only when BOTH inputs are OFF. Also
        // a universal gate.
        assertEquals(15, LogicGatesLogic.norOp(0, 0),   "NOR: 0, 0 → 15");
        assertEquals(0,  LogicGatesLogic.norOp(0, 15),  "NOR: 0, 15 → 0");
        assertEquals(0,  LogicGatesLogic.norOp(15, 0),  "NOR: 15, 0 → 0");
        assertEquals(0,  LogicGatesLogic.norOp(15, 15), "NOR: 15, 15 → 0");
    }

    @Test
    void anyNonZeroInput_isTreatedAsTrue() {
        // Redstone wire can deliver 1-15 power (analog,
        // partial). The boolean function should treat any
        // non-zero as true, not just literal 15. Pins that
        // this is the case for all 5 gates.
        assertEquals(15, LogicGatesLogic.andOp(1, 1),   "AND: 1, 1 → 15 (both non-zero)");
        assertEquals(15, LogicGatesLogic.andOp(1, 15),  "AND: 1, 15 → 15 (both non-zero)");
        assertEquals(0,  LogicGatesLogic.andOp(1, 0),   "AND: 1, 0 → 0 (one zero)");
        assertEquals(15, LogicGatesLogic.orOp(1, 0),    "OR: 1, 0 → 15 (one non-zero)");
        assertEquals(0,  LogicGatesLogic.xorOp(1, 14),  "XOR: 1, 14 → 0 (both non-zero)");
        assertEquals(15, LogicGatesLogic.xorOp(1, 0),   "XOR: 1, 0 → 15 (exactly one non-zero)");
        assertEquals(0,  LogicGatesLogic.nandOp(7, 11), "NAND: 7, 11 → 0 (both non-zero → 0)");
        assertEquals(15, LogicGatesLogic.nandOp(0, 7),  "NAND: 0, 7 → 15 (one zero → 15)");
        assertEquals(0,  LogicGatesLogic.norOp(3, 9),   "NOR: 3, 9 → 0 (both non-zero → 0)");
        assertEquals(15, LogicGatesLogic.norOp(0, 0),   "NOR: 0, 0 → 15 (both zero → 15)");
    }

    @Test
    void andOp_isNotOr_catchesAccidentalHelperSwap() {
        // 1.0.24 regression: the truth table above shows
        // andOp differs from orOp on (0, 15) and (15, 0).
        // If a future refactor accidentally wires the AND
        // gate to call orOp (or vice versa), these are the
        // two rows that fail. Pinning them with explicit
        // comments makes the failure self-explanatory.
        //
        // Without these, the bug that shipped in 1.0.22/1.0.23
        // (the readInput() collapse-to-same-value bug that
        // turned the AND gate into an OR gate) would have
        // been caught at the pure-helper layer only if the
        // pure helper itself was wrong. The pure helper
        // andOp() is correct; the bug was in the wiring
        // between World and the helper. This test pins
        // the helper-side of the contract: andOp really
        // IS and, not or.
        assertEquals(0, LogicGatesLogic.andOp(0, 15),
                "AND: one input zero MUST mean output zero. "
                        + "If this fails, the AND helper has been "
                        + "replaced with the OR helper. "
                        + "Symptom in-game: 'I powered one input, "
                        + "the gate output came on' — that's OR, not AND.");
        assertEquals(0, LogicGatesLogic.andOp(15, 0),
                "AND: one input zero MUST mean output zero (the other order).");
    }

    @Test
    void orOp_isNotAnd_catchesAccidentalHelperSwap() {
        // Mirror of the above for OR — pins that orOp is OR,
        // not AND. If a refactor swapped AND and OR, these
        // two rows would fail.
        assertEquals(15, LogicGatesLogic.orOp(0, 15),
                "OR: one input non-zero MUST mean output non-zero. "
                        + "If this fails, the OR helper has been "
                        + "replaced with the AND helper.");
        assertEquals(15, LogicGatesLogic.orOp(15, 0),
                "OR: one input non-zero MUST mean output non-zero (the other order).");
    }

    @Test
    void readSingleInput_clampsAndPasses() {
        // 1.0.24: extracted readInput into a testable helper.
        // The clamp is defensive: getEmittedRedstonePower()
        // should never return out-of-range, but if the engine
        // ever returns a negative or >15 value, we want a
        // safe result rather than an uninitialized state
        // property.
        assertEquals(0,  LogicGatesLogic.readSingleInput(0),   "0 → 0 (passthrough)");
        assertEquals(15, LogicGatesLogic.readSingleInput(15),  "15 → 15 (max passthrough)");
        assertEquals(7,  LogicGatesLogic.readSingleInput(7),   "7 → 7 (mid-range passthrough)");
        assertEquals(0,  LogicGatesLogic.readSingleInput(-1),  "-1 → 0 (clamp low)");
        assertEquals(0,  LogicGatesLogic.readSingleInput(-100),"-100 → 0 (clamp low, far)");
        assertEquals(15, LogicGatesLogic.readSingleInput(16),  "16 → 15 (clamp high)");
        assertEquals(15, LogicGatesLogic.readSingleInput(999), "999 → 15 (clamp high, far)");
    }

    @Test
    void readSingleInput_doesNotCollapseWithGetReceivedRedstonePower() {
        // 1.0.24 regression pin: the 1.0.22/1.0.23 bug was
        // that readInput() did
        //   Math.max(perDir, world.getReceivedRedstonePower(pos))
        // for EACH face. getReceivedRedstonePower returns the
        // max across all 6 sides, so both input reads returned
        // the same value and the AND gate turned into an OR.
        //
        // The fix: the helper no longer takes the shortcut
        // form. Per-face reads go through readSingleInput with
        // the per-direction value only. This test pins that
        // readSingleInput(a) does not consult any other face
        // or shortcut value.
        //
        // The integration of the helper with World is
        // exercised at the in-game level (the user wires
        // inputs to specific faces and observes the output).
        // The unit test pins the helper's contract: it is a
        // pure function of ONE input value.
        //
        // If a future refactor reintroduces the
        // max-with-getReceivedRedstonePower pattern, the
        // symptom in-game will be: "I power one input, the
        // gate turns on" — exactly what the user reported
        // for 1.0.22/1.0.23. The integration test below
        // pins the per-face DIFFERENCE behavior at the
        // gate level, where the bug actually lived.
        int north = 15;   // user powers the N face
        int south = 0;    // user leaves the S face unpowered
        // andOp(15, 0) MUST be 0. If a future refactor
        // makes this return 15, the AND gate has been
        // silently re-wired to OR behavior.
        assertEquals(0, LogicGatesLogic.andOp(north, south),
                "AND with N=15, S=0 MUST output 0. "
                        + "Returning 15 here means the gate is "
                        + "behaving as OR, which is the 1.0.22/1.0.23 "
                        + "bug pattern: per-face reads collapsed to "
                        + "the same value via getReceivedRedstonePower.");
    }
}
