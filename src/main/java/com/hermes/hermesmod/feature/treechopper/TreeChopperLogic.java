package com.hermes.hermesmod.feature.treechopper;

import net.minecraft.block.BlockState;
import net.minecraft.registry.tag.BlockTags;

/**
 * Pure-logic helpers for the <b>Tree Chopper</b> feature.
 *
 * <p>When a player with the Tree Chopper Ring equipped breaks a log
 * block, the mod walks the connected trunk of the same wood type and
 * breaks the entire tree in one go. The shape is similar to
 * {@code VeinMinerLogic} (BFS over six-way neighbors with a max
 * count) but the cap is much larger — a single dark-oak tree can
 * have ~80 log blocks, and the largest modded trees push past 200.
 *
 * <h2>Same-tree predicate</h2>
 *
 * <p>Two logs belong to the same tree iff they are the same block
 * type. We do NOT cross wood-type boundaries: a connected
 * oak-spruce-oak-spruce log sequence is treated as two separate
 * trees (a "tree" here is a connected component of one wood type).
 * This matches vanilla tree placement and avoids accidentally
 * chopping a neighbor's different-species tree that happens to be
 * touching.
 *
 * <h2>Bounded BFS</h2>
 *
 * <p>The BFS is bounded by {@link #MAX_TREE_SIZE} to protect the
 * server from a misclick on a massive modded tree. When the cap is
 * hit, the rest of the tree is left for the player to chop
 * normally.
 *
 * <p>This class is intentionally minimal: it exposes the predicates
 * and constants, and the {@code Bootstrap} class calls
 * {@code VeinMinerLogic.findConnected} directly with them, keeping
 * the BFS algorithm itself in one place. The Logic class is the
 * part that's easy to unit-test (it has no Minecraft bootstrap
 * dependencies — just the {@code BlockTags} static reference, which
 * loads fine on the classpath without a running game).
 */
public final class TreeChopperLogic {

    /**
     * Maximum number of log blocks a single tree-chop can break.
     * Sized for the largest vanilla tree (dark oak: ~80 blocks)
     * with a generous margin for modded trees.
     */
    public static final int MAX_TREE_SIZE = 256;

    private TreeChopperLogic() {}

    /**
     * @return true if the block is a "log" for tree-chopper purposes.
     *         We accept any block in {@link BlockTags#LOGS} which
     *         covers every vanilla log (oak, spruce, birch, jungle,
     *         acacia, dark oak, mangrove, cherry, crimson stem,
     *         warped stem) plus any modded log tagged with LOGS.
     */
    public static boolean isLog(BlockState state) {
        return state.isIn(BlockTags.LOGS);
    }
}
