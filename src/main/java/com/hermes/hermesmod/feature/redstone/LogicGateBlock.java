package com.hermes.hermesmod.feature.redstone;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.block.WireOrientation;

/**
 * Shared base for the 5 redstone logic gates (AND, OR, XOR, NAND, NOR).
 *
 * <p>Each gate is a stateless block: state lives entirely in the
 * {@link #POWER} IntProperty (0-15). When a neighbor changes, the
 * block reads power from the 2 input faces (north and south),
 * calls {@link #computeOutput} to get the new power, and updates
 * POWER. It then calls {@code updateNeighbors} on the output
 * face (east) to propagate the change.
 *
 * <p><b>Input/output direction convention:</b> inputs on north
 * and south, output on east. Players can place redstone wire on
 * any of the 3 faces; the gate ignores the other 3 faces for
 * input but emits power on the east face only.
 *
 * <p>No BlockEntity needed — the POWER state is small and the
 * computation is O(1). This matches the vanilla pattern for
 * {@code redstone_wire} and {@code repeater}.
 */
public abstract class LogicGateBlock extends Block {
    /** Output power (0-15). 0 = unpowered, 15 = powered. */
    public static final IntProperty POWER = IntProperty.of("power", 0, 15);

    /** The 2 input faces: north and south. */
    private static final Direction[] INPUT_FACES = {Direction.NORTH, Direction.SOUTH};
    /** The output face: east. */
    private static final Direction OUTPUT_FACE = Direction.EAST;

    protected LogicGateBlock(Settings settings) {
        super(settings);
        setDefaultState(getDefaultState().with(POWER, 0));
    }

    /**
     * Compute the output power given 2 input powers (0-15).
     * Subclasses delegate to {@link LogicGatesLogic}.
     */
    protected abstract int computeOutput(int inputA, int inputB);

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(POWER);
    }

    @Override
    protected boolean emitsRedstonePower(BlockState state) {
        // Only emit on the output face.
        return state.get(POWER) > 0;
    }

    @Override
    protected int getWeakRedstonePower(BlockState state, BlockView world,
                                       BlockPos pos, Direction direction) {
        // Only emit on the east face (the output face).
        if (direction == OUTPUT_FACE) {
            return state.get(POWER);
        }
        return 0;
    }

    @Override
    protected int getStrongRedstonePower(BlockState state, BlockView world,
                                        BlockPos pos, Direction direction) {
        // Same as weak for our purposes; the block doesn't store
        // a separate strong value.
        return getWeakRedstonePower(state, world, pos, direction);
    }

    /**
     * Re-read the inputs, recompute the output, and update the
     * block state if it changed. Called by neighborUpdate.
     */
    protected void refresh(World world, BlockPos pos, BlockState state) {
        int a = readInput(world, pos, INPUT_FACES[0]);
        int b = readInput(world, pos, INPUT_FACES[1]);
        int newPower = computeOutput(a, b);
        if (newPower != state.get(POWER)) {
            world.setBlockState(pos, state.with(POWER, newPower), 3);
        }
        // Always update neighbors on the output side, even if
        // power didn't change, to be safe (vanilla repeater does
        // this).
        for (Direction d : INPUT_FACES) {
            world.updateNeighbors(pos.offset(d), this);
        }
        world.updateNeighbors(pos.offset(OUTPUT_FACE), this);
    }

    @Override
    public void neighborUpdate(BlockState state, World world, BlockPos pos,
                               Block sourceBlock, WireOrientation wireOrientation,
                               boolean notify) {
        if (world.isClient()) return;
        refresh(world, pos, state);
    }

    /**
     * Read the redstone power being delivered to the block from
     * the given face. Uses the per-direction form ONLY — does
     * NOT max with {@code world.getReceivedRedstonePower(pos)},
     * because that shortcut returns the max of all 6 sides and
     * would collapse both input reads to the same value.
     *
     * <h2>1.0.24 fix: per-face identity on multi-input gates</h2>
     *
     * <p>The 1.0.22 / 1.0.23 implementation did
     * {@code Math.max(perDir, world.getReceivedRedstonePower(pos))}.
     * {@code getReceivedRedstonePower} returns the max weak
     * power being delivered to the block from ANY of the 6
     * sides — it's a "is anything powering this block" query,
     * not a "what is THIS face receiving" query. Calling it
     * for both the N input and the S input returned the same
     * value (the max across all 6 sides), so the gate saw
     * {@code and(X, X)} and output 15 whenever ANY side had
     * power — OR behavior, not AND. The XOR and NAND gates
     * were also broken for the same reason.
     *
     * <p>The right tool for a per-face read is the per-direction
     * API: {@code getEmittedRedstonePower(neighbor, dir.getOpposite())}
     * asks "what does the neighbor at {@code pos.offset(face)}
     * emit TOWARD me (in direction {@code face.getOpposite()})?"
     * That gives a true per-face value.
     *
     * <p>The "defensive MAX with getReceivedRedstonePower"
     * pattern (pitfall 13 of the block-entity-bugs skill) is
     * correct for SINGLE-input sensors that want to catch
     * diagonal-dust edge cases. It is INCORRECT for multi-input
     * gates that need to distinguish which face has power —
     * the two reads must use the per-direction form so they
     * don't collapse to the same value.
     *
     * <p>Diagonal-dust caveat: a redstone dust pointing
     * diagonally might not register via the per-direction
     * form. The fix in 1.0.22 was to silently fall back to
     * getReceivedRedstonePower, which broke the gate. The
     * 1.0.24 fix is to accept that limitation: a gate that
     * can't see diagonal dust is better than a gate that's
     * secretly an OR. Users who need diagonal-dust support
     * can use vanilla redstone wire to redirect.
     */
    private int readInput(World world, BlockPos pos, Direction face) {
        BlockPos neighborPos = pos.offset(face);
        return LogicGatesLogic.readSingleInput(
                world.getEmittedRedstonePower(neighborPos, face.getOpposite()));
    }
}
