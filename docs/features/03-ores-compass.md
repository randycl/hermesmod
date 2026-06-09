# Feature 3 — Ores Compass

## What it does

A new item, **Ores Compass** (`hermesmod:ores_compass`), that points
the holder toward the nearest of a configured set of ores within a
64-block radius. Every 2 seconds the action bar updates with a line
like `Closest ore: 12 blocks NE`.

## How it works

1. The mod registers `OresCompassItem` and a per-server-tick handler.
2. For each player carrying the compass, every 2 seconds the mod
   walks a 64-block cube (stepped every 4 blocks to keep the scan
   cheap) and collects positions whose block is in the
   `ORE_IDS` list.
3. The closest such position is selected via
   `OresCompassLogic.findNearestWithin`.
4. The angle from the player to that position is converted to a
   cardinal direction label and rendered in the player's action bar.

## Why a stepped scan?

A full 64³ = 262,144 block scan every 2 seconds per player would
exceed reasonable server CPU. Stepping every 4 blocks gives 16³ =
4,096 samples per scan, an ~64× reduction, while still
guaranteeing the closest ore is found within a 4-block cube (the
"nearest-ore" answer is at most 4 blocks away in the worst case,
which is fine for a compass).

## Why only these ores?

The default list is diamond, deepslate diamond, ancient debris,
emerald (both variants), and gold (both variants). These are the
most commonly sought-after "rare" ores. Other mods can extend the
list by editing `OresCompassBootstrap.ORE_IDS` (single-file change).

## Tunable parameters

| Field                              | Default | Meaning                              |
|------------------------------------|---------|--------------------------------------|
| `DEFAULT_RADIUS`                   | 64      | Search radius in blocks              |
| `DEFAULT_RADIUS_SQUARED`           | 4096    | Squared radius (used by nearest)     |
| `UPDATE_INTERVAL_TICKS`            | 40      | 2-second throttle between updates    |
| `ORE_IDS`                          | 6 ids   | Which block ids count as "ores"      |

## Test coverage

`OresCompassLogicTest` covers: squared distance, symmetry, nearest
selection, radius filtering, angle math (south=0°, north=180°),
cardinal-label conversion, and `nearestN` capping.

## Files

- `feature/ores/OresCompassLogic.java` — pure nearest/angle math
- `feature/ores/OresCompassItem.java` — the custom item
- `feature/ores/OresCompassBootstrap.java` — registration + tick scan
- `feature/ores/OresCompassLogicTest.java` — JUnit

## A note on Minecraft 1.21.4's Item constructor

The `Item` constructor in 1.21.4 throws an
`NullPointerException("Item id not set")` unless
`Item.Settings.registryKey(RegistryKey.of(RegistryKeys.ITEM, id))`
is called. We comply by setting the registry key on the Settings
**and** by building the Item inside `register()` (so the constructor
runs only after Minecraft's registry bootstrap, not at class-load
time).
