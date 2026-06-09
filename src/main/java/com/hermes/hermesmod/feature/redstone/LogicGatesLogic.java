package com.hermes.hermesmod.feature.redstone;

/**
 * Pure-logic helpers for the 5 redstone logic gates
 * (AND, OR, XOR, NAND, NOR).
 *
 * <p>Each function takes 2 input powers (0-15, treated as
 * boolean: 0 = false, anything non-zero = true) and returns
 * 1 output power (0 = false, 15 = true). The pure-function
 * shape makes the truth table unit-testable without
 * instantiating a Minecraft {@link net.minecraft.world.World}.
 *
 * <h2>1.0.22 design notes</h2>
 *
 * <p>The 5 gates are <b>stateless</b>: there is no BlockEntity.
 * State lives in the {@code POWER} IntProperty on the
 * blockstate. The block reads the 2 input faces' power,
 * dispatches to the appropriate helper here, and updates
 * POWER. This matches the vanilla pattern for
 * {@code redstone_wire} and {@code repeater} — small, fast,
 * no per-tick work needed.
 *
 * <p><b>Non-zero as true.</b> Redstone power can be 1-15 from
 * a wire (with partial power from analog sources). The boolean
 * functions treat any non-zero as true. Output is always 0
 * (off) or 15 (full power) — the gates are digital, not
 * analog.
 *
 * <h2>1.0.24 addition: {@link #readSingleInput} helper</h2>
 *
 * <p>Extracted from {@code LogicGateBlock.readInput} so the
 * per-direction redstone read is unit-testable. The 1.0.22
 * version of {@code readInput} silently maxed the per-direction
 * read with {@code getReceivedRedstonePower(pos)}; for a
 * multi-input gate this collapsed both input reads to the same
 * value, turning AND into OR. The new helper just wraps the
 * per-direction read with a clamp; the "should this be a
 * defensive max" decision is now the caller's, and the helper
 * is straightforward to test.
 */
public final class LogicGatesLogic {
    private LogicGatesLogic(){}

    /**
     * AND: output is true iff BOTH inputs are non-zero.
     *
     * <p>Truth table (inputA, inputB → output):
     * <pre>
     *   0,  0 →  0
     *   0, 15 →  0
     *  15,  0 →  0
     *  15, 15 → 15
     * </pre>
     */
    public static int andOp(int a, int b) {
        return (a != 0 && b != 0) ? 15 : 0;
    }

    /**
     * OR: output is true iff AT LEAST ONE input is non-zero.
     *
     * <p>Truth table:
     * <pre>
     *   0,  0 →  0
     *   0, 15 → 15
     *  15,  0 → 15
     *  15, 15 → 15
     * </pre>
     */
    public static int orOp(int a, int b) {
        return (a != 0 || b != 0) ? 15 : 0;
    }

    /**
     * XOR: output is true iff EXACTLY ONE input is non-zero.
     *
     * <p>Truth table:
     * <pre>
     *   0,  0 →  0
     *   0, 15 → 15
     *  15,  0 → 15
     *  15, 15 →  0
     * </pre>
     */
    public static int xorOp(int a, int b) {
        // XOR via Java's `^` on booleans, then promote to 0/15.
        return ((a != 0) ^ (b != 0)) ? 15 : 0;
    }

    /**
     * NAND: output is true iff NOT both inputs are non-zero.
     * The logical inverse of AND.
     *
     * <p>Truth table:
     * <pre>
     *   0,  0 → 15
     *   0, 15 → 15
     *  15,  0 → 15
     *  15, 15 →  0
     * </pre>
     */
    public static int nandOp(int a, int b) {
        return (a != 0 && b != 0) ? 0 : 15;
    }

    /**
     * NOR: output is true iff NEITHER input is non-zero.
     * The logical inverse of OR.
     *
     * <p>Truth table:
     * <pre>
     *   0,  0 → 15
     *   0, 15 →  0
     *  15,  0 →  0
     *  15, 15 →  0
     * </pre>
     */
    public static int norOp(int a, int b) {
        return (a != 0 || b != 0) ? 0 : 15;
    }

    /**
     * Per-face redstone read for a single input of a multi-input
     * gate. Returns the value delivered on the queried face,
     * clamped to {@code [0, 15]}.
     *
     * <p>1.0.24 fix: this helper does NOT add a defensive
     * {@code Math.max(perDirection, getReceivedRedstonePower)}
     * shortcut. That shortcut is correct for a SINGLE-input
     * sensor (where "is anything powering this block" is the
     * right question) but is INCORRECT for a multi-input gate
     * (where two face-specific reads must produce two
     * potentially-different values). The caller is responsible
     * for choosing between the per-direction read and the
     * shortcut form based on whether per-face identity matters.
     *
     * @param perDirectionPower the value from
     *        {@code world.getEmittedRedstonePower(neighbor, dir.getOpposite())}
     *        — i.e. what the neighbor at {@code pos.offset(face)}
     *        is emitting TOWARD this block on the queried face.
     *        Negative or {@code > 15} values are clamped to the
     *        valid redstone range.
     */
    public static int readSingleInput(int perDirectionPower) {
        if (perDirectionPower < 0) return 0;
        if (perDirectionPower > 15) return 15;
        return perDirectionPower;
    }
}
