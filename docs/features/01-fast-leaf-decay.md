# Feature 1 — Fast Leaf Decay

## What it does

When you break a log block, every connected leaf within a 7-block
radius is queued for fast decay. Instead of leaving "ghost trees" in
the air for ~30 seconds (vanilla random-tick decay), connected leaves
disappear in roughly 1–3 seconds, scaled by their BFS distance from
the broken log.

## How it works

1. The mod registers `PlayerBlockBreakEvents.AFTER` and a per-server
   tick handler. The tick handler drives the decay schedule.
2. When the broken block is a log (`BlockTags.LOGS`), the mod walks a
   15×15×15 cube centered on the broken position.
3. For every leaf (`BlockTags.LEAVES`) in that cube that is not
   `persistent` (i.e. wasn't placed by a player / shears), the mod
   computes its BFS graph distance to the nearest remaining log.
4. Leaves at distance 0 (directly attached to a still-standing log)
   are **not** scheduled — they may still have a trunk behind them.
5. Leaves at distance ≥ 1 are queued with a per-leaf delay that
   scales linearly with distance and inversely with the decay chance
   (default 30% per eligible tick).
6. Each server tick, every queued leaf's counter is decremented. When
   it hits 0, the leaf is broken (with drops).

## Why this is the right algorithm

- **Bounded BFS** (radius 7) matches vanilla's
  `BlockUpdateType#NEIGHBORHOOD_UPDATE` depth for the existing leaf
  decay system, so the mod never reaches further than the engine
  would.
- **Persistent-bit respected** — player-placed leaves and shear-marked
  leaves are skipped, just like vanilla.
- **Distance-based scheduling** — leaves close to the broken log
  decay first, producing a satisfying "ripple" effect.

## Tunable parameters

| Field               | Default | Meaning                                           |
|---------------------|---------|---------------------------------------------------|
| `decayChance`       | 0.30    | Per-leaf chance of decay once delay elapses       |
| `radius`            | 7       | Search radius around the broken log               |
| `baseDelay` (ticks) | 20      | Minimum delay before a leaf starts decaying       |

## Test coverage

- `FastLeafDecayLogicTest` covers the BFS, the distance ordering
  (nearest log wins), the out-of-range return value (-1), and the
  decay-schedule math.

## Files

- `feature/leaves/FastLeafDecayLogic.java` — pure BFS + math
- `feature/leaves/FastLeafDecay.java` — Fabric event hook
- `feature/leaves/FastLeafDecayLogicTest.java` — JUnit
