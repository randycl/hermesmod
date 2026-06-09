package com.hermes.hermesmod.feature.redstone;

/**
 * OR gate: output is 15 iff AT LEAST ONE input is non-zero.
 *
 * <p>See {@link LogicGatesLogic#orOp} for the truth table and
 * {@link LogicGateBlock} for the shared input/output handling.
 */
public final class OrGateBlock extends LogicGateBlock {
    public OrGateBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected int computeOutput(int a, int b) {
        return LogicGatesLogic.orOp(a, b);
    }
}
