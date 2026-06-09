package com.hermes.hermesmod.feature.redstone;

/**
 * NAND gate: logical inverse of AND. Output is 15 unless BOTH
 * inputs are non-zero.
 *
 * <p>See {@link LogicGatesLogic#nandOp} for the truth table and
 * {@link LogicGateBlock} for the shared input/output handling.
 */
public final class NandGateBlock extends LogicGateBlock {
    public NandGateBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected int computeOutput(int a, int b) {
        return LogicGatesLogic.nandOp(a, b);
    }
}
