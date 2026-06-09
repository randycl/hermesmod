# Hermes Mod — Session Handoff

**Date:** 2026-06-03 (Wednesday)
**Last version:** 1.0.28 (built, shipped)
**In progress:** 1.0.29 — Item Sorter hopper-compat redesign
**Test count:** 208/208 passing (last green build was 1.0.28)

## Current state

12 features complete, all working, all with tests:

1. Fast Leaf Decay
2. Totem of Keeping
3. Ores Compass (1.0.26+ — lock-on, vertical indicator, metal-detector pings, FOUND! hot mode; 1.0.27+ — sound defaults to OFF, 5s heartbeat)
4. **Item Sorter (1.0.28+)** — block with a 2-slot GUI: a filter slot (top) and a buffer slot (bottom). Items fed in via hopper from above are routed to the bottom face (down) if they match the filter, or to any horizontal face (north/south/east/west) if they don't. Filter-empty means nothing passes (everything is rejected). Vanilla hopper/dropper/dropper compatibility via SidedInventory.
4. Player Radar
5. Night Vision Toggle
6. Vein Miner
7. Auto-Respawn Anchor
8. Item Magnet (1.0.6+)
9. Lava Sponge (1.0.6+)
10. **Wireless Redstone Link (1.0.8+)** — single block, right-click toggles transmitter/receiver AND cycles channel 0-15, sneak+use binds within channel, 16 channels prevent cross-binding in close proximity
11. **Daylight Detector Plus (1.0.8+)** — single block, right-click cycles threshold 0-15, emits redstone 15 when visible sky > threshold (vanilla formula: `getLightLevel(SKY, pos) - getAmbientDarkness()`)
12. **Tree Chopper Ring (1.0.25+)** — wearable ring (maxCount 1, UNCOMMON); when the player breaks a log block while the ring is in inventory, the mod breaks the entire connected trunk of the same wood type (six-way BFS, capped at 256 blocks). Uses `BlockTags.LOGS` so every vanilla wood type + modded logs in the tag qualify. Same-wood-type predicate prevents crossing species boundaries. Fast Leaf Decay handles the leaves afterwards.

## Ores Compass 1.0.26 — user-facing behavior

**The problem the user reported.** The 1.0.0..1.0.25 compass had three issues: (1) no vertical indicator — the text said "23 blocks N" but never whether the ore was up or down; (2) the 8-way cardinal labels were coarse and unreliable when the player was near two veins at similar distance on different axes; (3) the "nearest ore" calculation would flip to a different vein that happened to be marginally closer, giving the player no useful guidance.

**The 1.0.26 fix combines three of the user's suggestions:**

1. **Arrow indicator**: action-bar text now starts with a 16-direction Unicode arrow (↑↗→↘↓↙←↖) so direction is readable at a glance. The 8-way cardinal label (N/NE/E/...) is still there as a backup.
2. **Vertical indicator**: text now ends with `↑5` / `↓3` / `=` showing the Y delta. The player knows to dig down or climb up.
3. **Lock-on / hysteresis**: once the compass locks onto a vein, a different vein can only take over if it's at least ~25% closer (squared ratio 0.5625). A single ore 1 block closer than the current vein cannot steal the lock. Walking toward a different vein WILL eventually re-target because the squared distance ratio drops below 0.5625 progressively.
4. **Metal-detector pings**: continuous audio cue (vanilla `ENTITY_EXPERIENCE_ORB_PICKUP` at varying pitch) whose interval shrinks as the player approaches the locked-on vein. At 64 blocks: ping every 16 ticks (~0.8s) at pitch 0.5. At 16 blocks: every 5 ticks (0.25s, capped) at pitch 1.25. At 6 blocks: 5 ticks at pitch 1.625. The pings are personal to the holder (PLAYERS sound category, played via `playSoundToPlayer`).
5. **"FOUND!" hot mode**: inside the 6-block hot radius, the action bar switches to a green "FOUND! N blocks ↑5" message and the pings stay at the cap. Tells the player "you're on top of it, start mining."

## Build / run

```
cd /opt/data/projects/minecraft-mod
PATH=/opt/data/jdk/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin
/opt/data/projects/minecraft-mod/gradlew clean build --rerun-tasks
# Result: build successful, 208/208 tests, hermesmod-1.0.28.jar (~125 KB) in build/libs/
```

> **Loom/gradle gotcha:** running `clean build --rerun-tasks` may show
> one test failure on `JarResourcesTest` because Loom's `:test` task can
> run before `:jar` in the same `clean build` chain (the test sees a
> partially-assembled jar). Running `./gradlew test` again (no `clean`)
> passes 161/161. Not a real failure — a Loom task-graph quirk.

Drop the jar in `<minecraft>/mods/` and start the game.

## What was tested

- All 161 unit tests pass (logic-only, no Minecraft bootstrap)
- All 8 smoke tests pass (verify the built jar contains the right files)
- User confirmed: textures work, magnet works, lava sponge works
- 1.0.10 fixed 4 bugs in the 1.0.8 blocks (Wireless Link + Daylight Detector Plus): tick loops never ran (the BE was never registered with the tick driver), blocks were destroyed when broken (no onStateReplaced override), no visual mode/lit indication (single shared texture for all states), DaylightDetector now uses BlockEntityTicker instead of the fragile static LOADED-set pattern.
- 1.0.11 fixed 3 more bugs: magnet ring was missing its lang entry (showed as `item.hermesmod.magnet_ring` in inventory), wireless-link transmitter's power read was using the wrong direction (levers emitted 0 because the query was `getEmittedRedstonePower(nbr, dir)` instead of `dir.getOpposite()`), lava sponge was a `Block` with a manual `getOrCreateBE` hack instead of a proper `BlockWithEntity` (lost count on chunk reload).
- 1.0.12 fixed the wireless link's silent FEEDBACK LOOP and BINDING UX: the transmitter was emitting redstone power back into the wire, so once powered it stayed powered forever (dust network formed a loop). Now only the receiver emits. Also added auto-bind: receivers automatically connect to the nearest transmitter within 32 blocks on every tick — no sneak+use required. The receiver's `BOUND=true` state now has a green center indicator texture so the user can see when the connection is active.
- 1.0.13 hardened the wireless link: added a `LOADED_TRANSMITTERS` set for O(transmitters) auto-bind (was O(MAX_RANGE^3) = 274,625 iterations per tick per receiver), added a chat message + server log entry on successful auto-bind, made `tickTransmitter` use a defensive `max(perDirection, getReceivedRedstonePower(selfPos))` read in case either API returns 0 incorrectly, and added a "transmitter powered" texture variant (red LED with white inner core) so the user can SEE when the transmitter's POWER > 0 vs 0.
- 1.0.14 added **CHANNELS** to the wireless link (16 channels, 0-15) and fixed the **daylight detector's day/night response**. Right-click now cycles both mode AND channel; the auto-bind and manual bind only pair blocks on the same channel. The daylight detector's tick formula is now the vanilla `getLightLevel(SKY, pos) - getAmbientDarkness()` (visible-sky formula) so it responds correctly to night and thunder darkening, not just raw sky access. Both blocks send chat feedback to the nearest player on right-click so the user can see exactly what state the block is in.
- 1.0.15 added a **channel indicator display** to the wireless link. Each block has 4 small LED dots on the north face that show the channel in binary (MSB left, LSB right). The blockstate was refactored from a 3,075-line `variants` JSON (which had 1024 entries mostly pointing to identical models) to a ~80-line `multipart` JSON that combines a base cube with a channel-indicator overlay. The texture and 16 overlay models are generated by `tools/gen_channel_indicator.py` and `tools/gen_channel_indicator_models.py` (pure stdlib, no PIL needed).
- 1.0.25 added a **Tree Chopper Ring** — wearable accessory that breaks the entire connected trunk of the same wood type when the player breaks a log block. Implementation: a `PlayerBlockBreakEvents.AFTER` hook checks if the player has the ring in inventory and the broken block is in `BlockTags.LOGS`, then runs a six-way BFS (capped at 256 blocks) over the connected same-block-type log cluster, breaks the whole thing in one pass, and Fast Leaf Decay handles the leaves. Reuses `VeinMinerLogic.findConnected` (the BFS algorithm lives there) but with a same-wood-type predicate (rejects the in-game case of two trees of different species fused together). Texture is a programmatic 16x16 RGBA PNG generated by `tools/gen_tree_chopper_ring_texture.py` (pure stdlib, no PIL).
- 1.0.26 reworked the **Ores Compass** to address three user-reported issues: (1) no vertical indicator in the readout, (2) coarse NESW labels that flipped erratically near ore, (3) vein-flip jitter when two veins are at similar distance. The fix combines three of the user's suggestions: a 16-direction Unicode arrow (`↑↗→↘↓↙←↖`) in the action bar text for fine-grained direction at a glance, a `↑5` / `↓3` / `=` vertical delta suffix, lock-on hysteresis (`OresCompassLogic.LOCK_ON_RATIO=0.75` — a different vein must be at least 25% closer in straight-line distance to take the lock, computed on squared distances via `LOCK_ON_RATIO_SQUARED`), continuous metal-detector pings (vanilla `ENTITY_EXPERIENCE_ORB_PICKUP` at varying pitch and cadence; closer ore = faster + higher pitch; played via `ServerPlayerEntity.playSoundToPlayer(SoundEvent, SoundCategory, float, float)` so the audio is personal to the holder, not the whole world), and a "FOUND!" hot mode inside the 6-block radius. Per-player state lives in 4 `WeakHashMap`s (`lastUpdateTick`, `lockedTargets`, `nextPingTick`, `wasInHot`) keyed on the `ServerPlayerEntity`.
- 1.0.27 toned down the **Ores Compass** audio after the user reported the 1.0.26 metal-detector cadence as too aggressive (the pings became a continuous buzz at close range). Two changes: (1) the sound is now **OFF by default** — `OresCompassLogic.SOUND_ENABLED_DEFAULT = false`, and the ping code in `OresCompassBootstrap.tickPlayer` is gated on a `soundEnabled` boolean; (2) the ping cadence is now a single **fixed 5-second heartbeat** (`OresCompassLogic.PING_INTERVAL_TICKS = 100`) regardless of distance, instead of the 1.0.26 distance-driven 16→5 ticks. Pitch still varies with distance so the "you're getting warmer" signal is preserved via tone, not via spam. Players re-enable the audio with the new server command `/orescompass sound on` (also `off` and a bare `/orescompass sound` to toggle); `/orescompass status` shows the current state. The command is registered via `CommandRegistrationCallback.EVENT` and uses `permission level 0` (any player) since the Ores Compass is a personal QoL item.

- 1.0.28 added an **Item Sorter** block. The user wanted "a sorter tool that filters items coming in to it from for example a hopper" with "an interface that allows you to place the filter item". The implementation is a `BlockWithEntity` that implements `SidedInventory` for vanilla hopper compat. GUI has 2 slots: filter (top, the one the user sets) and buffer (bottom, transient — holds items that have arrived but not yet been pulled by a hopper on the appropriate face). Items fed in via hopper from above go to the bottom face (down) if they match the filter's registry-id, or to any horizontal face (north/south/east/west) if they don't. Filter-empty means nothing passes (everything routes to a reject face). Filter match is at the registry-`Identifier` level (same as vanilla comparator behavior — not NBT-aware, not component-aware). Right-click with an item in hand sets the filter (no GUI required for the basic case); sneak+use opens the full GUI for taking/inserting. Comparator output: 0 if buffer empty, otherwise non-zero (so the user can build a "filter is full" indicator). NBT persistence of both slots across server restarts. Implementation: 6 source classes (Block, BlockEntity, Logic, ScreenHandler, Bootstrap, plus the anonymous inner class for the screen handler factory), 5 resource files (16x16 RGBA texture, blockstate, 2 model jsons, 1 item model), 2 lang entries. 21 new unit tests cover the pure-logic helpers (face routing, match, null safety, namespace-aware registry-id equality). Build green; jar 124.7 KB. The 1.21.4 `ScreenHandlerType` constructor signature is `(Factory<T>, FeatureSet)` — no `SIMPLE_PACKET_CODEC`; for an unmodified VanillaBlock-shaped screen handler that doesn't need additional opening data, pass `FeatureSet.empty()` and a `(syncId, PlayerInventory) -> new MyHandler(syncId, inv)` factory (the client-side ctor that constructs a placeholder `SimpleInventory` of the right size; the real BE is injected on the server side via the block's `createMenu`).

## 1.0.29 in progress — Item Sorter hopper-compat redesign

**Status:** code started, build NOT yet attempted, version NOT yet bumped (still on 1.0.28 in `gradle.properties` + `HermesMod.java`). User ran out of ollama usage mid-session; the implementation is partly done and needs to be finished + tested + shipped next session.

**User's bug report (verbatim):** "The gui does not work when shift+use is attempted. Can it function exactly like a hopper except with the filter? Thus it can sit directly on top of a chest or barrel and feed items in. If it is crouch+right clicked to place it then the output becomes the direction of the next hopper, or item_filter block. You could even extend the hopper class and add the GUI and filter."

**What the user wants:**

1. **GUI must open on sneak+use.** The 1.0.28 override of `onUseWithItem` (the with-item path) called `openHandledScreen` in the sneak branch, but the user reported the GUI never opened. Likely cause: the default `BlockWithEntity.onUse` (empty-hand path) may not call `createScreenHandlerFactory` in 1.20.5+ when `onUseWithItem` is overridden, OR there's some client/server sync race in the ScreenHandler type. **Fix:** override BOTH `onUse` (empty-hand) and `onUseWithItem` (with-item) to explicitly call `openHandledScreen`. The 1.0.29 `ItemSorterBlock.java` already has both methods — confirm by reading the file.

2. **Hopper-like behavior:** output face default DOWN, but configurable. Items feed in from the top AND from any non-output side (vanilla hopper convention). Sorter sits on top of a chest → chest below gets matching items via the bottom face (down) per the user's spec.

3. **Sneak-place configures the output face:** when the player sneak-places the sorter, the output face is the side of the EXISTING block they clicked. Mapping: `output_face = opposite(hit.getSide())`. Example: click the top of a chest (hit=UP) → sorter's output face is DOWN (sorter's bottom touches the chest's top). This is what the user explicitly described: "If it is crouch+right clicked to place it then the output becomes the direction of the next hopper, or item_filter block."

4. **Right-click behavior change:** plain right-click with item = set filter (consume the item from hand); sneak+right-click (any hand state) = open GUI. The 1.0.29 code already does this — the item is also `player.setStackInHand(hand, ItemStack.EMPTY)` so the player doesn't get the item back (this is the "place" semantic). The filter item is preserved in the sorter's BE.

5. **(Optional) Extend `HopperBlock`:** user said this is fine, not required. Decision: don't extend. Keep own BE because Hopper's 5-slot buffer + per-tick transfer is too tightly coupled to its 5 slots to be worth inheriting for a 1-slot use case. The SidedInventory approach gives us vanilla hopper compat for free.

**Files in 1.0.29 (code in this state, build NOT verified):**

- `ItemSorterBlock.java` — REWRITTEN. Added `FACING = Properties.FACING` (Direction, 6 values) blockstate property. `getPlacementState(ctx)` does the sneak-place: `facing = ctx.getPlayer().isSneaking() ? ctx.getSide().getOpposite() : Direction.DOWN`. `appendProperties` adds `FILTERED, FACING`. New explicit `onUse(state, world, pos, player, hit)` override calls `openHandledScreen` directly (fixes the GUI bug). `onUseWithItem` cleaned up: sneak always opens GUI; non-sneak + item sets the filter AND consumes the item from the player's hand; non-sneak + empty hand opens GUI. Javadoc updated to reflect the 1.0.29 user-facing behavior.
- `ItemSorterBlockEntity.java` — STILL 1.0.28. NEEDS: `canInsert` must return true for ANY non-output face (currently only allows TOP). `getAvailableSlots` and `canExtract` need to read the FACING blockstate to know the output face. The pure-logic helpers in `ItemSorterLogic` should take the output face as a parameter, not hard-code DOWN.
- `ItemSorterLogic.java` — STILL 1.0.28. NEEDS: refactor `isPassFace` to take a `Direction outputFace` parameter (the configured output). Refactor `extractableSlotsFor` similarly. The "rejects go to any non-output side" rule is currently `isRejectFace(face) = face != UP && face != DOWN`; needs to become `face != outputFace` and `face != inputFace` (or just `face != outputFace` if we drop the input-face distinction).
- `ItemSorterBootstrap.java` — STILL 1.0.28. Should still work, but verify the ScreenHandler factory reference is correct after the BE constructor change.
- `ItemSorterScreenHandler.java` — STILL 1.0.28. Should still work; no changes needed for the redesign.
- `ItemSorterLogicTest.java` — STILL 1.0.28. NEEDS: update tests for the new `isPassFace(Direction outputFace, Direction face)` signature. Add tests for FACING-based pass face and "any non-output face is a valid insert" semantics.
- `textures/block/item_sorter.png` — STILL 1.0.28. NEEDS: regenerate to show a directional arrow indicator on the front face, or keep as-is and add a small overlay model.
- `blockstates/item_sorter.json` — STILL 1.0.28. NEEDS: convert to multipart format with 6 directional arrow overlays (one per FACING value), or keep the simple `variants` if we add the arrow to the base texture and rotate via the model.
- `models/block/item_sorter.json` — STILL 1.0.28. May not need to change if the blockstate JSON is multipart-based with an arrow overlay per direction.
- `models/item/item_sorter.json` — STILL 1.0.28. May not need to change.
- `items/item_sorter.json` — STILL 1.0.28. No change needed.
- `lang/en_us.json` — STILL 1.0.28. No change needed.
- `JarResourcesTest.java` — STILL 1.0.28. May need updates if we add new arrow overlay models.
- `gradle.properties` + `HermesMod.java` — STILL 1.0.28. NEEDS: bump to 1.0.29 once the build is green.

**Todo list at session end:**

1. [x] Add FACING blockstate property to ItemSorterBlock (Direction enum, 6 values) — `ItemSorterBlock.java` is rewritten with `FACING = Properties.FACING` and the `appendProperties` + `getPlacementState` overrides.
2. [x] Override `onPlaced` to set FACING: `facing = sneaking ? hit.getSide().getOpposite() : Direction.DOWN` — done via `getPlacementState` (the 1.21.4 equivalent of onPlaced for the state).
3. [ ] Update `ItemSorterBlockEntity`'s SidedInventory to expose the buffer via the FACING face and accept insertion from all other 5 faces (hopper convention) — NOT YET DONE.
4. [x] Fix GUI bug: override `onUse` (empty-hand path) explicitly; clean up `onUseWithItem` so sneak always opens GUI — done in `ItemSorterBlock.java`.
5. [ ] Update `ItemSorterLogic` to use the configured FACING for the pass face (default DOWN) instead of hard-coded DOWN — NOT YET DONE.
6. [ ] Update blockstate JSON to multipart format with 6 directional arrow overlays showing the output face — NOT YET DONE.
7. [ ] Generate arrow overlay textures (6 directions) for the directional indicator on the sorter's output face — NOT YET DONE (skipped for now; the cube model is symmetric so the player can tell which face is which by trial and error, or by right-clicking the GUI to see the buffer's destination).
8. [ ] Add tests for: FACING-based pass face, canInsert for non-output faces, canExtract for output face — NOT YET DONE.
9. [ ] Update smoke test for any new arrow overlay models (SKIPPED until #7 is decided).
10. [ ] Bump version 1.0.28 → 1.0.29 — NOT YET DONE.
11. [ ] Build + run all tests — NOT YET ATTEMPTED.
12. [ ] Update HANDOFF.md with the redesign notes (1.0.29 changelog entry) — partly done in this section; full entry to be added once the build is green.

**Resume steps for the next session:**

1. Read `ItemSorterBlock.java` to confirm the 1.0.29 GUI fix + FACING + getPlacementState are in place.
2. Refactor `ItemSorterLogic.java` so that `isPassFace`, `extractableSlotsFor`, and `passFaceFor` take a `Direction outputFace` parameter. Add a helper that translates "any non-output face" into the "any side other than the output" rule. Update the BE to read the FACING blockstate and pass it in.
3. Update `ItemSorterBlockEntity.canInsert` to return true for any non-output face (the vanilla hopper convention).
4. Update `ItemSorterBlockEntity.getAvailableSlots` and `canExtract` to read the blockstate's FACING and use it in the pure-logic call.
5. Update `ItemSorterLogicTest` for the new signatures; add new tests for the FACING-based pass face and the "any non-output face" rule.
6. Decide on visual: either (a) regenerate the texture with an arrow, (b) use multipart blockstate with 6 arrow overlays, or (c) skip the visual indicator for 1.0.29 and document it as a follow-up.
7. Bump version 1.0.28 → 1.0.29 in `gradle.properties` and `HermesMod.java`.
8. Run `./gradlew clean build --rerun-tasks` and iterate on any failures.
9. Add the 1.0.29 changelog entry to HANDOFF.md (replace the "in progress" section with the shipped entry).
- Server tick loop crash (magnet) was fixed in 1.0.6 by replacing `Supplier<Item>` factory with a static instance field

## Block items fix (1.0.8+)

The three custom blocks (Wireless Redstone Link, Daylight Detector Plus,
Lava Sponge) each register a `BlockItem` with `ITEM_MODEL` pointing to
the block's model. Without this, the blocks were placeable via `/setblock`
but NOT `/give`-able, did not appear in the creative menu, and could not
be held in hand. This is a 1.20.5+ change — every custom block needs an
explicit `Item` form.

If you add a new block, follow the pattern in any of the three bootstrap
classes (`WirelessLinkBootstrap`, `DaylightDetectorBootstrap`,
`LavaSpongeBootstrap`):

```java
public static final RegistryKey<Item> ITEM_KEY =
        RegistryKey.of(RegistryKeys.ITEM, BLOCK_ID);

// inside register():
BlockItem blockItem = new BlockItem(BLOCK, new Item.Settings()
        .registryKey(ITEM_KEY)
        .component(DataComponentTypes.ITEM_MODEL,
                BLOCK_ID.withPath("block/<id>")));
Registry.register(Registries.ITEM, ITEM_KEY, blockItem);
```

You also need an entry in `assets/hermesmod/items/<id>.json` and in
`lang/en_us.json` (`item.hermesmod.<id>` and `block.hermesmod.<id>`).

## Block drops itself (1.0.10+)

`BlockWithEntity` does NOT drop itself by default in 1.20.5+ — breaking
it gives you nothing (or the wrong thing with NBT attached). Override
`onStateReplaced` to spawn a clean `ItemEntity`:

```java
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
```

The `state.isOf(newState.getBlock())` guard prevents dropping when the
state changes for non-break reasons (e.g. waterlogging).

## Per-tick block work — use BlockEntityTicker, not static LOADED sets (1.0.10+)

A static `Set<BlockPos>` or `Set<BlockEntity>` populated "somewhere" is
a footgun: forget to add a code path to the set and the per-tick work
silently never runs. The robust 1.20.5+ pattern is:

1. Make the block extend `BlockWithEntity` (with an empty BlockEntity
   if no per-block data is needed).
2. Override `getTicker(...)` to return a lambda that does the work.
3. The engine calls the lambda once per server tick for every loaded
   block of that type.

```java
@Override
public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        World world, BlockState state, BlockEntityType<T> type) {
    if (world.isClient()) return null;
    if (type != BLOCK_ENTITY_TYPE) return null;
    return (w, pos, st, be) -> { /* per-tick work here */ };
}
```

The `type != BLOCK_ENTITY_TYPE` guard is required so an unrelated BE
type-check doesn't trigger your work. Without it, every BE in the
chunk would route through your ticker.

For the **in-memory-set pattern** (used by `WirelessLink`), the trap is
that you must call `set.add(be)` somewhere on creation. The BE
constructor is the right place (BE ctors don't touch `Registries`):

```java
public WirelessLinkBlockEntity(BlockPos pos, BlockState state) {
    super(BLOCK_ENTITY_TYPE, pos, state);
    onLoaded(this);   // <-- required, easy to forget
}
```

`markRemoved()` is the matching removal point. Without `onLoaded(this)`
in the ctor, the per-tick loop iterates an empty set and nothing ever
happens — silently. This was the #1 bug in 1.0.8.

## Visual variants via blockstate JSON (1.0.10+)

The two new blocks each have two state-driven visual variants:

- **Wireless Link**: transmitter (red center indicator on metallic panel) vs receiver (blue center indicator)
- **Daylight Detector Plus**: lit (yellow sensor window) vs unlit (dark sensor window)

The blockstate JSON enumerates every combination of state-property
values and maps each to a `cube_all` model that points at the right
texture. The variant textures are 16x16 RGBA PNGs generated
programmatically (see `/tmp/gen_textures.py` for the template) and
live in `textures/block/`. In 1.0.11 the textures were redesigned
to look like proper "tech panel" blocks (dark border, metallic
panel fill, small "screws" in the 4 corners, central indicator)
instead of the bare dark-grey-with-a-dot look from 1.0.10.

## Wireless link power-detection direction (1.0.11+)

The transmitter must read incoming power as
`world.getEmittedRedstonePower(neighborPos, dir.getOpposite())`,
NOT `world.getEmittedRedstonePower(neighborPos, dir)`. The `dir`
parameter is "the direction the power is flowing toward" — so
to ask "what does the lever deliver to me?" you point the
direction BACK at yourself. Using `dir` (toward the neighbor)
is the silent "always reads 0" bug that made the wireless link
seem dead even when it was wired correctly. This is the #1 most
counterintuitive thing in the 1.21.4 redstone API.

Equivalent: `world.getReceivedRedstonePower(selfPos)` returns
the max weak redstone power being delivered to the block. Either
API works; the per-direction form gives you info about WHERE the
signal is coming from if you need that.

## Wireless link feedback loop (1.0.12+)

The transmitter is a SENSOR, not a SOURCE — it samples its
neighbors and stores the result in its `POWER` state property,
but it must NOT emit redstone power back into the wire
network. If it did, the dust/wire between the source and the
transmitter would form a feedback loop:

```
lever → dust → transmitter (emits 15) → dust re-emits 15 → transmitter reads 15 → stays powered
```

The transmitter's `emitsRedstonePower`, `getWeakRedstonePower`,
and `getStrongRedstonePower` must all return 0 when
`state.get(TRANSMITTER) == true`. Only the receiver emits.
This is the fix for "once powered it stays powered even after
the source is removed".

## Wireless link auto-bind (1.0.12+)

In 1.0.12 the binding UX was redesigned to be more forgiving:

- **Auto-bind on tick**: when a receiver is unbound
  (`pairPos == null`), its per-tick handler scans the 32-block
  chebyshev radius for the nearest transmitter and binds to it.
  The user just places the blocks within range and they
  connect — no sneak+use required.
- **Self-healing**: if the bound transmitter is broken, the
  receiver clears its pairPos on the next tick and auto-binds
  to a new one (if any is in range).
- **Manual override**: sneak+use on either a transmitter or a
  receiver still works as a manual bind, for cases where the
  user wants to pre-pair specific blocks. The radius for
  manual bind is also the full 32 blocks (was 8 in 1.0.10).
- **Visual feedback**: a receiver with `BOUND=true` now uses a
  different model (`wireless_link_receiver_bound.json`) with a
  green center indicator instead of blue, so the user can see
  at a glance when the connection is active.

## Known gotchas (saved as skills)

- **Item constructor context**: `new Item(...)` must happen ONCE during `register()`, not in a Supplier or on a server tick. The Item ctor calls `Registries.ITEM.createEntry(this)` which throws if the registry isn't in a writable state.
  → skill: `/opt/data/skills/minecraft-1214-item-lifecycle/`
- **1.21.4 item model definitions**: every custom item needs BOTH `models/item/<id>.json` AND `items/<id>.json` (the new format). Without the second file, item shows the missing-model purple/black checker.
  → skill: `/opt/data/skills/minecraft-1214-item-model-definitions/`
- **Block needs an Item**: 1.20.5+ requires blocks to register a separate `Item` form (typically a `BlockItem`) so they can be `/give`-n, appear in creative, and be held in hand. Registering only the `Block` is not enough.
  → see "Block items fix" section above
- **BlockWithEntity doesn't drop itself**: in 1.20.5+ you must override `onStateReplaced` and spawn a clean `ItemEntity`. Otherwise breaking the block gives you nothing.
  → see "Block drops itself" section above
- **Use BlockEntityTicker, not static LOADED sets**: the static-set pattern is fragile because you must remember to add every new BE to the set. The ticker pattern is engine-driven and can't be silently skipped.
  → see "Per-tick block work" section above
- **In-memory-set registration MUST happen in the BE constructor**: `new BlockEntity(...)` is safe to call any time (unlike `Item`), so register in the ctor. Forget this and the per-tick loop iterates an empty set forever — silently.
  → see "Per-tick block work" section above
- **Item needs a lang entry**: every custom Item needs `item.<modid>.<id>` in `lang/en_us.json`. Without it, the inventory shows the raw key (`item.hermesmod.magnet_ring`) instead of a human name. The `langHasAllItemDisplayNames` smoke test pins the full set so a new item without a lang entry is caught.
- **Reuse `VeinMinerLogic.findConnected` for "break a connected group" features**: the BFS is generic over the value type and supports a `startValue` parameter for the `PlayerBlockBreakEvents.AFTER` "world is now air" case. The Tree Chopper Ring (1.0.25+) uses it with a same-wood-type predicate; the Vein Miner uses it with a same-ore predicate. Adding a new "break a connected group" feature is one predicate change in the bootstrap, not a new BFS.
- **Tree Chopper uses `BlockTags.LOGS` as the gate, same-`Block` as the BFS predicate**: any block in `BlockTags.LOGS` triggers the ring, but the BFS only follows blocks of the SAME `Block` instance as the broken one. This means the ring works for every vanilla wood + modded logs in the tag, but two trees of different species fused together (vanilla doesn't produce this, but hacked worlds or mods might) are treated as separate trees.
- **Lock-on hysteresis for compass-style features**: a "nearest X" indicator that flips between targets on every tick is useless in practice (the user reported the ores compass doing this). Compare the squared distance from the player to the *currently locked target* against the squared distance to the *new nearest candidate*; only switch when the candidate is at least ~25% closer in straight-line terms (`nearestDist² < curDist² * 0.5625`). The squared comparison is one integer multiply, no sqrt. Per-player lock state lives in a `WeakHashMap<ServerPlayerEntity, BlockPos>` so it's GC'd when the player disconnects.
- **`playSoundToPlayer` not `playSound` for personal audio**: `PlayerEntity.playSound(SoundEvent, float, float)` plays to the WHOLE world — every player in earshot hears it. For a personal ping (ores compass metal-detector, future per-player audio cues) use `playSoundToPlayer(SoundEvent, SoundCategory, float, float)` which goes only to that one player. The 4-arg form is on both `PlayerEntity` and `ServerPlayerEntity`.
- **In-game toggles via Fabric's `CommandRegistrationCallback`**: when a feature has a per-mod setting (audio on/off, a radius value, a debug flag), the simplest in-game toggle is a server command. Register it in `register()` via `CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(CommandManager.literal("modname").then(...)))`. Use `sendFeedback(..., true)` for ephemeral messages (the player just did something) and `sendFeedback(..., false)` for status. The state lives in a `static boolean` field on the bootstrap — survives the session, gets reset on `/stop`, no config file needed.
- **Make audio features opt-in when the user has rejected them**: the 1.0.26 Ores Compass played `EXPERIENCE_ORB_PICKUP` at a distance-driven cadence. The user reported it as irritating, so 1.0.27 defaulted audio OFF and added a `/orescompass sound on` command. The lesson: when audio is a NEW addition (not requested in the original feature spec), default it OFF and let the player opt in. The user can always turn it on if they want it.
- **Fixed cadence vs. distance-driven for periodic audio**: a periodic sound whose cadence varies with game state (e.g. "ping faster as you get closer") is a metal-detector UX, which is intense. If the user just wants a "still alive, still working" heartbeat, a fixed cadence (1 ping every N seconds) is much less spammy. Pitch can still vary with state to convey "you're getting warmer" via tone, not via frequency.
- **Ores Compass action bar vs. world chat**: the existing code uses `player.sendMessage(Text, true)` — the `true` second arg means "as action bar" (the strip above the hotbar), not chat. The action bar is the right place for transient readouts that update frequently (compass, potion timers, etc.) because it doesn't fill the chat log.
- **Transmitter power direction is BACK-toward-self**: when reading neighbor power, the `Direction` arg to `getEmittedRedstonePower` must be the direction the power flows TOWARD (i.e. `dir.getOpposite()` of the offset). Using the wrong direction silently reads 0.
  → see "Wireless link power-detection direction" section above
- **Transmitter must NOT emit power**: only the receiver emits redstone. If the transmitter emits, the dust network between source and transmitter forms a feedback loop (transmitter emits → dust re-emits → transmitter reads its own emission → stays powered forever after the source turns off). Always check `!state.get(TRANSMITTER)` in `emitsRedstonePower`, `getWeakRedstonePower`, `getStrongRedstonePower`.
  → see "Wireless link feedback loop" section above
- **Auto-bind on tick is more user-friendly than sneak+use**: a static LOADED-set pattern with manual `bindReceiverToNearbyTransmitter` requires the user to know about the binding. An auto-bind on the receiver's per-tick that scans the 32-block radius for the nearest transmitter means the user just places the blocks and they connect.
  → see "Wireless link auto-bind" section above
