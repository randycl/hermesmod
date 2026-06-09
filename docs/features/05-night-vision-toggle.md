# Feature 5 — Night Vision Toggle

## What it does

A keybind (`N` by default) toggles a 10-minute Night Vision status
effect on the local player. When the effect is about to expire
(less than 30 seconds remaining), the server auto-refreshes it,
so the player effectively has permanent Night Vision while the
toggle is on.

## How it works

1. The mod registers a key binding on the client.
2. Each client tick, the key state is checked; a press toggles
   `toggled` in `NightVisionBootstrap`.
3. On a press, the mod immediately applies (or removes) the
   Night Vision effect client-side for instant visual feedback.
4. A server tick handler checks, for every player with the toggle
   active, whether the effect duration has dropped below
   `REFRESH_THRESHOLD_TICKS` (30s) and re-applies the effect if so.

## Why a per-tick refresh instead of a long effect?

Vanilla Night Vision (8 minutes) forces the player to re-toggle
frequently. A 10-minute application with a 30-second auto-refresh
keeps the effect effectively permanent (and the refresh is silent —
no chat spam) while the toggle is on.

## Tunable parameters

| Field                     | Default (ticks) | Default (real) | Meaning                                |
|---------------------------|-----------------|----------------|----------------------------------------|
| `DURATION_TICKS`          | 12,000          | 10 minutes     | Duration of one effect application     |
| `REFRESH_THRESHOLD_TICKS` | 600             | 30 seconds     | When the server refreshes the effect   |
| `AMPLIFIER`               | 0               | level I        | Amplifier for the effect               |

## Test coverage

`NightVisionLogicTest` covers: zero-duration triggers refresh,
low duration triggers refresh, high duration does not, threshold
boundary (just below/above), per-player refresh tracking, and
the configured duration.

## Files

- `feature/nightvision/NightVisionLogic.java` — pure should-refresh math
- `feature/nightvision/NightVisionBootstrap.java` — keybind + tick refresh
- `feature/nightvision/NightVisionLogicTest.java` — JUnit
