# Feature 6 — Vein Miner

## What it does

Sneak + break any ore block to break the entire connected vein of
the same ore in one swing. Capped at **16 blocks per vein** so a
misclick on a massive vein doesn't lag the server.

## How it works

1. `PlayerBlockBreakEvents.AFTER` is registered.
2. When the broken block is in any of the ore tags
   (`coal_ores`, `iron_ores`, `copper_ores`, `gold_ores`,
   `redstone_ores`, `lapis_ores`, `diamond_ores`, `emerald_ores`)
   and the player is sneaking, the mod runs a BFS over six-way
   neighbors with the predicate `s.getBlock() == state.getBlock()`.
3. The BFS is bounded at 16 positions, matching vanilla "should not
   produce drop spam" expectations.
4. Every block in the vein (except the origin, which is already
   broken) has its drops manually emitted and the block removed.

## Why six-way, not 26-way?

Twenty-six-way (all face+edge) would include diagonals, which
would let vein-miner "drill" through a 2-block-thick wall. Six-way
is the same adjacency that vanilla uses for "neighbor" updates and
matches the way players intuitively think about connected ore
veins.

## Tunable parameters

| Field            | Default | Meaning                                          |
|------------------|---------|--------------------------------------------------|
| `MAX_VEIN_SIZE`  | 16      | Cap on blocks broken per vein                   |

## Test coverage

`VeinMinerLogicTest` covers: BFS over a connected vein, cap at
`max`, isolated single block, no-match origin returns empty, and
diagonal exclusion (six-way not 26-way).

## Files

- `feature/veinminer/VeinMinerLogic.java` — pure BFS + match
- `feature/veinminer/VeinMiner.java` — Fabric event hook
- `feature/veinminer/VeinMinerLogicTest.java` — JUnit
