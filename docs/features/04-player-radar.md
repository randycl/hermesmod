# Feature 4 — Player Radar

## What it does

A keybind (`R` by default) toggles a small HUD overlay that lists
other players in a 200-block radius, sorted by distance, capped at 5
entries. The overlay shows in the top-left of the screen and is
visible only to the local client.

## How it works

1. The mod registers a key binding on the client.
2. Each client tick, the key state is checked; a press toggles
   `toggled` in `PlayerRadarBootstrap`.
3. When `toggled` is true, `HudRenderCallback` runs the render
   function.
4. The render function iterates `client.world.getPlayers()`,
   computes squared distance to the local player for each, and
   builds a primitive `int[]` candidate list
   (`{dx, dy, dz, squaredDistance, nameHash}`).
5. The list is filtered, sorted, and capped via the pure
   `PlayerRadarLogic.findWithin` function — fully testable.

## Why use `int[]` for candidates instead of `PlayerEntity`?

The radar logic operates over a small primitive record. Tests can
build candidates with any string, no Minecraft API needed. The
Fabric glue is responsible for translating
`ClientPlayerEntity` → `int[]`.

## Tunable parameters

| Field                  | Default | Meaning                                    |
|------------------------|---------|--------------------------------------------|
| `DEFAULT_RADIUS`       | 200     | Search radius (blocks)                     |
| `DEFAULT_MAX_ENTRIES`  | 5       | Max players shown in the radar             |
| `HARD_MAX_ENTRIES`     | 20      | Hard cap regardless of config              |
| Keybind (R)            | R       | Toggles the radar                          |

## Test coverage

`PlayerRadarLogicTest` covers: outside-radius filtering, distance
sorting, the max-entries cap, the hard cap, empty input,
entry/header formatting (including singular vs plural), and the
toggle gate.

## Files

- `feature/radar/PlayerRadarLogic.java` — pure filter/sort/cap
- `feature/radar/PlayerRadarBootstrap.java` — Fabric keybind + HUD render
- `feature/radar/PlayerRadarLogicTest.java` — JUnit
