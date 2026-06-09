package com.hermes.hermesmod.feature.itemsorter;

import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.Direction;

import java.util.List;

/**
 * Pure-logic helpers for the <b>Item Sorter</b> feature (1.0.32).
 *
 * <p>The Item Sorter is a per-side-configurable item filter.
 * Each of the 6 faces (UP, DOWN, N, S, E, W) is independently
 * set to one of three modes:
 *
 * <ul>
 *   <li><b>DISABLED</b> — no items cross this face at all.
 *   <li><b>INPUT</b> — accept items pushed INTO the sorter
 *       from this face (from a hopper, dropper, minecart, etc.).
 *   <li><b>OUTPUT</b> — push items OUT of the sorter through
 *       this face (to a hopper, dropper, minecart, etc.).
 * </ul>
 *
 * <p>Each face also has a <b>pass-through</b> flag. When the
 * flag is OFF, the face checks the filter (default mode: only
 * the filter item is routed). When the flag is ON, the face
 * ignores the filter and routes any item.
 *
 * <h2>Default placement</h2>
 *
 * <p>A freshly placed sorter has all 6 faces set to DISABLED —
 * the player must configure at least one INPUT and one OUTPUT
 * to route items. This is the safe default: a passive block
 * that does nothing until configured.
 *
 * <h2>Buffer design</h2>
 *
 * <p>Internal storage is a 5-slot buffer (matching vanilla
 * hopper capacity). This is needed because with multiple input
 * faces active, items can arrive in bursts and need somewhere
 * to sit while a single OUTPUT face drains them. The 1.0.30/31
 * design had a 1-slot buffer; we expand it to 5 here.
 *
 * <h2>Match semantics</h2>
 *
 * <p>Two items match if they have the same
 * {@link Identifier} (registry id). This matches the vanilla
 * comparator / hopper behavior — the sorter does not consider
 * NBT, damage, enchantments, or components.
 *
 * <h2>Why pure functions on {@code Identifier}?</h2>
 *
 * <p>The match function needs to be unit-testable without a
 * live Minecraft registry (which can't be bootstrapped in a
 * plain JUnit runner). {@code Identifier} is a plain value
 * type — two strings compared for equality — so tests can
 * pass {@code Identifier.ofVanilla("diamond")} as a stub
 * without instantiating any Minecraft registry. The
 * production code, which DOES have a live registry, calls
 * the same function with real {@code Identifier}s derived
 * from {@code ItemStack}s.
 */
public final class ItemSorterLogic {

    /** Number of filter slots in the GUI. Single-filter design. */
    public static final int FILTER_SIZE = 1;

    /**
     * Number of internal buffer slots. 5 matches vanilla hopper
     * capacity, which is the right size for "5 input faces can
     * deliver simultaneously, and the single output face drains
     * one stack per tick".
     */
    public static final int BUFFER_SIZE = 5;

    /** Maximum stack size for each buffer slot. 64 = a full stack. */
    public static final int BUFFER_MAX_STACK = 64;

    /** Index of the filter slot in the SidedInventory's slot array. */
    public static final int FILTER_SLOT_INDEX = 0;

    /** First index of the buffer slots in the SidedInventory's slot array. */
    public static final int BUFFER_FIRST_SLOT_INDEX = 1;

    /**
     * Total number of internal slots (1 filter + 5 buffer).
     * The SidedInventory implementation also includes the
     * player's hotbar/main inventory, but those live in the
     * player's own inventory object, not here.
     */
    public static final int TOTAL_INTERNAL_SLOTS = FILTER_SIZE + BUFFER_SIZE;

    // -----------------------------------------------------------------
    // Face mode enum (1.0.32)
    // -----------------------------------------------------------------

    /**
     * Per-face mode: disabled, input, or output. Stored as a
     * BlockState property (one per face). The block has 6 of
     * these properties (one per Direction).
     */
    public enum FaceMode implements StringIdentifiable {
        /** No items cross this face. */
        DISABLED("disabled"),
        /** Items can be PUSHED INTO the sorter from this face. */
        INPUT("input"),
        /** Items can be PUSHED OUT of the sorter through this face. */
        OUTPUT("output");

        private final String name;
        FaceMode(String name) { this.name = name; }

        @Override
        public String asString() {
            return name;
        }

        /**
         * Cycle to the next mode in the natural order. Used by
         * the GUI button — clicking cycles DISABLED → INPUT →
         * OUTPUT → DISABLED.
         */
        public FaceMode next() {
            return switch (this) {
                case DISABLED -> INPUT;
                case INPUT -> OUTPUT;
                case OUTPUT -> DISABLED;
            };
        }
    }

    private ItemSorterLogic() {}

    // -----------------------------------------------------------------
    // Match helpers
    // -----------------------------------------------------------------

    /**
     * Do two items match at the registry-id level?
     * <p>Two items match iff they have the SAME
     * {@link Identifier} (same namespace + same path). This is
     * the same match rule the vanilla comparator uses for
     * "is this the same item type".
     * <p>Edge case: {@code null} parameters are treated as
     * "no match" rather than throwing NPE. This is a defensive
     * helper — the SidedInventory contract can pass null in
     * unusual code paths and we don't want a crash.
     */
    public static boolean idsMatch(Identifier filterId, Identifier incomingId) {
        if (filterId == null || incomingId == null) return false;
        return filterId.equals(incomingId);
    }

    /**
     * Convenience: given a filter stack and an incoming stack,
     * do they match? Returns false if either is empty or null.
     * The production caller (the SidedInventory canExtract
     * path) gets the filter and buffer ItemStacks from the BE
     * and asks this helper. We use ItemStack.getItem() which
     * returns the registry item; in the sorter's BE this only
     * runs on the server, so the registry IS bootstrapped.
     */
    public static boolean stacksMatch(ItemStack filterStack, ItemStack incomingStack) {
        if (filterStack == null || filterStack.isEmpty()) return false;
        if (incomingStack == null || incomingStack.isEmpty()) return false;
        return idsMatch(
                net.minecraft.registry.Registries.ITEM.getId(filterStack.getItem()),
                net.minecraft.registry.Registries.ITEM.getId(incomingStack.getItem()));
    }

    // -----------------------------------------------------------------
    // Per-face routing decision (1.0.32)
    // -----------------------------------------------------------------

    /**
     * Should the item be allowed to cross {@code face} in the
     * direction implied by the face mode, given the current
     * filter and the face's pass-through flag?
     *
     * <p>This is the central routing decision. Used by both
     * the input path (a hopper wants to push into the sorter)
     * and the output path (the sorter wants to push to a
     * destination inventory).
     *
     * <p>Decision table:
     * <table>
     *   <tr><th>faceMode</th><th>passThrough</th><th>filter</th><th>item</th><th>result</th></tr>
     *   <tr><td>DISABLED</td><td>—</td><td>—</td><td>—</td><td>BLOCKED</td></tr>
     *   <tr><td>INPUT/OUTPUT</td><td>true</td><td>—</td><td>any</td><td>ALLOW (any item)</td></tr>
     *   <tr><td>INPUT/OUTPUT</td><td>false</td><td>null</td><td>any</td><td>BLOCKED (no filter set)</td></tr>
     *   <tr><td>INPUT/OUTPUT</td><td>false</td><td>set</td><td>match</td><td>ALLOW</td></tr>
     *   <tr><td>INPUT/OUTPUT</td><td>false</td><td>set</td><td>no match</td><td>BLOCKED</td></tr>
     * </table>
     *
     * <p>This is a strict filter: a sorter with no filter and
     * no pass-through blocks EVERYTHING. The user must either
     * set a filter or enable pass-through on the face in
     * question. This is intentional — a passive block should
     * not silently pass items through with no configuration.
     */
    public static boolean shouldRoute(FaceMode faceMode, boolean passThrough,
                                      Identifier filterId, Identifier itemId) {
        if (faceMode == null || faceMode == FaceMode.DISABLED) return false;
        if (itemId == null) return false;      // no item → nothing to route
        if (passThrough) return true;          // face explicitly bypasses filter
        if (filterId == null) return false;    // no filter, no pass-through → block
        return idsMatch(filterId, itemId);
    }

    // -----------------------------------------------------------------
    // Slot exposure helpers
    // -----------------------------------------------------------------

    /**
     * Build the list of slot indices that a hopper (or any
     * vanilla item source) can INSERT into from the given
     * face. The sorter's contract: the face must be an INPUT
     * face (mode == INPUT), and the buffer slots are the only
     * valid destination.
     *
     * <p>Used by {@code SidedInventory.getAvailableSlots} on
     * the input path. Returns an empty list for non-INPUT
     * faces — so a hopper on a DISABLED or OUTPUT face won't
     * try to insert.
     *
     * <p>1.0.32: the 1.0.30 "hopper stays locked" bug is still
     * prevented — the buffer slots are exposed for any face
     * configured as INPUT. But we add the additional gate:
     * the face must be an INPUT face (per the BlockState), not
     * just "any non-DOWN face" as 1.0.30 had.
     */
    public static List<Integer> insertableSlotsFor(FaceMode faceMode) {
        if (faceMode != FaceMode.INPUT) return List.of();
        // All 5 buffer slots are insertable. A hopper will
        // iterate over them and call canInsert per slot;
        // canInsert does the filter and same-type-stack checks.
        return List.of(
                BUFFER_FIRST_SLOT_INDEX,
                BUFFER_FIRST_SLOT_INDEX + 1,
                BUFFER_FIRST_SLOT_INDEX + 2,
                BUFFER_FIRST_SLOT_INDEX + 3,
                BUFFER_FIRST_SLOT_INDEX + 4);
    }

    /**
     * Build the list of slot indices that a hopper (or
     * hopper-minecart) on the given face can EXTRACT from.
     * The sorter's contract: the face must be an OUTPUT face
     * (mode == OUTPUT), and the buffer slots are exposed for
     * extraction only when the slot's current item would be
     * allowed to ROUTE out (filter check + pass-through).
     *
     * <p>Returns an empty list for non-OUTPUT faces. A hopper
     * on a DISABLED or INPUT face that tries to PULL from the
     * sorter gets an empty list.
     *
     * <p>The 1.0.32 design lets a face PULL items even when
     * it's INPUT-mode — wait, no, that's contradictory. A
     * face is either INPUT or OUTPUT, not both. A face set
     * to OUTPUT pulls items out (the adjacent inventory pulls
     * from the sorter); a face set to INPUT accepts pushes
     * (the sorter pulls from the adjacent inventory's
     * SidedInventory view? — no, that's not how vanilla
     * hoppers work). Let me restate:
     *
     * <ul>
     *   <li>INPUT face: a hopper ABOVE/BESIDE the sorter
     *       (on this face) PUSHES items into the sorter. The
     *       sorter exposes the buffer slots in
     *       {@code getAvailableSlots(face)} so the hopper's
     *       transfer loop iterates and calls
     *       {@code canInsert}.
     *   <li>OUTPUT face: a hopper BELOW/BESIDE the sorter (on
     *       this face) PULLS items from the sorter. The sorter
     *       exposes the buffer slots in
     *       {@code getAvailableSlots(face)} for the pull path.
     *   <li>DISABLED face: nothing crosses. {@code getAvailableSlots}
     *       returns empty.
     * </ul>
     *
     * <p>So a face is either INPUT or OUTPUT, and the SAME
     * method ({@code getAvailableSlots}) handles both. The
     * decision is made by the per-face mode. The
     * {@code canInsert}/{@code canExtract} methods then
     * enforce the filter and pass-through rules per-slot.
     */
    public static List<Integer> extractableSlotsFor(
            FaceMode faceMode, Identifier filterId, ItemStack[] bufferSlots,
            boolean passThrough, int slotIndex) {
        if (faceMode != FaceMode.OUTPUT) return List.of();
        if (bufferSlots == null || slotIndex < 0
                || slotIndex >= bufferSlots.length) return List.of();
        ItemStack s = bufferSlots[slotIndex];
        if (s == null || s.isEmpty()) return List.of();
        Identifier itemId = net.minecraft.registry.Registries.ITEM.getId(s.getItem());
        if (!shouldRoute(faceMode, passThrough, filterId, itemId)) return List.of();
        return List.of(slotIndex);
    }

    /**
     * Convenience: filter-aware variant. Returns the list of
     * extractable buffer slot indices for a given OUTPUT face
     * given the current filter, pass-through, and buffer
     * contents. Used by the SidedInventory
     * {@code getAvailableSlots} for OUTPUT faces.
     */
    public static List<Integer> extractableSlotsFor(
            FaceMode faceMode, Identifier filterId, ItemStack[] bufferSlots,
            boolean passThrough) {
        if (faceMode != FaceMode.OUTPUT) return List.of();
        if (bufferSlots == null) return List.of();
        List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < bufferSlots.length; i++) {
            ItemStack s = bufferSlots[i];
            if (s == null || s.isEmpty()) continue;
            Identifier itemId = net.minecraft.registry.Registries.ITEM.getId(s.getItem());
            if (shouldRoute(faceMode, passThrough, filterId, itemId)) {
                out.add(i);
            }
        }
        return out;
    }

    /**
     * First buffer slot that a hopper can insert an item of
     * type {@code incomingId} into, or -1 if none.
     *
     * <p>The "first matching slot" rule is the same as vanilla
     * hopper behavior: prefer to stack with an existing
     * same-type stack (highest count first), then fall back to
     * the first empty slot. This keeps partial stacks together
     * rather than scattering items across multiple slots.
     *
     * <p>This is the pure-logic version of the buffer-slot
     * selection. The BE's {@code canInsert} doesn't need to
     * call this — the vanilla hopper iterates over the slots
     * returned by {@code getAvailableSlots} and calls
     * {@code canInsert} per slot. But this helper is exposed
     * for the active-push ticker in the BE, which uses it to
     * pick which buffer slot to drain into the destination.
     */
    public static int findInsertTarget(Identifier incomingId, ItemStack[] bufferSlots,
                                       int maxStack) {
        if (incomingId == null || bufferSlots == null) return -1;
        int emptySlot = -1;
        for (int i = 0; i < bufferSlots.length; i++) {
            ItemStack s = bufferSlots[i];
            if (s == null || s.isEmpty()) {
                if (emptySlot == -1) emptySlot = i;
                continue;
            }
            Identifier existingId = net.minecraft.registry.Registries.ITEM.getId(s.getItem());
            if (existingId.equals(incomingId) && s.getCount() < maxStack) {
                return i;
            }
        }
        return emptySlot;
    }

    /**
     * First buffer slot containing an item of type
     * {@code targetId}, or -1 if none. Used by the active-push
     * ticker when draining a specific item type.
     */
    public static int findExtractSource(Identifier targetId, ItemStack[] bufferSlots) {
        if (targetId == null || bufferSlots == null) return -1;
        for (int i = 0; i < bufferSlots.length; i++) {
            ItemStack s = bufferSlots[i];
            if (s == null || s.isEmpty()) continue;
            Identifier existingId = net.minecraft.registry.Registries.ITEM.getId(s.getItem());
            if (existingId.equals(targetId)) {
                return i;
            }
        }
        return -1;
    }

    // -----------------------------------------------------------------
    // Convenience: legacy "shouldPass" alias
    // -----------------------------------------------------------------
    //
    // The 1.0.30/1.0.31 sorter exposed `shouldPass` for the
    // extraction decision. We keep the helper for backward
    // compatibility with the test suite and for use in
    // `canExtract` (which is conceptually the same question
    // as "would the OUTPUT path route this item?").
    //
    // `shouldPass(filter, item, allowNoFilter)` is the 1.0.30
    // name; the new `shouldRoute(faceMode, passThrough, filter, item)`
    // is the 1.0.32 generalization. They are NOT identical
    // because the legacy `allowNoFilter` was a single global
    // toggle, whereas 1.0.32 has per-face pass-through. The
    // closest 1.0.30-equivalent in 1.0.32 is: a face with
    // passThrough=allowNoFilter and faceMode=OUTPUT (for
    // extraction) or INPUT (for insertion). The caller must
    // pick the right faceMode.

    /**
     * Legacy alias: does the filter (or pass-through) allow
     * {@code itemId} to pass? Used by tests and by the BE's
     * canExtract path (which assumes an OUTPUT face). The
     * caller is responsible for mapping "allowNoFilter" onto
     * the right face's passThrough flag.
     */
    public static boolean shouldPass(Identifier filterId, Identifier itemId,
                                     boolean allowNoFilter) {
        if (itemId == null) return false;
        if (allowNoFilter) return true;
        if (filterId == null) return false;
        return idsMatch(filterId, itemId);
    }
}
