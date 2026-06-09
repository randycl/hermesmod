package com.hermes.hermesmod.feature.wireless;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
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
import net.minecraft.world.World;

/**
 * Fabric wiring for the <b>Wireless Redstone Link</b> feature.
 *
 * <p>Two blocks are placed in the world. One is the transmitter, the
 * other the receiver. The transmitter samples the redstone power at
 * its position; the receiver outputs that same power level, up to
 * {@link WirelessLinkLogic#MAX_RANGE} blocks away.
 *
 * <p>Single block class, mode toggled by right-click.
 */
public final class WirelessLinkBootstrap {

    public static final Identifier BLOCK_ID =
            Identifier.of(HermesMod.MOD_ID, "wireless_link");

    public static final RegistryKey<Block> BLOCK_KEY =
            RegistryKey.of(RegistryKeys.BLOCK, BLOCK_ID);

    /** Registry key for the block's in-inventory item form. */
    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, BLOCK_ID);

    /** True if the block is in transmitter mode. */
    public static final BooleanProperty TRANSMITTER = BooleanProperty.of("transmitter");

    /** Current power level output (0-15). */
    public static final IntProperty POWER = IntProperty.of("power", 0, 15);

    /** True if this receiver has a paired transmitter. */
    public static final BooleanProperty BOUND = BooleanProperty.of("bound");

    /**
     * Channel identity (0-15). 1.0.14+: right-click cycles the
     * channel; auto-bind only matches receivers to transmitters on
     * the same channel. This is how multiple wireless links can
     * coexist in close proximity without cross-binding.
     */
    public static final IntProperty CHANNEL = IntProperty.of("channel", 0, 15);

    public static Block BLOCK;
    public static BlockEntityType<WirelessLinkBlockEntity> BLOCK_ENTITY_TYPE;

    /** All loaded wireless-link block entities. Used for per-tick iteration. */
    private static final java.util.Set<WirelessLinkBlockEntity> LOADED = new java.util.HashSet<>();

    /**
     * All loaded transmitter block positions. Used by the receiver's
     * per-tick auto-bind so the bind is O(transmitters) instead of
     * O(MAX_RANGE^3) = 274,625. Added in the BE constructor, removed
     * in markRemoved.
     */
    private static final java.util.Set<BlockPos> LOADED_TRANSMITTERS = new java.util.HashSet<>();

    private WirelessLinkBootstrap() {}

    static void onLoaded(WirelessLinkBlockEntity be) {
        LOADED.add(be);
        if (be.getCachedState().get(TRANSMITTER)) {
            LOADED_TRANSMITTERS.add(be.getPos());
        }
    }
    static void onUnloaded(WirelessLinkBlockEntity be) {
        LOADED.remove(be);
        LOADED_TRANSMITTERS.remove(be.getPos());
    }

    /**
     * Called when a block's TRANSMITTER state property changes (via
     * right-click toggle). Updates the LOADED_TRANSMITTERS set so the
     * set always reflects the current state of the world.
     */
    static void onModeChanged(WirelessLinkBlockEntity be) {
        if (be.getCachedState().get(TRANSMITTER)) {
            LOADED_TRANSMITTERS.add(be.getPos());
        } else {
            LOADED_TRANSMITTERS.remove(be.getPos());
        }
    }

    public static void register() {
        BLOCK = new WirelessLinkBlock(AbstractBlock.Settings.create()
                .registryKey(BLOCK_KEY)
                .mapColor(MapColor.IRON_GRAY)
                .strength(0.8f)
                .sounds(BlockSoundGroup.STONE)
                .requiresTool()
                .luminance(state -> state.get(POWER)));
        Registry.register(Registries.BLOCK, BLOCK_KEY, BLOCK);

        BLOCK_ENTITY_TYPE = FabricBlockEntityTypeBuilder.create(
                WirelessLinkBlockEntity::new, BLOCK).build();
        Registry.register(Registries.BLOCK_ENTITY_TYPE,
                Identifier.of(HermesMod.MOD_ID, "wireless_link"),
                BLOCK_ENTITY_TYPE);

        // 1.21.4: blocks need an explicit Item registered so they
        // can be /give-n, appear in creative, and be held in hand.
        // The ITEM_MODEL data component points the in-hand icon at
        // the block's model (the items/<id>.json definitions
        // redirect the block model, so a single model serves both).
        BlockItem blockItem = new BlockItem(BLOCK, new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(DataComponentTypes.ITEM_MODEL,
                        BLOCK_ID.withPath("block/wireless_link")));
        Registry.register(Registries.ITEM, ITEM_KEY, blockItem);

        // Drive the per-tick power sampling.
        ServerTickEvents.END_SERVER_TICK.register(WirelessLinkBootstrap::onServerTick);
    }

    private static void onServerTick(net.minecraft.server.MinecraftServer server) {
        // 1.0.23 fix: ConcurrentModificationException on iteration.
        //
        // The previous code did `LOADED.removeIf(...)` then
        // `for (be : LOADED) be.tick()`. The for-each iterator
        // on the HashSet is fail-fast — it records modCount at
        // construction and throws CME if the set is mutated
        // during iteration.
        //
        // `be.tick()` calls `world.setBlockState(...)` which can
        // trigger a cascade: the block at the new state might
        // cause an adjacent block entity to be removed
        // (markRemoved → onUnloaded → LOADED.remove(be)),
        // mutating LOADED mid-iteration. Same thread, same
        // tick, but the iterator sees modCount change and
        // throws CME on the next `nextNode()`.
        //
        // Fix: snapshot the eligible-BEs into a new ArrayList
        // before iterating. The snapshot is the iteration
        // universe; mutations to LOADED during tick() are
        // safe and only affect the next tick's snapshot.
        //
        // Why not ConcurrentHashMap.newKeySet()?  Single-thread
        // snapshotting is simpler, the per-tick allocation is
        // one ArrayList (cheap), and we get deterministic
        // behavior (no silent skipping if a BE is removed
        // mid-iteration).
        java.util.List<WirelessLinkBlockEntity> toTick = new java.util.ArrayList<>(LOADED.size());
        for (WirelessLinkBlockEntity be : LOADED) {
            if (!be.isRemoved() && be.getWorld() != null) {
                toTick.add(be);
            }
        }
        for (WirelessLinkBlockEntity be : toTick) {
            be.tick();
        }
    }

    // ----- Block -----

    /**
     * The actual block. Two modes (transmitter / receiver), one
     * block. Toggle mode with right-click; bind a receiver to a
     * transmitter with sneak+use.
     */
    public static class WirelessLinkBlock extends BlockWithEntity {
        public WirelessLinkBlock(Settings settings) {
            super(settings);
            setDefaultState(getDefaultState()
                    .with(TRANSMITTER, false)
                    .with(POWER, 0)
                    .with(BOUND, false)
                    .with(CHANNEL, 0));
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends BlockWithEntity> getCodec() {
            return com.mojang.serialization.MapCodec.unit(this);   // unused for modded blocks
        }

        @Override
        protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
            builder.add(TRANSMITTER, POWER, BOUND, CHANNEL);
        }

        @Override
        public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
            return new WirelessLinkBlockEntity(pos, state);
        }

        @Override
        protected net.minecraft.screen.NamedScreenHandlerFactory createScreenHandlerFactory(
                BlockState state, World world, BlockPos pos) {
            return null;   // no GUI
        }

        /**
         * Right-click toggles the block between transmitter and
         * receiver modes. Sneak+use is the manual bind (useful for
         * re-binding if the auto-bind picked the wrong partner, or
         * for binding a specific pair across long distances by
         * pre-positioning). In 1.0.12 the design is more
         * forgiving: the auto-bind on the receiver's per-tick
         * already pairs the nearest transmitter, so most of the
         * time the player doesn't need to use sneak+use at all.
         */
        @Override
        protected ActionResult onUseWithItem(ItemStack stack, BlockState state,
                                              World world, BlockPos pos,
                                              PlayerEntity player, Hand hand,
                                              BlockHitResult hit) {
            if (world.isClient()) return ActionResult.SUCCESS;
            // Two independent actions, one per click modifier.
            // The state-transition logic lives in
            // WirelessLinkLogic.applyRightClick so it can be
            // unit-tested without spinning up a Minecraft world.
            //   - Plain right-click  → toggle TRANSMITTER mode
            //                          (receiver ↔ transmitter)
            //   - Sneak + right-click → cycle CHANNEL (0..15, wraps)
            //
            // These are decoupled so the player can independently
            // set the mode and the channel on each block. The
            // 1.0.14 build had both actions on plain right-click,
            // which meant a click always advanced BOTH state
            // properties — the player could never get a transmitter
            // on channel 1 paired with a receiver on channel 1,
            // because every click moved the channel forward on both
            // blocks. (The receiver's per-tick auto-bind then could
            // not find a matching transmitter, so no link formed.)
            //
            // The auto-bind on the receiver's per-tick (see
            // WirelessLinkBlockEntity.tick) handles binding once
            // the two blocks are on the same channel.
            boolean sneaking = player.isSneaking();
            int[] next = WirelessLinkLogic.applyRightClick(
                    state.get(TRANSMITTER), state.get(CHANNEL), sneaking);
            boolean newTransmitter = next[0] != 0;
            int newChannel = next[1];
            if (sneaking) {
                world.setBlockState(pos,
                        state.with(CHANNEL, newChannel)
                                .with(BOUND, false));
                world.playSound(null, pos,
                        SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON,
                        SoundCategory.BLOCKS, 0.5f, 1.5f);
                sendChat(world, pos,
                        "§a[WirelessLink]§r Channel set to " + newChannel
                                + " (" + (newTransmitter
                                        ? "transmitter" : "receiver")
                                + ")");
                HermesMod.LOGGER.info("[WirelessLink] block at " + pos
                        + " channel=" + newChannel);
                return ActionResult.SUCCESS;
            }
            // Plain use: toggle mode only. Channel is preserved.
            world.setBlockState(pos,
                    state.with(TRANSMITTER, newTransmitter)
                            .with(POWER, 0)
                            .with(BOUND, false)
                            .with(CHANNEL, newChannel));
            // Update the LOADED_TRANSMITTERS set so receivers can
            // find this block as a transmitter (or stop looking).
            if (world.getBlockEntity(pos) instanceof WirelessLinkBlockEntity be) {
                WirelessLinkBootstrap.onModeChanged(be);
            }
            world.playSound(null, pos, SoundEvents.BLOCK_STONE_BUTTON_CLICK_ON,
                    SoundCategory.BLOCKS, 0.5f, 1.5f);
            // Chat feedback. The block itself has no channel/mode
            // visual cue (all channel variants share the same
            // texture; the mode flip is visible only as a model
            // swap), so the chat message is what tells the player
            // "I just toggled you to transmitter on channel 3".
            sendChat(world, pos,
                    "§a[WirelessLink]§r Mode set to "
                            + (newTransmitter ? "transmitter" : "receiver")
                            + " (channel " + newChannel + ")");
            HermesMod.LOGGER.info("[WirelessLink] block at " + pos
                    + " toggled to " + (newTransmitter ? "transmitter" : "receiver")
                    + ", channel=" + newChannel);
            return ActionResult.SUCCESS;
        }

        /**
         * Send a chat message to all players within 8 blocks of
         * {@code pos}. Used by the right-click handlers for
         * mode-toggle and channel-cycle feedback. No-op on the
         * client or in non-server worlds.
         */
        private void sendChat(World world, BlockPos pos, String message) {
            if (!(world instanceof net.minecraft.server.world.ServerWorld sw)) {
                return;
            }
            net.minecraft.text.Text msg = net.minecraft.text.Text.literal(message);
            for (net.minecraft.server.network.ServerPlayerEntity p :
                    sw.getPlayers()) {
                if (p.squaredDistanceTo(pos.getX(), pos.getY(), pos.getZ()) < 64) {
                    p.sendMessage(msg, false);
                }
            }
        }

        // Manual-bind helpers (bindReceiverToNearbyTransmitter,
        // bindTransmitterToNearbyReceiver, findNearestTransmitter)
        // removed in 1.0.15: sneak+use now cycles the channel
        // instead. Binding is fully handled by the receiver's
        // per-tick auto-bind in WirelessLinkBlockEntity.tick, which
        // finds the nearest same-channel transmitter and binds to
        // it automatically. The old "force a specific pair" manual
        // bind is no longer reachable.

        @Override
        protected boolean emitsRedstonePower(BlockState state) {
            // 1.0.12 fix: only RECEIVERS emit redstone power.
            // The transmitter is a sensor — it samples its neighbors
            // and stores the result in its POWER state property, but
            // it must NOT emit power back into the network, or the
            // dust/wire between the source and the transmitter would
            // form a feedback loop (transmitter emits → dust re-emits
            // → transmitter reads → stays powered forever after the
            // source turns off). The receiver is the only thing that
            // needs to drive downstream redstone components.
            return !state.get(TRANSMITTER) && state.get(POWER) > 0;
        }

        @Override
        protected int getWeakRedstonePower(BlockState state, BlockView world,
                                            BlockPos pos, Direction direction) {
            // Same fix as above: only receivers emit.
            return state.get(TRANSMITTER) ? 0 : state.get(POWER);
        }

        @Override
        protected int getStrongRedstonePower(BlockState state, BlockView world,
                                              BlockPos pos, Direction direction) {
            return state.get(TRANSMITTER) ? 0 : state.get(POWER);
        }

        /**
         * Drop the block as an item when broken. Default behavior for
         * BlockWithEntity in 1.20.5+ drops the block with NBT
         * attached (as if it carried BlockEntity data); we override
         * to drop a clean stack of the default block item, which is
         * what the user expects when they break one of these blocks.
         */
        @Override
        protected void onStateReplaced(BlockState state, World world, BlockPos pos,
                                       BlockState newState, boolean moved) {
            if (!state.isOf(newState.getBlock())) {
                // Block is being broken (not just changing state).
                // Drop a fresh block item at the position. Use the
                // (World, x, y, z, ItemStack) constructor — the
                // (EntityType, ...) overloads don't exist in 1.21.4.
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
     * Stores the position of the paired transmitter (for receivers)
     * and runs the per-tick power sampling/propagation.
     */
    public static class WirelessLinkBlockEntity extends BlockEntity {
        private BlockPos pairPos = null;   // null = no pair (receiver mode only)

        public WirelessLinkBlockEntity(BlockPos pos, BlockState state) {
            super(BLOCK_ENTITY_TYPE, pos, state);
            // Register in the in-memory tick set. Safe in 1.21.4:
            // BlockEntity ctors don't touch Registries (unlike Item),
            // so this works whenever the world creates us.
            onLoaded(this);
        }

        @Override
        public void markRemoved() {
            super.markRemoved();
            onUnloaded(this);
        }

        public BlockPos getPairPos() { return pairPos; }
        public void setPair(BlockPos p) { this.pairPos = p; markDirty(); }
        public void clearPair() { this.pairPos = null; markDirty(); }

        @Override
        protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            super.writeNbt(nbt, registries);
            if (pairPos != null) {
                nbt.putInt("pairX", pairPos.getX());
                nbt.putInt("pairY", pairPos.getY());
                nbt.putInt("pairZ", pairPos.getZ());
            }
        }

        @Override
        protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
            super.readNbt(nbt, registries);
            if (nbt.contains("pairX")) {
                this.pairPos = new BlockPos(
                        nbt.getInt("pairX"),
                        nbt.getInt("pairY"),
                        nbt.getInt("pairZ"));
            } else {
                this.pairPos = null;
            }
        }

        /**
         * Per-tick work: sample the world, update the block's
         * POWER property if it has changed.
         */
        public void tick() {
            if (world == null || world.isClient()) return;
            BlockState state = getCachedState();
            if (state.get(TRANSMITTER)) {
                tickTransmitter();
            } else {
                tickReceiver();
            }
        }

        private void tickTransmitter() {
            BlockPos pos = getPos();
            int power = 0;
            // For each of the 6 neighbors, read the power IT emits
            // BACK toward us. `getEmittedRedstonePower(nbr, dir)`
            // returns "what does nbr emit in direction dir", so the
            // direction must be the OPPOSITE of (pos -> nbr). If
            // you pass `dir` (toward nbr), the neighbor is asked
            // "what do you emit AWAY from the transmitter?" — which
            // is almost always 0 (levers emit toward the wire, not
            // away from it). This was the #1 reason the transmitter
            // "didn't work" — silently read 0 every tick.
            //
            // 1.0.13: also try world.getReceivedRedstonePower(selfPos)
            // as a fallback. This returns the MAX weak redstone
            // power being delivered to the block from any neighbor.
            // Using this directly is a more robust read than the
            // per-direction scan, but the per-direction form gives
            // us per-direction info if we need it. We use the max
            // of the two as a defensive measure: if either API
            // returns the right answer, we get the right answer.
            int perDirectionMax = 0;
            for (Direction dir : Direction.values()) {
                BlockPos nbr = pos.offset(dir);
                int w = world.getEmittedRedstonePower(nbr, dir.getOpposite());
                if (w > perDirectionMax) perDirectionMax = w;
            }
            int received = world.getReceivedRedstonePower(pos);
            // Use the MAX of the two — the per-direction form
            // might miss some redstone (e.g. dust that points
            // diagonally), the getReceivedRedstonePower form
            // sums across all 6. If they disagree, take the higher
            // value (the actual input the user intends).
            power = Math.max(perDirectionMax, received);
            int clamped = WirelessLinkLogic.clampPower(power);
            BlockState state = getCachedState();
            if (state.get(POWER) != clamped) {
                int oldPower = state.get(POWER);
                world.setBlockState(pos, state.with(POWER, clamped));
                for (Direction dir : Direction.values()) {
                    world.updateNeighbors(pos.offset(dir), getCachedState().getBlock());
                }
                // 1.0.13: log the power transition so the user can
                // see in the server log whether the feedback-loop
                // fix is working. Without this log, a "stays
                // powered" bug is invisible.
                HermesMod.LOGGER.info("[WirelessLink] transmitter at " + pos
                        + " power: " + oldPower + " -> " + clamped
                        + " (perDirectionMax=" + perDirectionMax
                        + ", received=" + received + ")");
            }
        }

        private void tickReceiver() {
            BlockPos pos = getPos();
            int power = 0;
            // If the receiver is unbound, auto-bind to the nearest
            // transmitter in range. This means a player can just
            // place a transmitter, place a receiver anywhere within
            // 32 blocks, and the receiver will pick up the signal
            // automatically — no sneak+use required. The
            // auto-binding is throttled to happen only when the
            // receiver is unbound.
            if (pairPos == null) {
                autoBindToNearestTransmitter(pos);
                // Re-read pairPos after the bind attempt.
                if (pairPos == null) {
                    // Still unbound (no transmitter in range on the
                    // same channel). The POWER stays 0 and we
                    // don't update anything.
                    return;
                }
            }
            int myChannel = getCachedState().get(CHANNEL);
            if (pairPos != null
                    && WirelessLinkLogic.isWithinRange(
                            pos.getX(), pos.getY(), pos.getZ(),
                            pairPos.getX(), pairPos.getY(), pairPos.getZ())) {
                BlockState s = world.getBlockState(pairPos);
                // 1.0.14+: if the bound transmitter is on a
                // different channel (the user changed the channel
                // after the auto-bind), the binding is now stale.
                // Clear it so the next tick's auto-bind finds a
                // matching transmitter (or stays unbound if none
                // is in range on the new channel).
                if (s.isOf(BLOCK) && s.get(TRANSMITTER)
                        && s.get(CHANNEL) == myChannel) {
                    power = s.get(POWER);
                } else {
                    // The paired transmitter is gone (broke,
                    // replaced, chunk unloaded) OR is on a
                    // different channel now. Clear the binding so
                    // the auto-bind above can find a new one next
                    // tick.
                    clearPair();
                    if (world != null) {
                        world.setBlockState(pos,
                                getCachedState().with(BOUND, false));
                    }
                }
            } else {
                // Out of range OR paired transmitter missing.
                // Don't clear pairPos — the player might move the
                // block back into range, or reload the chunk.
            }
            int clamped = WirelessLinkLogic.clampPower(power);
            BlockState state = getCachedState();
            if (state.get(POWER) != clamped) {
                world.setBlockState(pos, state.with(POWER, clamped));
                for (Direction dir : Direction.values()) {
                    world.updateNeighbors(pos.offset(dir), getCachedState().getBlock());
                }
            }
        }

        /**
         * Auto-bind: scan the loaded transmitters in range and
         * bind to the nearest one. Uses the static
         * LOADED_TRANSMITTERS set so the scan is O(transmitters)
         * instead of O(MAX_RANGE^3). The MAX_RANGE check is still
         * per-transmitter (chebyshev distance).
         *
         * <p>1.0.13+: sends a one-time chat message to the nearest
         * player on successful bind, so the user gets unambiguous
         * feedback that the connection was made. Also logs to
         * HermesMod.LOGGER for server log inspection.
         *
         * <p>1.0.14+: filters by CHANNEL. A receiver on channel 3
         * only binds to a transmitter on channel 3, even if a
         * channel 0 transmitter is closer. This is the "tiling"
         * feature — multiple links in close proximity no longer
         * cross-bind.
         */
        private void autoBindToNearestTransmitter(BlockPos pos) {
            if (world == null) return;
            int myChannel = getCachedState().get(CHANNEL);
            BlockPos best = null;
            int bestDist = Integer.MAX_VALUE;
            for (BlockPos tp : LOADED_TRANSMITTERS) {
                // 1.0.14+: skip transmitters on a different channel
                BlockState tps = world.getBlockState(tp);
                if (tps.get(CHANNEL) != myChannel) continue;
                int dx = tp.getX() - pos.getX();
                int dy = tp.getY() - pos.getY();
                int dz = tp.getZ() - pos.getZ();
                int chebyshev = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
                if (chebyshev > WirelessLinkLogic.MAX_RANGE) continue;
                int d = dx*dx + dy*dy + dz*dz;
                if (d < bestDist) {
                    bestDist = d;
                    best = tp;
                }
            }
            if (best != null) {
                setPair(best);
                // Use world.getBlockState() (fresh) rather than
                // getCachedState() (may be stale mid-tick) to read
                // the current BOUND value before deciding to update.
                BlockState here = world.getBlockState(pos);
                if (!here.get(BOUND)) {
                    world.setBlockState(pos, here.with(BOUND, true));
                    // Brief sound so the user notices the auto-bind.
                    world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE,
                            SoundCategory.BLOCKS, 0.3f, 2.0f);
                    // 1.0.13: send a chat message to the nearest
                    // player (within 8 blocks) so they get explicit
                    // feedback that the bind happened.
                    HermesMod.LOGGER.info("[WirelessLink] auto-bound receiver at " + pos
                            + " to transmitter at " + best
                            + " (distance=" + Math.sqrt(bestDist)
                            + ", channel=" + myChannel + ")");
                    if (world instanceof net.minecraft.server.world.ServerWorld sw) {
                        net.minecraft.text.Text msg = net.minecraft.text.Text.literal(
                                "§a[WirelessLink]§r Bound receiver to transmitter at "
                                + best.getX() + "," + best.getY() + "," + best.getZ()
                                + " on channel " + myChannel);
                        for (net.minecraft.server.network.ServerPlayerEntity p :
                                sw.getPlayers()) {
                            if (p.squaredDistanceTo(pos.getX(), pos.getY(), pos.getZ()) < 64) {
                                p.sendMessage(msg, false);
                            }
                        }
                    }
                }
            }
            // No transmitter in range on the same channel —
            // receiver stays unbound. No log (would spam every
            // tick; the lack of green texture tells the user the
            // bind didn't happen).
        }
    }
}
