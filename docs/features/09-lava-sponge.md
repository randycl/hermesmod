# Feature 9 — Lava Sponge

## What it does

A new block, **Lava Sponge** (`hermesmod:lava_sponge`). When
placed adjacent to lava, it absorbs all lava blocks in a 3×3×3
cube centered on itself and stores the count in a per-block
block-entity. Sneak+use drains one stored lava block back into
the world at the block face the player is targeting.

## Design — reusable, not the vanilla "wet sponge" model

The vanilla water sponge is **one-shot**: it absorbs all water in
a 7-cube area, turns into a wet sponge, and stops absorbing.
Releasing the water back requires crafting + a furnace.

The lava sponge in this mod is **reusable** by design. The
rationale:

- Lava is much more dangerous than water (deals damage, destroys
  dropped items) so players want fast remediation, not a crafting
  loop.
- A "wet lava sponge" block has no information value beyond
  "this sponge is full" — the count is already visible via
  sneak+use behavior (and via future UI).
- Reusable is more in line with the rest of the mod (magnet,
  totem, compass, daylight detector) — discrete, single-purpose
  utility blocks you craft once and keep.

If you want a one-shot "use-and-become-wet" variant, it would
require a second block (`hermesmod:lava_sponge_wet`) and a state
transition; the logic helpers are already isolated enough that
this is a future feature, not a breaking change.

## Tuning constants

| Constant | Value | Meaning |
|---|---|---|
| `ABSORB_RADIUS` | 1  | Half side length of the absorption cube (3×3×3) |
| `MAX_CAPACITY`  | 27 | = (2·1+1)³ = 27 (the size of the cube) |

## How it works

1. **Block registration**: `Registry.register(Registries.BLOCK, ...)`
   inside `LavaSpongeBootstrap.register()`. The block class extends
   `BlockWithEntity` (1.0.11+ — earlier it was a `Block` with a
   manual `getOrCreateBE` hack that lost the count on chunk
   reload).
2. **BlockEntity registration**: a `BlockEntityType` is built via
   `FabricBlockEntityTypeBuilder.create(LavaSpongeBlockEntity::new, BLOCK)`.
   The engine creates the BE on block placement because the block
   extends `BlockWithEntity` and overrides `createBlockEntity`.
3. **On block placed** (`onBlockAdded`): scan a 3×3×3 cube
   centered on the block. For each lava block, replace it with
   air. Accumulate the count. Write the count to the
   `LavaSpongeBlockEntity`. Play a "sponge absorb" sound and
   spawn poof particles.
4. **On sneak+use** (`onUseWithItem`): if the player is sneaking
   and the BE has stored lava, place a lava source at the
   block face the player is targeting (or above if the face
   is solid). Decrement the BE's stored count. Play a
   lava-pop sound.
5. **Persistence** (`writeNbt` / `readNbt`): the stored count
   is written to NBT under the `storedLava` key. It survives
   chunk reloads and game restarts.
6. **Drop on break** (1.0.11+): `onStateReplaced` is overridden
   to spawn a clean `ItemEntity(BLOCK)`. Without this, breaking
   the sponge drops nothing (1.20.5+ default for BlockWithEntity).

## Files

- `feature/lavasponge/LavaSpongeLogic.java` — pure logic
  (absorbable test, capacity math, release count decrement)
- `feature/lavasponge/LavaSpongeBlock.java` — block class
  with the absorb and release methods, extends `BlockWithEntity`
- `feature/lavasponge/LavaSpongeBlockEntity.java` — block
  entity storing the lava count, with NBT persistence
- `feature/lavasponge/LavaSpongeBootstrap.java` — fabric wiring

## Tests

- `LavaSpongeLogicTest` — 15 tests covering: constant values,
  `isAbsorbable` for lava/water/air/stone, `clampedAdd`
  arithmetic and overflow handling, `canRelease` and
  `releaseOne` behavior, total-cube-size sanity check.
