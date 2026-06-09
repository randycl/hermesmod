# Feature 7 — Auto-Respawn Anchor

## What it does

In the vanilla game, a Respawn Anchor in the Nether must be charged
with 1–4 glowstone before you can set your spawn. This mod
silently tops up the charge level of any respawn anchor within a
16-block radius every 5 seconds (server tick, throttled), so the
anchor never goes flat while you're in the Nether.

## How it works

1. The mod does **not** intercept right-clicks on the respawn anchor
   — vanilla's behavior of "consume 1 glowstone to add 1 charge" is
   already correct.
2. A per-server-tick handler (throttled to once every 5 seconds)
   walks a 16-block cube (stepped every 4 blocks) for each player in
   the Nether.
3. For the first under-charged respawn anchor found, the mod calls
   `RespawnAnchorBlock.charge(...)` which silently tops up the
   charge count by 1 (no item needed; this is a server-side "free"
   top-up).
4. The cycle repeats every 5 seconds, so even a 0-charge anchor is
   fully topped up within 20 seconds of being placed in the Nether.

## Why not intercept the right-click?

A previous version of this class tried to intercept `UseBlockCallback`
and ended up double-consuming the glowstone (vanilla also consumes
one when the event passes through). The tick-based approach is
simpler, doesn't compete with vanilla, and just as useful — the
player can keep right-clicking the anchor as normal, and the mod
silently tops up the charges in the background.

## Why only in the Nether?

Respawn anchors explode in the Overworld (vanilla behavior).
Topping up an Overworld anchor would just lead to it exploding on
use. The mod's tick handler skips players whose world is not the
Nether (checked via `RespawnAnchorBlock.isNether(world)`).

## Tunable parameters

| Field            | Default | Meaning                                            |
|------------------|---------|----------------------------------------------------|
| `MAX_CHARGES`    | 4       | Cap on charges (matches vanilla)                   |
| `chargeCost()`   | 1       | Glowstone consumed per charge action               |
| `THROTTLE_TICKS` | 100     | Re-check interval (5 seconds)                      |

## Test coverage

`AutoRespawnAnchorLogicTest` covers: dimension-id check, can-set
spawn, charge cost, needs-charge predicate, glowstone-needed
calculation, and the MAX_CHARGES constant.

## Files

- `feature/respawn/AutoRespawnAnchorLogic.java` — pure decision logic
- `feature/respawn/AutoRespawnAnchorBootstrap.java` — Fabric hooks
- `feature/respawn/AutoRespawnAnchorLogicTest.java` — JUnit
