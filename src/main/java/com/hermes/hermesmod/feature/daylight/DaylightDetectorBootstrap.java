package com.hermes.hermesmod.feature.daylight;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

/**
 * Fabric wiring for the <b>Daylight Detector Plus</b> feature.
 *
 * <p>A single block that combines a daylight detector and a redstone
 * lamp. The block reads the sky light at its position; if it's
 * brighter than the configured threshold, the block is "lit" and
 * emits redstone power 15. Right-click cycles the threshold (0-15).
 *
 * <p>Uses a {@link BlockEntityTicker} (the proper 1.20.5+ pattern
 * for per-block-tick work) rather than the older static-LOADED-set
 * pattern, which is fragile and easy to forget to populate.
 */
public final class DaylightDetectorBootstrap {

    public static final Identifier BLOCK_ID =
            Identifier.of(HermesMod.MOD_ID, "daylight_detector_plus");

    public static final RegistryKey<Block> BLOCK_KEY =
            RegistryKey.of(RegistryKeys.BLOCK, BLOCK_ID);

    /** Registry key for the block's in-inventory item form. */
    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, BLOCK_ID);

    /** Darkness threshold (0-15). Block is lit when sky light < threshold
     *  (i.e., the block is a "night light" — it turns on when the sky
     *  gets dark enough to fall below the configured floor). */
    public static final IntProperty THRESHOLD = IntProperty.of("threshold", 0, 15);

    /** Whether the block is currently emitting redstone (sky < threshold). */
    public static final BooleanProperty LIT = BooleanProperty.of("lit");

    public static Block BLOCK;
    public static BlockEntityType<DaylightDetectorBlockEntity> BLOCK_ENTITY_TYPE;

    private DaylightDetectorBootstrap() {}

    public static void register() {
        BLOCK = new DaylightDetectorBlock(AbstractBlock.Settings.create()
                .registryKey(BLOCK_KEY)
                .mapColor(MapColor.STONE_GRAY)
                .strength(0.2f)
                .sounds(BlockSoundGroup.STONE)
                .luminance(state -> state.get(LIT) ? 15 : 0));
        Registry.register(Registries.BLOCK, BLOCK_KEY, BLOCK);

        // BlockEntityType: required so the BlockEntityTicker below
        // has something to type-check against. The BE itself is
        // empty (no NBT) — we keep the work in the ticker lambda.
        BLOCK_ENTITY_TYPE = FabricBlockEntityTypeBuilder.create(
                DaylightDetectorBlockEntity::new, BLOCK).build();
        Registry.register(Registries.BLOCK_ENTITY_TYPE,
                Identifier.of(HermesMod.MOD_ID, "daylight_detector_plus"),
                BLOCK_ENTITY_TYPE);

        // 1.21.4: blocks need an explicit Item registered so they
        // can be /give-n, appear in creative, and be held in hand.
        // The ITEM_MODEL data component points the in-hand icon at
        // the block's model.
        BlockItem blockItem = new BlockItem(BLOCK, new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(DataComponentTypes.ITEM_MODEL,
                        BLOCK_ID.withPath("block/daylight_detector_plus_off")));
        Registry.register(Registries.ITEM, ITEM_KEY, blockItem);
    }

    // ----- Block -----

    /** The actual block. */
    public static class DaylightDetectorBlock extends BlockWithEntity {
        public DaylightDetectorBlock(Settings settings) {
            super(settings);
            setDefaultState(getDefaultState().with(THRESHOLD, 0).with(LIT, false));
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends BlockWithEntity> getCodec() {
            return com.mojang.serialization.MapCodec.unit(this);
        }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            builder.add(THRESHOLD, LIT);
        }

        @Override
        public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
            return new DaylightDetectorBlockEntity(pos, state);
        }

        @Override
        protected net.minecraft.screen.NamedScreenHandlerFactory createScreenHandlerFactory(
                BlockState state, World world, BlockPos pos) {
            return null;   // no GUI
        }

        /**
         * Wire up the per-tick work. Minecraft calls this method
         * automatically; the returned lambda is invoked once per
         * server tick for every loaded block of this type.
         */
        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
                World world, BlockState state, BlockEntityType<T> type) {
            // Only tick on the server side. Client ticks aren't useful
            // here (the LIT state is set by the server and synced).
            if (world.isClient()) return null;
            // Type check: only fire for our specific BE type, not
            // unrelated BEs the engine might pass.
            if (type != BLOCK_ENTITY_TYPE) return null;
            return (w, pos, st, be) -> DaylightDetectorBlockEntity.tick(w, pos, st, be);
        }

        /**
         * Right-click: cycle the threshold.
         *
         * <p>1.0.14+: also send a chat message to the nearest
         * player with the new threshold value, the current sky
         * level, and whether the block is now lit. This is the
         * "I don't know how to test/use it" feedback — the user
         * can now read exactly what the block sees and what it's
         * doing without having to wire a redstone lamp first.
         */
        @Override
        protected ActionResult onUseWithItem(ItemStack stack, BlockState state,
                                              World world, BlockPos pos,
                                              PlayerEntity player, Hand hand,
                                              BlockHitResult hit) {
            if (world.isClient()) return ActionResult.SUCCESS;
            int newThreshold = DaylightDetectorLogic.cycleThreshold(state.get(THRESHOLD));
            world.setBlockState(pos, state.with(THRESHOLD, newThreshold));
            world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON,
                    SoundCategory.BLOCKS, 0.5f, 1.5f);
            // 1.0.14+: chat feedback with the new threshold,
            // current visible sky level, and current LIT state.
            // This is the single biggest UX win for users who
            // don't know how to test the block — they can now see
            // all the relevant state in one message.
            // 1.0.18: read sky light at pos.up() (see tick() for
            // the rationale). The chat feedback now reflects the
            // same value the per-tick handler uses, so the user
            // sees a consistent "sky=N" no matter where they read
            // it (right-click chat vs. per-tick log).
            int rawSky = world.getLightLevel(LightType.SKY, pos.up());
            int ambient = world.getAmbientDarkness();
            int sky = DaylightDetectorLogic.clampSky(rawSky - ambient);
            boolean lit = DaylightDetectorLogic.isLit(sky, newThreshold);
            HermesMod.LOGGER.info("[DaylightDetector] block at " + pos
                    + " threshold: " + state.get(THRESHOLD) + " -> " + newThreshold
                    + " (rawSky=" + rawSky + ", ambient=" + ambient
                    + ", visibleSky=" + sky + ", lit=" + lit + ")");
            if (world instanceof net.minecraft.server.world.ServerWorld sw) {
                net.minecraft.text.Text msg = net.minecraft.text.Text.literal(
                        "§a[DaylightDetector]§r Threshold set to " + newThreshold
                        + " (sky=" + sky + ", lit=" + (lit ? "true" : "false") + ")");
                for (net.minecraft.server.network.ServerPlayerEntity p :
                        sw.getPlayers()) {
                    if (p.squaredDistanceTo(pos.getX(), pos.getY(), pos.getZ()) < 64) {
                        p.sendMessage(msg, false);
                    }
                }
            }
            return ActionResult.SUCCESS;
        }

        @Override
        protected boolean emitsRedstonePower(BlockState state) {
            return state.get(LIT);
        }

        @Override
        protected int getWeakRedstonePower(BlockState state, BlockView world,
                                            BlockPos pos, Direction direction) {
            return DaylightDetectorLogic.redstonePower(state.get(LIT));
        }

        @Override
        protected int getStrongRedstonePower(BlockState state, BlockView world,
                                              BlockPos pos, Direction direction) {
            return DaylightDetectorLogic.redstonePower(state.get(LIT));
        }

        /**
         * Drop the block as an item when broken. Default behavior for
         * BlockWithEntity in 1.20.5+ drops the block with NBT
         * attached; we override to drop a clean stack of the default
         * block item.
         */
        @Override
        protected void onStateReplaced(BlockState state, World world, BlockPos pos,
                                       BlockState newState, boolean moved) {
            if (!state.isOf(newState.getBlock())) {
                ItemStack drop = new ItemStack(BLOCK);
                ItemEntity entity = new ItemEntity(
                        world, pos.getX() + 0.5,
                        pos.getY() + 0.5, pos.getZ() + 0.5, drop);
                world.spawnEntity(entity);
            }
            super.onStateReplaced(state, world, pos, newState, moved);
        }
    }

    // ----- Block Entity -----

    /**
     * Empty BlockEntity — the per-tick work lives in the static
     * {@link #tick} method, called by the ticker registered in
     * {@link DaylightDetectorBlock#getTicker}. We need a BE only
     * so that the engine has something to type-check the ticker
     * against.
     */
    public static class DaylightDetectorBlockEntity extends BlockEntity {
        public DaylightDetectorBlockEntity(BlockPos pos, BlockState state) {
            super(BLOCK_ENTITY_TYPE, pos, state);
        }

        /**
         * Per-tick work. Reads the sky light at the block's position,
         * compares it to the threshold, updates the LIT property if
         * it has changed, and notifies neighbors so redstone dust /
         * repeaters / lamps can react.
         *
         * <p>1.0.14+: uses the vanilla formula
         * {@code visibleSky = getLightLevel(SKY, pos) - getAmbientDarkness()},
         * clamped to [0, 15]. This matches the vanilla
         * DaylightDetectorBlock exactly — without the
         * {@code getAmbientDarkness} subtraction, the block
         * would over-report brightness on thunder nights and
         * miss the sky-darkening that the user expects.
         */
        public static void tick(World world, BlockPos pos, BlockState state,
                                 BlockEntity be) {
            // 1.0.18: read sky light at the AIR BLOCK ABOVE the
            // detector (pos.up()) rather than at pos itself. The
            // detector is an opaque solid block — sky light at the
            // block's own position is 0 (the block itself is the
            // obstruction), so the previous code always saw sky=0
            // and the block never lit up, even in direct sunlight.
            // Reading at pos.up() returns the actual sky light
            // value for the open air directly above the detector,
            // which is what the user expects to trigger the LIT
            // state. Vanilla's daylight detector avoids this
            // problem with a non-opaque model + slab-like geometry
            // that lets sky light propagate to the block's own
            // position; for a simple solid block the cleanest fix
            // is to read one block up.
            int rawSky = world.getLightLevel(LightType.SKY, pos.up());
            int ambient = world.getAmbientDarkness();
            int sky = DaylightDetectorLogic.clampSky(rawSky - ambient);
            int threshold = state.get(THRESHOLD);
            boolean shouldBeLit = DaylightDetectorLogic.isLit(sky, threshold);
            if (state.get(LIT) != shouldBeLit) {
                world.setBlockState(pos, state.with(LIT, shouldBeLit));
                Block block = state.getBlock();
                for (Direction dir : Direction.values()) {
                    world.updateNeighbors(pos.offset(dir), block);
                }
            }
        }
    }
}
