package com.hermes.hermesmod.feature.itemsorter;

import com.hermes.hermesmod.HermesMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * The <b>Item Sorter</b> block (1.0.32 redesign).
 *
 * <p>Per-side-configurable item filter. Each of the 6 faces is
 * independently set to:
 *
 * <ul>
 *   <li><b>DISABLED</b> — no items cross this face.
 *   <li><b>INPUT</b> — items can be PUSHED INTO the sorter
 *       from this face.
 *   <li><b>OUTPUT</b> — items can be PUSHED OUT of the sorter
 *       through this face.
 * </ul>
 *
 * <p>Each face also has a per-face <b>pass-through</b> boolean
 * that, when on, bypasses the filter on that face (any item
 * passes). Default: pass-through OFF (filter is enforced).
 *
 * <h2>Why a per-face configurable sorter?</h2>
 *
 * <p>Tileable: place two sorters next to each other, set
 * sorter A's east face to OUTPUT and sorter B's west face to
 * INPUT, and items flow A → B through a hopper line. With the
 * 1.0.30 single-bottom-output design this required both
 * sorters to share a face, which the GUI didn't expose.
 *
 * <h2>Default placement</h2>
 *
 * <p>All 6 faces default to DISABLED. The player must open
 * the GUI and configure at least one INPUT and one OUTPUT
 * face for the block to do anything. This is the safe
 * default: a passive block that doesn't route items until
 * configured.
 *
 * <h2>Right-click behaviors (1.0.32)</h2>
 *
 * <ul>
 *   <li><b>Plain right-click WITH an item in hand</b>:
 *       places that item in the filter slot (consumes the
 *       held item, the old filter is dropped at the block).
 *       GUI does NOT auto-open on this path.
 *   <li><b>Plain right-click WITHOUT an item in hand</b>:
 *       opens the GUI.
 *   <li><b>Sneak + right-click</b> (with or without item):
 *       opens the GUI. Sneak always means "I want to look
 *       at/manage the filter and face modes", never "set the
 *       filter".
 * </ul>
 *
 * <h2>Comparator output</h2>
 *
 * <p>The sorter exposes a signal of 0 (empty buffer) to 15
 * (5 slots × 64 items = 320 items) so the player can build
 * a "filter is processing" indicator.
 *
 * <h2>Tick work</h2>
 *
 * <p>The sorter has a {@code getTicker} that drains the
 * buffer to adjacent OUTPUT-face inventories once per game
 * tick. The input path is driven by the adjacent hoppers'
 * per-tick transfer (the sorter's SidedInventory hooks
 * answer "where can you insert / extract"). This is the
 * same split as a vanilla hopper's per-tick work.
 */
public class ItemSorterBlock extends BlockWithEntity {

    // -----------------------------------------------------------------
    // 1.0.32 BlockState properties
    // -----------------------------------------------------------------

    /**
     * Per-face mode property. One of these per face (6 total).
     * The face name in the property key matches the Direction
     * id (up, down, north, south, east, west) for clean debug
     * / F3 output.
     */
    public static final EnumProperty<ItemSorterLogic.FaceMode> MODE_UP =
            EnumProperty.of("mode_up", ItemSorterLogic.FaceMode.class);
    public static final EnumProperty<ItemSorterLogic.FaceMode> MODE_DOWN =
            EnumProperty.of("mode_down", ItemSorterLogic.FaceMode.class);
    public static final EnumProperty<ItemSorterLogic.FaceMode> MODE_NORTH =
            EnumProperty.of("mode_north", ItemSorterLogic.FaceMode.class);
    public static final EnumProperty<ItemSorterLogic.FaceMode> MODE_SOUTH =
            EnumProperty.of("mode_south", ItemSorterLogic.FaceMode.class);
    public static final EnumProperty<ItemSorterLogic.FaceMode> MODE_EAST =
            EnumProperty.of("mode_east", ItemSorterLogic.FaceMode.class);
    public static final EnumProperty<ItemSorterLogic.FaceMode> MODE_WEST =
            EnumProperty.of("mode_west", ItemSorterLogic.FaceMode.class);

    /**
     * Per-face pass-through flag. When on, the face bypasses
     * the filter and routes any item. Default OFF.
     */
    public static final BooleanProperty PASSTHROUGH_UP = BooleanProperty.of("passthrough_up");
    public static final BooleanProperty PASSTHROUGH_DOWN = BooleanProperty.of("passthrough_down");
    public static final BooleanProperty PASSTHROUGH_NORTH = BooleanProperty.of("passthrough_north");
    public static final BooleanProperty PASSTHROUGH_SOUTH = BooleanProperty.of("passthrough_south");
    public static final BooleanProperty PASSTHROUGH_EAST = BooleanProperty.of("passthrough_east");
    public static final BooleanProperty PASSTHROUGH_WEST = BooleanProperty.of("passthrough_west");

    /**
     * "FILTERED" state property — visual indicator. True when
     * the filter slot has an item in it. Unchanged from 1.0.30.
     */
    public static final BooleanProperty FILTERED = BooleanProperty.of("filtered");

    /**
     * Convenience: map a {@link Direction} to its corresponding
     * mode and pass-through property. Used by the BE, the
     * screen handler, and the GUI.
     */
    public static EnumProperty<ItemSorterLogic.FaceMode> modePropertyFor(Direction face) {
        return switch (face) {
            case UP -> MODE_UP;
            case DOWN -> MODE_DOWN;
            case NORTH -> MODE_NORTH;
            case SOUTH -> MODE_SOUTH;
            case EAST -> MODE_EAST;
            case WEST -> MODE_WEST;
        };
    }

    public static BooleanProperty passThroughPropertyFor(Direction face) {
        return switch (face) {
            case UP -> PASSTHROUGH_UP;
            case DOWN -> PASSTHROUGH_DOWN;
            case NORTH -> PASSTHROUGH_NORTH;
            case SOUTH -> PASSTHROUGH_SOUTH;
            case EAST -> PASSTHROUGH_EAST;
            case WEST -> PASSTHROUGH_WEST;
        };
    }

    public ItemSorterBlock(AbstractBlock.Settings settings) {
        super(settings);
        setDefaultState(getDefaultState()
                .with(MODE_UP, ItemSorterLogic.FaceMode.DISABLED)
                .with(MODE_DOWN, ItemSorterLogic.FaceMode.DISABLED)
                .with(MODE_NORTH, ItemSorterLogic.FaceMode.DISABLED)
                .with(MODE_SOUTH, ItemSorterLogic.FaceMode.DISABLED)
                .with(MODE_EAST, ItemSorterLogic.FaceMode.DISABLED)
                .with(MODE_WEST, ItemSorterLogic.FaceMode.DISABLED)
                .with(PASSTHROUGH_UP, false)
                .with(PASSTHROUGH_DOWN, false)
                .with(PASSTHROUGH_NORTH, false)
                .with(PASSTHROUGH_SOUTH, false)
                .with(PASSTHROUGH_EAST, false)
                .with(PASSTHROUGH_WEST, false)
                .with(FILTERED, false));
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return MapCodec.unit(this);   // unused for modded blocks
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(
                MODE_UP, MODE_DOWN, MODE_NORTH, MODE_SOUTH, MODE_EAST, MODE_WEST,
                PASSTHROUGH_UP, PASSTHROUGH_DOWN,
                PASSTHROUGH_NORTH, PASSTHROUGH_SOUTH,
                PASSTHROUGH_EAST, PASSTHROUGH_WEST,
                FILTERED);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        return this.getDefaultState();
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new ItemSorterBlockEntity(pos, state);
    }

    /**
     * Per-tick ticker (1.0.32). Drains the buffer to
     * adjacent OUTPUT-face inventories once per game tick.
     * Vanilla hoppers do the same thing internally; we're
     * just adapting it for the sorter's per-face config.
     */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            World world, BlockState state,
            BlockEntityType<T> type) {
        if (world.isClient()) return null;
        if (type != ItemSorterBootstrap.BLOCK_ENTITY_TYPE) return null;
        return (world1, pos, state1, be) -> {
            if (be instanceof ItemSorterBlockEntity sorter) {
                sorter.tickPush(world1, pos, state1);
            }
        };
    }

    @Override
    protected net.minecraft.screen.NamedScreenHandlerFactory createScreenHandlerFactory(
            BlockState state, World world, BlockPos pos) {
        // 1.0.32 fix: the BE itself implements
        // ExtendedScreenHandlerFactory<BlockPos>, so we just
        // return the BE. The vanilla openHandledScreen call
        // reads getScreenOpeningData() to get the BlockPos,
        // sends it to the client, and the client's screen
        // handler is built with the BlockPos as a 3rd arg.
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof net.minecraft.screen.NamedScreenHandlerFactory factory) {
            return factory;
        }
        return null;
    }

    /**
     * Handle right-click with an item in hand. This is the
     * ONLY onXxx override on this block (we do NOT override
     * {@code onUse}). The single-override pattern prevents the
     * engine's fallback path from double-firing (which would
     * open the GUI AND trigger a shift-click pickup that drains
     * the filter).
     */
    @Override
    protected ActionResult onUseWithItem(ItemStack stack, BlockState state,
                                          World world, BlockPos pos,
                                          PlayerEntity player, Hand hand,
                                          BlockHitResult hit) {
        if (world.isClient()) return ActionResult.SUCCESS;
        // Sneak: always open the GUI, regardless of item.
        if (player.isSneaking()) {
            player.openHandledScreen(createScreenHandlerFactory(
                    state, world, pos));
            return ActionResult.SUCCESS;
        }
        // Non-sneak + item in hand: set the filter directly.
        if (!stack.isEmpty()) {
            BlockEntity be = world.getBlockEntity(pos);
            if (!(be instanceof ItemSorterBlockEntity sorter)) {
                return ActionResult.PASS;
            }
            ItemStack current = sorter.getStack(
                    ItemSorterLogic.FILTER_SLOT_INDEX);
            if (!current.isEmpty()) {
                // Eject the old filter into the world so we
                // don't lose it when the player places a new
                // filter item.
                ItemEntity drop = new ItemEntity(
                        world, pos.getX() + 0.5,
                        pos.getY() + 1.0, pos.getZ() + 0.5,
                        current.copy());
                world.spawnEntity(drop);
            }
            sorter.setStack(ItemSorterLogic.FILTER_SLOT_INDEX,
                    stack.copy());
            world.setBlockState(pos, state.with(FILTERED, true));
            world.playSound(null, pos,
                    SoundEvents.ENTITY_ITEM_PICKUP,
                    SoundCategory.BLOCKS, 0.7f, 1.0f);
            HermesMod.LOGGER.info("[ItemSorter] filter set to {} at {}",
                    stack.getItem().toString(), pos.toShortString());
            // Consume the item from the player's hand.
            player.setStackInHand(hand, ItemStack.EMPTY);
            return ActionResult.SUCCESS;
        }
        // Non-sneak + empty hand: open the GUI.
        player.openHandledScreen(createScreenHandlerFactory(
                state, world, pos));
        return ActionResult.SUCCESS;
    }

    // ----- Redstone / comparator output -----

    @Override
    protected boolean emitsRedstonePower(BlockState state) {
        return true;
    }

    @Override
    protected int getComparatorOutput(BlockState state, World world, BlockPos pos) {
        BlockEntity be = world.getBlockEntity(pos);
        if (!(be instanceof ItemSorterBlockEntity sorter)) return 0;
        // 0 = empty buffer. 15 = full buffer (5 slots × 64).
        int total = sorter.getTotalBufferCount();
        if (total <= 0) return 0;
        if (total >= ItemSorterLogic.BUFFER_SIZE
                * ItemSorterLogic.BUFFER_MAX_STACK) return 15;
        return Math.max(1, (int) Math.round(
                15.0 * total
                / (ItemSorterLogic.BUFFER_SIZE * ItemSorterLogic.BUFFER_MAX_STACK)));
    }

    // ----- Drop self when broken -----

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos,
                                   BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock())) {
            ItemEntity drop = new ItemEntity(
                    world, pos.getX() + 0.5,
                    pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(ItemSorterBootstrap.ITEM));
            world.spawnEntity(drop);
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof ItemSorterBlockEntity sorter) {
                for (int i = 0; i < sorter.size(); i++) {
                    ItemStack s = sorter.getStack(i);
                    if (!s.isEmpty()) {
                        ItemEntity itemDrop = new ItemEntity(
                                world, pos.getX() + 0.5,
                                pos.getY() + 0.5, pos.getZ() + 0.5,
                                s.copy());
                        world.spawnEntity(itemDrop);
                    }
                }
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
