package com.hermes.hermesmod.feature.itemsorter;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.Direction;

/**
 * BlockEntity for the <b>Item Sorter</b> block (1.0.32).
 *
 * <p>Stores 1 filter slot + 5 buffer slots. The buffer slots
 * are the SidedInventory's "output" side (the sorter pushes
 * matching items out) and the "input" side (a hopper on an
 * INPUT face pushes items in).
 *
 * <h2>Why a 5-slot buffer?</h2>
 *
 * <p>With 5 INPUT faces all potentially active, items can
 * arrive simultaneously. A 1-slot buffer (1.0.30/1.0.31) would
 * bottleneck — only one item can be in-flight at a time. 5
 * slots matches vanilla hopper capacity, which is the right
 * size for "5 inputs feed, 1 output drains, no head-of-line
 * blocking".
 *
 * <h2>Per-face SidedInventory hooks</h2>
 *
 * <p>The sorter's contract:
 * <ul>
 *   <li>{@code getAvailableSlots(face)} — returns the buffer
 *       slots IF the face is configured as INPUT (for an
 *       external pusher to insert) OR as OUTPUT (for an
 *       external puller to extract). Otherwise empty.
 *   <li>{@code canInsert(slot, stack, face)} — INPUT face,
 *       filter check (or pass-through), same-item-stack
 *       check, room-in-stack check.
 *   <li>{@code canExtract(slot, stack, face)} — OUTPUT face,
 *       item-routes-out-of-this-face check.
 * </ul>
 *
 * <h2>Active-push ticker</h2>
 *
 * <p>When the sorter has OUTPUT faces configured, it runs a
 * per-tick push: for each OUTPUT face, find an adjacent
 * inventory and try to move a matching item from the buffer
 * into it. This is the same pattern vanilla HopperBlockEntity
 * uses (its {@code transfer} method).
 *
 * <h2>No per-tick work for INPUT</h2>
 *
 * <p>INPUT is fully driven by adjacent hoppers / droppers /
 * minecarts. The sorter's SidedInventory hooks answer "can I
 * insert?" and the hoper's per-tick work does the actual
 * transfer. This is the same pattern as a vanilla chest or
 * barrel (which have no ticker either; the hopper drives
 * them).
 *
 * <h2>Client sync</h2>
 *
 * <p>The BE syncs the filter + buffer slots to the client via
 * the standard {@link BlockEntityUpdateS2CPacket} mechanism.
 * Face-mode state is in the BlockState, which the client
 * tracks separately.
 */
public class ItemSorterBlockEntity extends BlockEntity
        implements SidedInventory, net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory<net.minecraft.util.math.BlockPos> {

    /**
     * 1 filter slot + 5 buffer slots. Slot indices:
     * <ul>
     *   <li>0 — filter (player's slot, not a transport slot)
     *   <li>1..5 — buffer (transport slots)
     * </ul>
     */
    private final DefaultedList<ItemStack> stacks = DefaultedList.ofSize(
            ItemSorterLogic.TOTAL_INTERNAL_SLOTS, ItemStack.EMPTY);

    public ItemSorterBlockEntity(net.minecraft.util.math.BlockPos pos, BlockState state) {
        super(ItemSorterBootstrap.BLOCK_ENTITY_TYPE, pos, state);
    }

    // -----------------------------------------------------------------
    // Convenience accessors
    // -----------------------------------------------------------------

    /**
     * Return the filter slot's registry {@link Identifier}, or
     * null if the filter slot is empty.
     */
    public Identifier filterId() {
        ItemStack s = stacks.get(ItemSorterLogic.FILTER_SLOT_INDEX);
        if (s.isEmpty()) return null;
        return net.minecraft.registry.Registries.ITEM.getId(s.getItem());
    }

    public ItemStack getFilterStack() {
        return stacks.get(ItemSorterLogic.FILTER_SLOT_INDEX);
    }

    public ItemStack[] getBufferSlots() {
        ItemStack[] out = new ItemStack[ItemSorterLogic.BUFFER_SIZE];
        for (int i = 0; i < ItemSorterLogic.BUFFER_SIZE; i++) {
            out[i] = stacks.get(ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i);
        }
        return out;
    }

    public int getTotalBufferCount() {
        int total = 0;
        for (int i = ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX;
                i < ItemSorterLogic.TOTAL_INTERNAL_SLOTS; i++) {
            total += stacks.get(i).getCount();
        }
        return total;
    }

    // -----------------------------------------------------------------
    // BlockState accessors (per-face mode + pass-through)
    // -----------------------------------------------------------------

    /**
     * Read the {@link ItemSorterLogic.FaceMode} for a given
     * face from the BlockState.
     */
    public ItemSorterLogic.FaceMode getFaceMode(Direction face) {
        return getCachedState().get(ItemSorterBlock.modePropertyFor(face));
    }

    /**
     * Read the pass-through flag for a given face from the
     * BlockState.
     */
    public boolean isPassThrough(Direction face) {
        return getCachedState().get(ItemSorterBlock.passThroughPropertyFor(face));
    }

    // -----------------------------------------------------------------
    // Inventory interface (vanilla Inventory)
    // -----------------------------------------------------------------

    @Override
    public int size() {
        return stacks.size();
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : stacks) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getStack(int slot) {
        if (slot < 0 || slot >= stacks.size()) return ItemStack.EMPTY;
        return stacks.get(slot);
    }

    @Override
    public ItemStack removeStack(int slot, int count) {
        if (slot < 0 || slot >= stacks.size()) return ItemStack.EMPTY;
        ItemStack s = stacks.get(slot);
        if (s.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = s.split(count);
        if (s.isEmpty()) {
            stacks.set(slot, ItemStack.EMPTY);
        }
        markDirty();
        return taken;
    }

    @Override
    public ItemStack removeStack(int slot) {
        if (slot < 0 || slot >= stacks.size()) return ItemStack.EMPTY;
        ItemStack s = stacks.get(slot);
        if (s.isEmpty()) return ItemStack.EMPTY;
        stacks.set(slot, ItemStack.EMPTY);
        markDirty();
        return s;
    }

    @Override
    public void setStack(int slot, ItemStack stack) {
        if (slot < 0 || slot >= stacks.size()) return;
        stacks.set(slot, stack);
        if (!stack.isEmpty() && stack.getCount() > stack.getMaxCount()) {
            stack.setCount(stack.getMaxCount());
        }
        // Keep the FILTERED state property in sync.
        if (slot == ItemSorterLogic.FILTER_SLOT_INDEX && world != null && !world.isClient()) {
            boolean hasFilter = !stack.isEmpty();
            if (getCachedState().get(ItemSorterBlock.FILTERED) != hasFilter) {
                world.setBlockState(pos, getCachedState()
                        .with(ItemSorterBlock.FILTERED, hasFilter));
            }
        }
        markDirty();
    }

    @Override
    public void clear() {
        for (int i = 0; i < stacks.size(); i++) {
            stacks.set(i, ItemStack.EMPTY);
        }
        markDirty();
    }

    @Override
    public boolean canPlayerUse(net.minecraft.entity.player.PlayerEntity player) {
        if (world == null || pos == null) return true;
        return player.squaredDistanceTo(
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < 64;
    }

    // -----------------------------------------------------------------
    // SidedInventory — per-face routing
    // -----------------------------------------------------------------

    /**
     * Which slots can a hopper PULL FROM or PUSH INTO via the
     * given face?
     *
     * <p>1.0.32 design: the face's BlockState mode decides
     * whether the face is INPUT, OUTPUT, or DISABLED. The
     * returned slot list depends on the mode:
     *
     * <ul>
     *   <li>INPUT → returns the 5 buffer slots (so a pusher
     *       iterates and tries to insert).
     *   <li>OUTPUT → returns the buffer slots that contain a
     *       routing item (so a puller iterates and tries to
     *       extract).
     *   <li>DISABLED → empty.
     *   <li>null face → empty (defensive).
     * </ul>
     */
    @Override
    public int[] getAvailableSlots(Direction face) {
        if (face == null) return new int[0];
        ItemSorterLogic.FaceMode mode = getFaceMode(face);
        if (mode == ItemSorterLogic.FaceMode.DISABLED) return new int[0];
        if (mode == ItemSorterLogic.FaceMode.INPUT) {
            // All 5 buffer slots are insertable.
            return new int[]{
                    ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX,
                    ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + 1,
                    ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + 2,
                    ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + 3,
                    ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + 4};
        }
        // OUTPUT: return buffer slots that contain a routing item.
        boolean passThrough = isPassThrough(face);
        Identifier filter = filterId();
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < ItemSorterLogic.BUFFER_SIZE; i++) {
            ItemStack s = stacks.get(ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i);
            if (s.isEmpty()) continue;
            Identifier itemId = net.minecraft.registry.Registries.ITEM.getId(s.getItem());
            if (ItemSorterLogic.shouldRoute(mode, passThrough, filter, itemId)) {
                out.add(ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i);
            }
        }
        int[] result = new int[out.size()];
        for (int i = 0; i < out.size(); i++) result[i] = out.get(i);
        return result;
    }

    /**
     * Can a hopper INSERT {@code stack} into {@code slot} from
     * the given face?
     *
     * <p>1.0.32: the face must be INPUT. The stack must
     * pass the filter (or the face must have pass-through on).
     * The buffer must be empty or hold the same item type, and
     * the resulting count must fit within the buffer max stack.
     */
    @Override
    public boolean canInsert(int slot, ItemStack stack, Direction face) {
        if (face == null) return false;
        if (slot < ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX
                || slot >= ItemSorterLogic.TOTAL_INTERNAL_SLOTS) return false;
        if (stack.isEmpty()) return false;
        ItemSorterLogic.FaceMode mode = getFaceMode(face);
        if (mode != ItemSorterLogic.FaceMode.INPUT) return false;
        // Filter / pass-through check.
        boolean passThrough = isPassThrough(face);
        Identifier filterId = filterId();
        Identifier incomingId = net.minecraft.registry.Registries.ITEM
                .getId(stack.getItem());
        if (!ItemSorterLogic.shouldRoute(mode, passThrough, filterId, incomingId)) {
            return false;
        }
        // Standard "one item type per slot" check: if the
        // buffer already has a DIFFERENT item in this slot,
        // reject. Same-item stacking is allowed up to the
        // buffer max stack.
        ItemStack current = stacks.get(slot);
        if (!current.isEmpty() && !ItemStack.areItemsEqual(current, stack)) {
            return false;
        }
        return current.getCount() + stack.getCount()
                <= ItemSorterLogic.BUFFER_MAX_STACK;
    }

    /**
     * Can a hopper EXTRACT from {@code slot} via the given
     * face?
     *
     * <p>1.0.32: the face must be OUTPUT. The slot's item must
     * "should route" out this face (per
     * {@link ItemSorterLogic#shouldRoute}).
     */
    @Override
    public boolean canExtract(int slot, ItemStack stack, Direction face) {
        if (face == null) return false;
        if (slot < ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX
                || slot >= ItemSorterLogic.TOTAL_INTERNAL_SLOTS) return false;
        if (stack.isEmpty()) return false;
        ItemSorterLogic.FaceMode mode = getFaceMode(face);
        if (mode != ItemSorterLogic.FaceMode.OUTPUT) return false;
        ItemStack current = stacks.get(slot);
        if (current.isEmpty() || !ItemStack.areItemsEqual(current, stack)) {
            return false;
        }
        boolean passThrough = isPassThrough(face);
        Identifier filterId = filterId();
        Identifier itemId = net.minecraft.registry.Registries.ITEM
                .getId(current.getItem());
        return ItemSorterLogic.shouldRoute(mode, passThrough, filterId, itemId);
    }

    // -----------------------------------------------------------------
    // Active-push ticker (1.0.32)
    // -----------------------------------------------------------------
    //
    // Vanilla hoppers PULL items from above and PUSH to below
    // by holding an internal `transfer` loop. Our sorter has
    // multiple possible OUTPUT faces (any face configured as
    // OUTPUT) and no per-tick work to drive the push. So we
    // add a ticker that, once per game tick, tries to move
    // items from the buffer to each adjacent OUTPUT-face
    // inventory.
    //
    // The ticker is registered in ItemSorterBootstrap.

    /**
     * Per-tick active push. Iterates over each Direction,
     * checks if it's an OUTPUT face, finds the adjacent
     * inventory, and tries to move a routing item into it.
     *
     * <p>Returns true if any item was moved (used by the
     * ticker to decide whether to call {@code markDirty}).
     */
    public boolean tickPush(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
                            net.minecraft.block.BlockState state) {
        if (world.isClient()) return false;
        boolean moved = false;
        for (Direction face : Direction.values()) {
            if (getFaceMode(face) != ItemSorterLogic.FaceMode.OUTPUT) continue;
            // The adjacent inventory is on the far side of
            // the face. A hopper below the sorter is on the
            // sorter's DOWN face; the inventory it pulls from
            // is at pos.offset(DOWN).
            net.minecraft.util.math.BlockPos neighborPos = pos.offset(face);
            net.minecraft.block.BlockState neighborState = world.getBlockState(neighborPos);
            // Look up an inventory at the neighbor position.
            // We can use the SidedInventory contract: try
            // SidedInventory first, fall back to Inventory.
            net.minecraft.block.entity.BlockEntity neighborBE =
                    world.getBlockEntity(neighborPos);
            if (!(neighborBE instanceof Inventory neighborInv)) continue;
            // Find a buffer slot with a routing item.
            boolean passThrough = isPassThrough(face);
            Identifier filter = filterId();
            for (int i = 0; i < ItemSorterLogic.BUFFER_SIZE; i++) {
                int slotIndex = ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i;
                ItemStack s = stacks.get(slotIndex);
                if (s.isEmpty()) continue;
                Identifier itemId = net.minecraft.registry.Registries.ITEM.getId(s.getItem());
                if (!ItemSorterLogic.shouldRoute(
                        ItemSorterLogic.FaceMode.OUTPUT, passThrough, filter, itemId)) {
                    continue;
                }
                // Try to move one stack out via vanilla
                // HopperBlockEntity.transfer. This handles
                // the canInsert/insertItem contract on the
                // destination.
                ItemStack moved1 = net.minecraft.block.entity.HopperBlockEntity.transfer(
                        this, neighborInv, s.copy(), face.getOpposite());
                if (moved1.isEmpty()) {
                    // transfer() returns the remainder; an
                    // empty remainder means the full stack
                    // was moved. Update our slot.
                    stacks.set(slotIndex, ItemStack.EMPTY);
                    markDirty();
                    moved = true;
                } else if (moved1.getCount() < s.getCount()) {
                    // Partial move.
                    stacks.set(slotIndex, moved1);
                    markDirty();
                    moved = true;
                }
                // If moved1.getCount() == s.getCount(),
                // nothing moved (destination rejected).
                if (moved) break;   // one push per face per tick
            }
        }
        return moved;
    }

    // -----------------------------------------------------------------
    // NBT persistence
    // -----------------------------------------------------------------

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        Inventories.writeNbt(nbt, stacks, registries);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        Inventories.readNbt(nbt, stacks, registries);
    }

    // -----------------------------------------------------------------
    // Client sync
    // -----------------------------------------------------------------

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }

    // -----------------------------------------------------------------
    // ExtendedScreenHandlerFactory<BlockPos> — pass the sorter's
    // position from the server to the client so the GUI buttons
    // can build C2S face-update payloads. Without this, the
    // client-side screen handler is built with a null
    // sorterPos (the vanilla SimpleInventory fallback) and the
    // payload's BlockPos is null, so the packet is never sent.
    // -----------------------------------------------------------------

    @Override
    public net.minecraft.text.Text getDisplayName() {
        return net.minecraft.text.Text.translatable("block.hermesmod.item_sorter");
    }

    @Override
    public net.minecraft.util.math.BlockPos getScreenOpeningData(
            net.minecraft.server.network.ServerPlayerEntity player) {
        // The data sent to the client via the open-packet.
        // The client uses this to build the C2S face-update
        // payload on button clicks.
        return this.pos;
    }

    @Override
    public net.minecraft.screen.ScreenHandler createMenu(
            int syncId, net.minecraft.entity.player.PlayerInventory playerInv,
            net.minecraft.entity.player.PlayerEntity player) {
        return new ItemSorterScreenHandler(syncId, playerInv, this);
    }
}
