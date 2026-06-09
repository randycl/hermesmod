# Feature 8 — Item Magnet

## What it does

A new item, **Magnet Ring** (`hermesmod:magnet_ring`). When present
in the player's inventory, every server tick, dropped item entities
within an 8-block radius are gently pulled toward the player.

## Tuning constants

| Constant | Value | Meaning |
|---|---|---|
| `RADIUS`           | 8.0  blocks | Pull radius |
| `PULL_STRENGTH`    | 0.45 b/t    | Velocity multiplier at point-blank range |
| `MAX_PULL_SPEED`   | 0.75 b/t    | Cap on horizontal velocity (no rubber-banding) |
| `COOLDOWN_MS`      | 250ms       | Min time between two pulls of the same item |

Pull velocity falls off **linearly** with distance, so a far item
gets a small nudge and a near item gets the full strength.

## How it works

1. Register the item with `Registry.register(Registries.ITEM, ...)` inside `ItemMagnetBootstrap.register()`.
2. Each server tick, iterate online players. For each player
   that has the magnet in their inventory, query all
   `ItemEntity` instances in a box of side `2*RADIUS` around
   the player.
3. For each item, apply a velocity vector pointing toward the
   player. The vector is normalized, scaled by
   `PULL_STRENGTH * (1 - dist/RADIUS)`, then horizontally
   capped.
4. Spawn happy-villager particles every 4 ticks so the player
   gets visual feedback that the magnet is working.

## Files

- `feature/magnet/ItemMagnetLogic.java` — pure logic (BFS-free
  linear-falloff math, cooldown bookkeeping, velocity cap)
- `feature/magnet/ItemMagnetBootstrap.java` — fabric wiring
  (item registration, server-tick handler, particle effects)

## Tests

- `ItemMagnetLogicTest` — 12 tests covering: pull direction,
  linear falloff (closer items get bigger pull), vertical
  dampening, horizontal cap behavior, edge cases (zero vector,
  beyond-radius), and the `RADIUS=8.0` design constant.
