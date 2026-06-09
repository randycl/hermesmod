package com.hermes.hermesmod.feature.veinminer;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Set;

/**
 * Fabric wiring for the <b>Vein Miner</b> feature.
 *
 * <p>On {@link PlayerBlockBreakEvents#AFTER}, if the player was
 * sneaking and the broken block is an ore, the mod breaks the entire
 * connected vein of the same block type, up to
 * {@link VeinMinerLogic#MAX_VEIN_SIZE} blocks.
 */
public final class VeinMiner implements PlayerBlockBreakEvents.After {

    public static final VeinMiner INSTANCE = new VeinMiner();

    private VeinMiner() {}

    /** Called from {@code HermesMod#onInitialize}. */
    public static void register() {
        PlayerBlockBreakEvents.AFTER.register(INSTANCE);
    }

    @Override
    public void afterBlockBreak(World world, PlayerEntity player, BlockPos pos,
                                BlockState state, net.minecraft.block.entity.BlockEntity blockEntity) {
        if (world.isClient()) {
            return;
        }
        if (!player.isSneaking()) {
            return;
        }
        if (!VeinMinerLogic.isOre(state)) {
            return;
        }
        // Find the vein. The BFS needs the original block's state as
        // the "start value" because the world at `pos` is now air
        // (the block was already broken before AFTER fires). We
        // pass `state` directly so the BFS treats the origin as a
        // match even though the world has air there.
        Set<BlockPos> vein = VeinMinerLogic.findConnected(
                world::getBlockState, pos, state,
                s -> s.getBlock() == state.getBlock(),
                VeinMinerLogic.MAX_VEIN_SIZE);
        // Remove origin (already broken) and break the rest.
        vein.remove(pos);
        if (vein.isEmpty()) {
            return;
        }
        ServerWorld sw = (ServerWorld) world;
        Block block = state.getBlock();
        for (BlockPos p : vein) {
            BlockState s = sw.getBlockState(p);
            if (s.getBlock() == block) {
                Block.dropStacks(s, sw, p, blockEntity, player, player.getMainHandStack());
                sw.breakBlock(p, false);   // no drops — we just dropped manually
            }
        }
        HermesMod.LOGGER.debug("[VeinMiner] mined {} additional blocks", vein.size());
    }
}
