package com.hermes.hermesmod.feature.lavasponge;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;

/**
 * The custom <b>Lava Sponge</b> block.
 *
 * <p><b>Design:</b> the lava sponge is a REUSABLE storage device, not a
 * one-shot absorber like the vanilla water sponge. This is deliberate
 * (see docs/features/09-lava-sponge.md for the rationale). The vanilla
 * sponge "absorbs water and becomes wet; wet sponge can't absorb more"
 * model doesn't translate cleanly to lava — players would have to keep
 * crafting new sponges, and a "wet lava sponge" has no real
 * information value beyond the dry state.
 *
 * <p>Behavior:
 * <ol>
 *   <li><b>Placement</b>: when the block is added to the world, it
 *       scans a 3×3×3 cube centered on itself for lava blocks,
 *       removes them, and stores the count in the
 *       {@link LavaSpongeBlockEntity} (capped at
 *       {@link LavaSpongeLogic#MAX_CAPACITY}).</li>
 *   <li><b>Sneak+use</b>: when the player sneaks and right-clicks
 *       the block, one stored lava block is released into the world
 *       adjacent to the sponge.</li>
 *   <li><b>Hardness</b>: matches the vanilla sponge (0.6).</li>
 *   <li><b>Drop on break</b>: breaking the sponge drops itself
 *       (preserving any stored lava state is intentionally not
 *       done — the player can re-place to absorb fresh lava).</li>
 * </ol>
 *
 * <p>Extends {@link BlockWithEntity} (not {@link Block}) so the
 * engine auto-creates the {@link LavaSpongeBlockEntity} on
 * placement. The earlier {@code Block} extension relied on a
 * {@code getOrCreateBE} hack that could lose the count on chunk
 * reload.
 */
public class LavaSpongeBlock extends BlockWithEntity {

    public LavaSpongeBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BlockWithEntity> getCodec() {
        return com.mojang.serialization.MapCodec.unit(this);
    }

    @Override
    public net.minecraft.block.entity.BlockEntity createBlockEntity(
            BlockPos pos, BlockState state) {
        return new LavaSpongeBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.screen.NamedScreenHandlerFactory createScreenHandlerFactory(
            BlockState state, World world, BlockPos pos) {
        return null;   // no GUI
    }

    @Override
    protected void onBlockAdded(BlockState state, World world, BlockPos pos,
                                BlockState oldState, boolean notify) {
        super.onBlockAdded(state, world, pos, oldState, notify);
        if (world.isClient()) return;
        // Only absorb on initial placement, not on every state update.
        if (oldState.isOf(this)) return;
        absorbLava(world, pos);
    }

    /**
     * Scan a 3×3×3 cube around {@code center} for lava blocks.
     * Replace each with air and accumulate the count in the
     * block entity. Cap at {@link LavaSpongeLogic#MAX_CAPACITY}.
     */
    private void absorbLava(World world, BlockPos center) {
        int absorbed = 0;
        for (BlockPos p : cubeAround(center, LavaSpongeLogic.ABSORB_RADIUS)) {
            BlockState bs = world.getBlockState(p);
            if (!isLava(bs)) continue;
            world.setBlockState(p, Blocks.AIR.getDefaultState());
            absorbed++;
            if (absorbed >= LavaSpongeLogic.MAX_CAPACITY) break;
        }
        if (absorbed > 0) {
            world.playSound(null, center, SoundEvents.BLOCK_SPONGE_ABSORB,
                    SoundCategory.BLOCKS, 1.0f, 1.0f);
            if (world instanceof net.minecraft.server.world.ServerWorld sw) {
                sw.spawnParticles(ParticleTypes.POOF,
                        center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                        8, 0.5, 0.5, 0.5, 0.01);
            }
        }
        // The engine already created the BE because this block
        // extends BlockWithEntity — no manual creation needed.
        LavaSpongeBlockEntity be = getBE(world, center);
        if (be != null) {
            be.addStoredLava(absorbed);
        }
    }

    @Override
    protected ActionResult onUseWithItem(ItemStack stack,
                                          BlockState state, World world,
                                          BlockPos pos, PlayerEntity player,
                                          Hand hand, BlockHitResult hit) {
        if (world.isClient()) return ActionResult.SUCCESS;
        if (!player.isSneaking()) {
            // Normal right-click: behave like a normal block (no-op).
            return ActionResult.PASS;
        }
        // Sneak + use: release one stored lava block.
        LavaSpongeBlockEntity be = getBE(world, pos);
        if (be == null) return ActionResult.PASS;
        if (!LavaSpongeLogic.canRelease(be.getStoredLava())) {
            // Empty — tell the player with a puff of smoke.
            world.playSound(null, pos, SoundEvents.BLOCK_FIRE_EXTINGUISH,
                    SoundCategory.BLOCKS, 0.5f, 1.5f);
            return ActionResult.SUCCESS;
        }
        // Pick a release position: the block face the player is looking at,
        // or up if that face is solid.
        BlockPos target = pos.offset(hit.getSide());
        if (!world.getBlockState(target).isReplaceable()) {
            target = pos.up();
        }
        if (!world.getBlockState(target).isReplaceable()) {
            // No room to release.
            return ActionResult.SUCCESS;
        }
        world.setBlockState(target, Blocks.LAVA.getDefaultState());
        be.releaseOne();
        world.playSound(null, pos, SoundEvents.BLOCK_LAVA_POP,
                SoundCategory.BLOCKS, 0.5f, 1.0f);
        return ActionResult.SUCCESS;
    }

    /**
     * Drop the block as an item when broken. Default behavior for
     * BlockWithEntity in 1.20.5+ drops the block with NBT attached;
     * we override to drop a clean stack of the default block item.
     */
    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos,
                                   BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock())) {
            ItemStack drop = new ItemStack(LavaSpongeBootstrap.BLOCK);
            ItemEntity entity = new ItemEntity(
                    world, pos.getX() + 0.5,
                    pos.getY() + 0.5, pos.getZ() + 0.5, drop);
            world.spawnEntity(entity);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    /** True if {@code state} is any kind of lava block (source or flowing). */
    private static boolean isLava(BlockState state) {
        return state.isOf(Blocks.LAVA);
    }

    /** Get the block entity at {@code pos}, or null. */
    private static LavaSpongeBlockEntity getBE(World world, BlockPos pos) {
        if (world.getBlockEntity(pos) instanceof LavaSpongeBlockEntity be) {
            return be;
        }
        return null;
    }

    /**
     * Yield every BlockPos in the cube of side
     * {@code 2*radius + 1} centered on {@code center}.
     */
    private static Iterable<BlockPos> cubeAround(BlockPos center, int radius) {
        Set<BlockPos> out = new HashSet<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    out.add(center.add(dx, dy, dz));
                }
            }
        }
        return out;
    }
}
