# HermesMod 1.0.30 — Item Sorter 100% Working

## Scope

Two user-reported bugs in the Item Sorter from 1.0.29:

1. **GUI layout**: the player's inventory slots overlap with the filter
   slots and the two toggle buttons.
2. **Hopper on top is locked**: even with a filter set, items dropped into
   a hopper on top of the sorter never enter the buffer.

Plus a design change requested in the same conversation: the sorter
should accept input from **all sides and the top** (5 faces) and only
output through the **bottom** (DOWN). Drop the configurable FACING
output face and the reject-face routing — the new design is a single
in/out direction (down) with multi-side input.

## Root cause of the hopper-locked bug

`SidedInventory.getAvailableSlots(Direction)` is consulted by vanilla
hoppers on BOTH sides of a transfer:

- **Pull side**: when a hopper BELOW the sorter wants to extract
  items, it calls `getAvailableSlots(Direction.UP)` on the sorter.
- **Push side**: when a hopper ABOVE the sorter wants to PUSH items in,
  it calls `getAvailableSlots(Direction.UP)` on the sorter (the
  direction is `facing.getOpposite()` = UP for a default downward
  hopper).

In the 1.0.29 code, `getAvailableSlots` only returned the buffer slot
for the **pass face** (default DOWN). For UP, the result was always
empty. So:

- Pull from above: not really expected (top is input).
- **Push from above**: the hopper iterates the available-slots list,
  finds it empty, and never tries to insert. Items never enter the
  buffer. The user sees "the hopper stays locked."

The fix: `getAvailableSlots` must return the buffer slot for ANY face
that could receive input (top + 4 horizontal sides) in addition to
the DOWN face for extraction.

## Design changes (1.0.30)

### Pure logic (`ItemSorterLogic`)

- **Drop**: `isPassFace`, `isRejectFace`, `canExtractFromBuffer`, the
  `outputFace` parameter from `extractableSlotsFor`, the 2-arg
  `extractableSlotsFor` legacy overload, `canInsertIntoBuffer`'s
  reliance on `isInputFace`.
- **Keep**: `idsMatch`, `stacksMatch`, `shouldPass`,
  `shouldAutoSetFilter`, `BUFFER_MAX_STACK`, slot index constants.
- **Add**:
  - `isInputFace(face)`: any face EXCEPT DOWN (i.e. UP, NORTH, SOUTH,
    EAST, WEST). All non-DOWN faces are input. This is the 5-side
    input the user asked for.
  - `isOutputFace(face)`: true iff `face == DOWN`. The sorter outputs
    only through the bottom.
  - `canInsertIntoBuffer(face)`: true iff `isInputFace(face)`.
  - `canExtractFromBuffer(face)`: true iff `isOutputFace(face)`.
  - `insertableSlotsFor(face)`: returns `[BUFFER_SLOT_INDEX]` when
    `isInputFace(face)` and the buffer is empty OR the incoming item
    matches the existing one. Otherwise `[]`. (The caller passes the
    buffer item and the incoming item.)
  - `extractableSlotsFor(face, filterId, bufferId, allowNoFilter)`:
    returns `[BUFFER_SLOT_INDEX]` when `isOutputFace(face)` and
    `shouldPass(filterId, bufferId, allowNoFilter)`. Otherwise `[]`.
    (The output direction parameter is no longer needed — there's
    only one output face.)

### Block entity (`ItemSorterBlockEntity`)

- Remove the `outputFace` cached field and the
  `Properties.FACING`-based refresh.
- **Rewrite `getAvailableSlots(face)`**: must return BUFFER_SLOT_INDEX
  for any non-DOWN face (so a hopper pushing from any of the 5
  non-bottom faces iterates and tries `canInsert`), AND for the DOWN
  face when the buffer item should pass (so a hopper below pulls
  matches). Both paths can return [BUFFER]; the caller (hopper) uses
  `canInsert` vs `canExtract` to disambiguate.
- **Rewrite `canInsert(slot, stack, face)`**: allow any non-DOWN face
  (input), and check the empty/same-item/space rules.
- **Rewrite `canExtract(slot, stack, face)`**: allow only DOWN; on
  DOWN, require `shouldPass` (i.e. the item matches the filter, or
  `allowNoFilter` is on and the filter is null).
- Auto-set-filter hook on insert is unchanged: when the buffer is
  empty and the filter is empty and the auto-flag is on, the first
  incoming item becomes the filter.

### Block (`ItemSorterBlock`)

- **Drop** the `FACING` state property, the
  `Properties.FACING` import, the sneak-place output-face logic in
  `getPlacementState`, and the `outputFace` field in
  `refreshFlagsFromState`.
- `appendProperties` now only adds `FILTERED`, `ALLOW_NO_FILTER`,
  `AUTO_FILTER_FROM_BUFFER`.
- `getComparatorOutput` is unchanged (still reads the buffer fill).
- `onUseWithItem` no longer needs the `state.with(FACING, ...)`
  cleanup — just `state.with(FILTERED, true)`.

### Block state JSON

- Already a simple `multipart` (no FACING variants). No change needed.

### GUI

- Filter slot at y=20, buffer slot at y=49 (unchanged).
- Toggle buttons at y=70 and y=94 (each 20px tall + 4px gap = 48px
  total, ending at y=114).
- Player inventory at y=84 (3x9 + 1x9 = 4 rows × 18px = 72px, ending
  at y=156). **This overlaps the buttons.** Bump the background
  height to 200 and shift the player inventory down to y=120 so it
  starts below the buttons (y=114) and ends at y=192. The
  `playerInventoryTitleY` adjusts accordingly
  (backgroundHeight − 94 = 200 − 94 = 106).

### Tests (`ItemSorterLogicTest`)

- Update existing tests that referenced the old `outputFace`
  parameter.
- Add tests for the new semantics:
  - `isInputFace` returns true for UP/N/S/E/W, false for DOWN.
  - `isOutputFace` returns true only for DOWN.
  - `extractableSlotsFor(DOWN, ...)` returns BUFFER for matches and
    empty list for non-matches (the new single-output path).
  - `insertableSlotsFor(NON_DOWN)` returns BUFFER.
  - `insertableSlotsFor(DOWN)` returns empty list (DOWN is output, not
    input).
- Add an integration-style test that pins the per-face identity
  (the bug we just fixed): the buffer should be exposed via
  `getAvailableSlots` for UP, NORTH, SOUTH, EAST, WEST, AND DOWN
  (when the item matches).

### Version bump

- `gradle.properties`: `mod_version=1.0.30`
- `HermesMod.java`: `public static final String VERSION = "1.0.30";`
- `HermesModClient.java`: same as above.
- `ItemSorterBlock.java` doc comment: 1.0.30 note explaining the
  hopper-input fix and the new input/output design.

## Pitfalls

- **Don't keep the FACING property around for "future expansion."**
  It's actively confusing — the in-game behavior is single-output
  (DOWN), and a stale FACING reference will mislead a future
  maintainer. Drop it cleanly.
- **Don't re-introduce the per-face `getReceivedRedstonePower` trap
  from pitfall 26 of the block-entity-bugs skill.** This is a
  SidedInventory path, not a redstone path; the per-face identity
  comes from the `Direction` parameter the vanilla machinery passes.
- **Be careful with the `getAvailableSlots` overload.** The current
  `getAvailableSlots(face)` is the 1-arg SidedInventory method
  (vanilla contract). Don't add a second overload that shadows it.
  Build the return value based on the face.
- **Don't drop the auto-set-filter hook in `setStack`.** It's
  unrelated to the input/output redesign but still useful (the user
  might toggle it on to define the filter from the first item).
- **GUI background height: don't guess — recompute.** The hopper
  texture is 256x256 in the atlas, so drawing a 200px tall background
  region is fine. `BACKGROUND_HEIGHT = 200` is the right value.
  `playerInventoryTitleY = 200 − 94 = 106`. Filter slot stays at
  y=20, buffer slot at y=49, buttons at y=70 / y=94, player
  inventory at y=120. The hopper background's actual sprite is only
  133px tall — the bottom strip is blank from the source texture,
  but vanilla HopperScreen extends the background past the sprite
  to fit the player inventory anyway, and the texture sampler
  fills the empty area with the last-pixel repeat (in vanilla the
  texture sampler returns transparent for out-of-range UVs in the
  DrawContext draw — actually, vanilla HopperScreen uses
  BACKGROUND_HEIGHT=133, and the player inventory is BELOW the
  sprite. We just need to make sure we're inside the texture
  bounds; the extra 67px is untextured and the GUI looks slightly
  off. Use a different approach: use a slightly larger background
  size and just leave the player inventory BELOW the texture
  sprite, like vanilla HopperScreen does, BUT shift everything
  down to clear the buttons.

  Actually the cleanest solution: place the filter and buffer slots
  at the very TOP, then a label / button row, then the player
  inventory. Increase `BACKGROUND_HEIGHT` so the player inventory
  ends BELOW the sprite. The standard pattern in vanilla is to
  draw the sprite starting at y=0 and place slots below it. The
  sprite is 133px tall, so the player inventory starts at y=133+ (a
  bit of margin) and the BACKGROUND_HEIGHT = 133 + 4 + 58 = ~195.
  The hopper background sprite in vanilla ends around y=133 with
  the player inventory at y=84+58=142 (for the hotbar), so the
  standard 166px height actually has the sprite drawn from y=0 to
  y=133 and the player inventory at y=84 INSIDE the sprite's drawn
  region. So increasing BACKGROUND_HEIGHT alone (without shifting
  the player inventory) makes the sprite stretch — the slots just
  render in their original position relative to the top of the
  background, and the BACKGROUND_HEIGHT variable only affects
  `playerInventoryTitleY` and the centered positioning.
  **What we actually need to do**: shift the player inventory DOWN
  (y=84 → y=120, so it starts below the buttons which end at y=114)
  and increase BACKGROUND_HEIGHT to 200 so the hotbar at y=178 is
  inside the background region.

- **Blockstate JSON's `multipart` doesn't list state variants** so
  no migration is needed when removing FACING.

## Files to touch

- `src/main/java/.../feature/itemsorter/ItemSorterLogic.java`
- `src/main/java/.../feature/itemsorter/ItemSorterBlock.java`
- `src/main/java/.../feature/itemsorter/ItemSorterBlockEntity.java`
- `src/main/java/.../feature/itemsorter/ItemSorterScreen.java`
- `src/test/java/.../feature/itemsorter/ItemSorterLogicTest.java`
- `gradle.properties` — version
- `src/main/java/.../HermesMod.java` — version
- `src/main/java/.../client/HermesModClient.java` — version (log line)

## Verification

- `./gradlew test` — all green, including the new tests for
  per-face identity and the input/output face split.
- `./gradlew build` — exit 0, produces
  `build/libs/hermesmod-1.0.30.jar` (not 1.0.29).
- `cat fabric.mod.json` from the jar — `version` is `1.0.30`.
- In-game test (post-build, the user runs): place a hopper on top of
  the sorter, set a diamond filter, drop a stack of mixed
  dirt+diamonds into the hopper. The hopper should drain. Only
  diamonds should appear in the hopper below the sorter. Dirt stays
  in the sorter's buffer (or rejects via... no wait, with the new
  design dirt is held in the buffer until a matching extraction
  hopper below it is empty, then it sits. The user can place a
  separate "reject hopper" in a different setup if they want; for
  1.0.30 we accept that non-matches stay in the buffer).
