package com.hermes.hermesmod.feature.redstone;

/**
 * AND gate: output is 15 iff BOTH inputs are non-zero.
 *
 * <p>See {@link LogicGatesLogic#andOp} for the truth table and
 * {@link LogicGateBlock} for the shared input/output handling.
 */
public final class AndGateBlock extends LogicGateBlock {
    public AndGateBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected int computeOutput(int a, int b) {
        return LogicGatesLogic.andOp(a, b);
    }
}
