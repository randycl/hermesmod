package com.hermes.hermesmod.feature.redstone;

/**
 * XOR gate: output is 15 iff EXACTLY ONE input is non-zero.
 *
 * <p>See {@link LogicGatesLogic#xorOp} for the truth table and
 * {@link LogicGateBlock} for the shared input/output handling.
 */
public final class XorGateBlock extends LogicGateBlock {
    public XorGateBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected int computeOutput(int a, int b) {
        return LogicGatesLogic.xorOp(a, b);
    }
}
