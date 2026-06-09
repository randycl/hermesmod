package com.hermes.hermesmod.feature.redstone;

/**
 * NOR gate: logical inverse of OR. Output is 15 only when BOTH
 * inputs are zero.
 *
 * <p>See {@link LogicGatesLogic#norOp} for the truth table and
 * {@link LogicGateBlock} for the shared input/output handling.
 */
public final class NorGateBlock extends LogicGateBlock {
    public NorGateBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected int computeOutput(int a, int b) {
        return LogicGatesLogic.norOp(a, b);
    }
}
