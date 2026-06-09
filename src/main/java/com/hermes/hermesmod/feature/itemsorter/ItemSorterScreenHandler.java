package com.hermes.hermesmod.feature.itemsorter;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * The GUI for the <b>Item Sorter</b> block (1.0.32).
 *
 * <h2>Layout (1.0.32)</h2>
 *
 * <pre>
 *   y=8   . F . . . . . . . .    ← filter slot (x=80)
 *   y=26  [B B B B B ]            ← 5 buffer slots (x=8..88)
 *   y=50  [DOWN:INPUT ] [PT:OFF]   ← 6 face rows
 *   y=70  [NORTH:DIS  ] [PT:OFF]
 *   y=90  [EAST:DIS   ] [PT:OFF]
 *   y=110 [SOUTH:DIS  ] [PT:OFF]
 *   y=130 [UP:DIS     ] [PT:OFF]
 *   y=150 [WEST:DIS   ] [PT:OFF]
 *   y=180 [P P P P P P P P P]      ← player inventory row 1
 *   y=198 [P P P P P P P P P]
 *   y=216 [P P P P P P P P P]
 *   y=234 [H H H H H H H H H]      ← player hotbar
 * </pre>
 *
 * <p>Each face has 2 buttons: a "mode" button (cycles
 * DISABLED → INPUT → OUTPUT → DISABLED) and a "pass-through"
 * button (toggles on/off). All button clicks are sent to the
 * server via {@link ItemSorterUpdateFacePayload}; the server
 * mutates the BlockState and the change syncs back to all
 * clients.
 *
 * <h2>Why the buttons send packets instead of mutating state</h2>
 *
 * <p>Pre-1.0.32, the buttons called the BE's setter directly.
 * On the client, the setter's {@code world.setBlockState(...)}
 * was guarded by {@code !world.isClient()}, so the call was
 * a no-op and the BlockState never changed. The local copy
 * in the BE mirror was updated but lost on GUI close / chunk
 * reload.
 *
 * <p>1.0.32 fix: send a server-bound packet. The server
 * mutates the BlockState authoritatively. All clients
 * (including the one that clicked) receive the chunk update
 * with the new BlockState. Toggle state persists.
 *
 * <h2>How the BlockPos reaches the client (1.0.32 fix #2)</h2>
 *
 * <p>The block's screen handler type is an
 * {@code ExtendedScreenHandlerType<ItemSorterScreenHandler, BlockPos>}.
 * The server's BE implements {@code ExtendedScreenHandlerFactory<BlockPos>}
 * and {@code getScreenOpeningData} returns its own position.
 * The client receives the BlockPos as the 3rd arg of the
 * factory. So on the client, the screen handler has the
 * BlockPos even though there's no live BE — and the GUI
 * buttons can build C2S face-update payloads.
 *
 * <p>Pre-this-fix, the client-side screen handler was built
 * with a {@code SimpleInventory} placeholder and a null
 * sorterPos. {@code buildFaceUpdatePayload(face, action)}
 * returned null, the screen's button click sent nothing, and
 * every button was a silent no-op.
 */
public class ItemSorterScreenHandler extends ScreenHandler {

    public static final net.minecraft.screen.ScreenHandlerType<ItemSorterScreenHandler>
            ITEM_SORTER_SCREEN_HANDLER_TYPE = ItemSorterBootstrap.SCREEN_HANDLER_TYPE;

    /** The sorter's internal inventory (1 filter + 5 buffer slots). */
    private final Inventory inventory;

    /**
     * Reference to the live BlockEntity, or null when the
     * ScreenHandler is built in a context that doesn't have
     * a BE (the client-side ExtendedScreenHandlerType path).
     */
    private final ItemSorterBlockEntity sorterBE;

    /**
     * The position of the sorter block. Always non-null after
     * construction (the 3-arg factory guarantees this). Used
     * by the GUI buttons to build C2S face-update payloads.
     */
    private final BlockPos sorterPos;

    private static final int PLAYER_INVENTORY_Y = 170;

    /**
     * The factory registered with
     * {@code ExtendedScreenHandlerType<ItemSorterScreenHandler, BlockPos>}.
     * Called on BOTH server and client.
     *
     * <p>On the server, the data (BlockPos) is the BE's own
     * position; the BE is at that position; we use the BE.
     *
     * <p>On the client, there's no BE at the position (the
     * client doesn't have direct access to other chunks'
     * BEs in vanilla). We use a {@link SimpleInventory}
     * placeholder. The vanilla slot-sync machinery then
     * fills the placeholder from the server's real state.
     * The BlockPos is preserved so GUI buttons can build
     * C2S payloads.
     */
    public ItemSorterScreenHandler(int syncId, PlayerInventory playerInv,
                                   BlockPos data) {
        super(ItemSorterBootstrap.SCREEN_HANDLER_TYPE, syncId);
        this.sorterPos = data;
        if (playerInv.player != null && playerInv.player.getWorld() != null) {
            net.minecraft.block.entity.BlockEntity be =
                    playerInv.player.getWorld().getBlockEntity(data);
            if (be instanceof ItemSorterBlockEntity sorter) {
                this.sorterBE = sorter;
                this.inventory = sorter;
                checkSize(sorter, ItemSorterLogic.TOTAL_INTERNAL_SLOTS);
                sorter.onOpen(playerInv.player);
                addSorterSlots(sorter);
                addPlayerSlots(playerInv);
                return;
            }
        }
        // Client-side path: BE is null. Use a SimpleInventory
        // placeholder. sorterPos is set, so the GUI buttons
        // can still build C2S face-update payloads.
        this.sorterBE = null;
        SimpleInventory placeholder = new SimpleInventory(
                ItemSorterLogic.TOTAL_INTERNAL_SLOTS);
        this.inventory = placeholder;
        checkSize(placeholder, ItemSorterLogic.TOTAL_INTERNAL_SLOTS);
        placeholder.onOpen(playerInv.player);
        addSorterSlots(placeholder);
        addPlayerSlots(playerInv);
    }

    /**
     * Server-side convenience constructor (no data arg). The
     * BE's own position is used as the data. Used by the BE's
     * createMenu and by tests.
     */
    public ItemSorterScreenHandler(int syncId, PlayerInventory playerInv,
                                   ItemSorterBlockEntity sorter) {
        // The 3-arg ctor looks up the BE at the data position
        // via playerInv.player.getWorld(). On the server, the
        // BE's chunk is loaded and the lookup succeeds — so
        // this convenience ctor just delegates.
        this(syncId, playerInv, sorter != null ? sorter.getPos() : null);
    }

    /**
     * Internal: add the sorter's filter + buffer slots. Called
     * once per construction, before the player inventory slots.
     */
    private void addSorterSlots(Inventory inv) {
        // Filter slot at (x=80, y=8) — top-center.
        addSlot(new Slot(inv, ItemSorterLogic.FILTER_SLOT_INDEX, 80, 8));
        // 5 buffer slots at (x=8, 26, 44, 62, 80; y=26) — under
        // the filter.
        for (int i = 0; i < ItemSorterLogic.BUFFER_SIZE; i++) {
            addSlot(new Slot(inv,
                    ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i,
                    8 + i * 18, 26));
        }
    }

    /**
     * Internal: add the player inventory + hotbar slots.
     * Called once per construction, after addSorterSlots.
     */
    private void addPlayerSlots(PlayerInventory playerInv) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv,
                        col + row * 9 + 9,
                        8 + col * 18,
                        PLAYER_INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col,
                    8 + col * 18, PLAYER_INVENTORY_Y + 54));
        }
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return this.inventory.canPlayerUse(player);
    }

    /**
     * Shift-click transfer. Same semantics as the 1.0.30
     * version: filter slot is the player's slot; buffer slots
     * are transport slots. Shift-click from player → filter
     * first, then buffer.
     */
    @Override
    public ItemStack quickMove(PlayerEntity player, int invSlot) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(invSlot);
        if (slot != null && slot.hasStack()) {
            ItemStack stackInSlot = slot.getStack();
            result = stackInSlot.copy();
            if (invSlot < ItemSorterLogic.TOTAL_INTERNAL_SLOTS) {
                // Sorter slot → player inventory.
                if (!this.insertItem(stackInSlot,
                        ItemSorterLogic.TOTAL_INTERNAL_SLOTS,
                        this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Player inventory → sorter. Prefer the filter
                // slot first; the buffer slots are reachable
                // if the filter is full.
                if (!this.insertItem(stackInSlot,
                        ItemSorterLogic.FILTER_SLOT_INDEX,
                        ItemSorterLogic.FILTER_SLOT_INDEX + 1, false)) {
                    // Find a non-full buffer slot.
                    for (int i = 0; i < ItemSorterLogic.BUFFER_SIZE; i++) {
                        if (!this.insertItem(stackInSlot,
                                ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i,
                                ItemSorterLogic.BUFFER_FIRST_SLOT_INDEX + i + 1, false)) {
                            return ItemStack.EMPTY;
                        }
                    }
                }
            }
            if (stackInSlot.isEmpty()) {
                slot.setStack(ItemStack.EMPTY);
            } else {
                slot.markDirty();
            }
        }
        return result;
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        this.inventory.onClose(player);
    }

    // -----------------------------------------------------------------
    // 1.0.32: face-update accessors and packet sender
    // -----------------------------------------------------------------

    /** Get the BlockState at the sorter's position (server-side). */
    public BlockState getSorterState() {
        if (sorterBE != null) return sorterBE.getCachedState();
        return null;
    }

    /**
     * The position of the sorter block. Always non-null after
     * construction. The client-side screen reads this to build
     * an {@link ItemSorterUpdateFacePayload} via
     * {@link #buildFaceUpdatePayload(Direction, int)} and
     * sends it via the client-only
     * {@code ClientPlayNetworking.send(...)} call.
     */
    public BlockPos getSorterPos() {
        return sorterPos;
    }

    /**
     * Build the face-update payload on the client. The client
     * screen is responsible for sending it (the send API is
     * client-only and can't be called from the common
     * ScreenHandler). action=0 → cycle face mode, action=1 →
     * toggle pass-through.
     */
    public ItemSorterUpdateFacePayload buildFaceUpdatePayload(Direction face, int action) {
        if (sorterPos == null) return null;
        if (face == null) return null;
        return new ItemSorterUpdateFacePayload(
                sorterPos, face.ordinal(), action);
    }

    /**
     * Test seam: build a screen handler with a SimpleInventory
     * (no block entity needed). Used by the unit tests.
     */
    public static ItemSorterScreenHandler forTesting(
            int syncId, PlayerInventory playerInv) {
        // Tests use a 0,0,0 position; the test only checks
        // slot wiring, not the BlockPos-based payload path.
        return new ItemSorterScreenHandler(
                syncId, playerInv, new BlockPos(0, 0, 0));
    }
}
