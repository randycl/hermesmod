package com.hermes.hermesmod.feature.veinminer;

import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Pure-logic helpers for the <b>Vein Miner</b> feature.
 *
 * <p>When a player sneaks and breaks an ore, the entire connected
 * vein of the same block type is broken in one go. The BFS is
 * bounded by {@link #MAX_VEIN_SIZE} so a misclick on a huge
 * copper/coal vein doesn't lag the server.
 */
public final class VeinMinerLogic {

    /** Maximum number of blocks a single vein can contain. */
    public static final int MAX_VEIN_SIZE = 16;

    private VeinMinerLogic() {}

    /**
     * @return true if the block is a "mineable" ore for the vein-miner.
     *         We accept any block in {@link BlockTags#COAL_ORES},
     *         {@link BlockTags#IRON_ORES}, {@link BlockTags#COPPER_ORES},
     *         {@link BlockTags#GOLD_ORES}, {@link BlockTags#REDSTONE_ORES},
     *         {@link BlockTags#LAPIS_ORES}, {@link BlockTags#DIAMOND_ORES},
     *         {@link BlockTags#EMERALD_ORES}, plus ancient debris.
     */
    public static boolean isOre(BlockState state) {
        return state.isIn(BlockTags.COAL_ORES)
                || state.isIn(BlockTags.IRON_ORES)
                || state.isIn(BlockTags.COPPER_ORES)
                || state.isIn(BlockTags.GOLD_ORES)
                || state.isIn(BlockTags.REDSTONE_ORES)
                || state.isIn(BlockTags.LAPIS_ORES)
                || state.isIn(BlockTags.DIAMOND_ORES)
                || state.isIn(BlockTags.EMERALD_ORES);
    }

    /**
     * BFS over six-way neighbors, stopping when {@code max} is reached
     * or when {@code isMatch} rejects a position.
     *
     * <p>The {@code startValue} is the value at the start position
     * (pre-queried by the caller). The BFS does <b>not</b> re-query
     * the world at the start position, because in
     * {@code PlayerBlockBreakEvents.AFTER} the start block has
     * already been replaced with air. Treating that as a "non-match"
     * would cause the BFS to immediately return empty even though
     * the rest of the vein is intact.
     */
    public static <T> Set<BlockPos> findConnected(
            Function<BlockPos, T> lookup, BlockPos start, T startValue,
            Predicate<T> isMatch, int max) {
        Set<BlockPos> visited = new HashSet<>();
        if (!isMatch.test(startValue)) {
            return visited;
        }
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty() && visited.size() < max) {
            BlockPos p = queue.poll();
            for (BlockPos n : sixNeighbors(p)) {
                if (visited.size() >= max) {
                    break;
                }
                if (visited.contains(n)) {
                    continue;
                }
                T v = lookup.apply(n);
                if (isMatch.test(v)) {
                    visited.add(n);
                    queue.add(n);
                }
            }
        }
        return visited;
    }

    /** Backwards-compatible overload that queries the start value. */
    public static <T> Set<BlockPos> findConnected(
            Function<BlockPos, T> lookup, BlockPos start,
            Predicate<T> isMatch, int max) {
        return findConnected(lookup, start, lookup.apply(start), isMatch, max);
    }

    /** Six-way neighbors of a block position. */
    public static BlockPos[] sixNeighbors(BlockPos p) {
        return new BlockPos[]{
                p.add(1, 0, 0), p.add(-1, 0, 0),
                p.add(0, 1, 0), p.add(0, -1, 0),
                p.add(0, 0, 1), p.add(0, 0, -1),
        };
    }
}
