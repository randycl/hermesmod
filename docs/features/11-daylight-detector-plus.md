# Feature 11 — Daylight Detector Plus

## What it does

A new block, **Daylight Detector Plus**
(`hermesmod:daylight_detector_plus`). Combines a daylight detector
and a redstone lamp into a single block that emits a redstone
signal when the sky light exceeds a configurable threshold.

Right-click cycles the threshold (0-15). When the block reads a
**visible** sky light level (raw sky light minus the
ambient-darkness adjustment the engine applies at night and
during thunderstorms) strictly greater than the threshold, it
lights up (the top stripe turns **yellow** in the texture) and
emits redstone power 15. Otherwise it's dark and emits nothing.

This is a "lantern timer" — you can build a system that turns on
lights at sunset and off at sunrise, with a single block instead of
a daylight-detector-plus-repeater-plus-lamp chain.

## How to test/use (1.0.14+: chat feedback)

After 1.0.14, right-clicking the block also sends a chat message
to the nearest player:

```
§a[DaylightDetector]§r Threshold set to 0 (sky=15, lit=true)
```

This tells you:
- The new threshold value
- The current visible sky light level (raw sky − ambient darkness)
- Whether the block is currently lit

This is the "I don't know how to test/use it" feedback — the
user can now see exactly what the block sees and what it's
doing, without having to wire a redstone lamp first.

The block glows when lit (luminance 15), so you can also
visually confirm by looking at the top face.

## Tuning constants

| Constant | Value | Meaning |
|---|---|---|
| `MIN_THRESHOLD` | 0  | Lowest threshold (block is lit when sky > 0) |
| `MAX_THRESHOLD` | 15 | Highest threshold (block is always off) |

## Sky-light formula (1.0.14+ fix)

The block computes the visible sky light as:

```java
int rawSky = world.getLightLevel(LightType.SKY, pos);
int ambient = world.getAmbientDarkness();
int visibleSky = clampSky(rawSky - ambient);
```

This matches the vanilla `DaylightDetectorBlock` exactly. Without
the `getAmbientDarkness` subtraction, the block would over-report
brightness on thunder nights (when the engine darkens the sky by
10 + 1 = 11) and miss the sky-darkening that the user expects.

`clampSky` clamps the result to [0, 15] — without sky access
(e.g. block placed indoors), `rawSky - ambient` can go negative,
which would corrupt the threshold comparison. Clamping to 0
keeps the "never lit indoors" behavior correct.

## How it works

1. **Block registration**: `Registry.register(Registries.BLOCK, ...)`
   in `DaylightDetectorBootstrap.register()`. The block extends
   `BlockWithEntity` (with an empty BlockEntity) to support the
   `getTicker` per-tick work.
2. **State properties**: `THRESHOLD` (int 0-15) and `LIT` (boolean).
   The `LIT` value determines whether the block is emitting.
3. **Right-click**: cycles the threshold by 1, wraps from 15 to 0.
   Also sends chat feedback (1.0.14+).
4. **Per-tick** (via `BlockEntityTicker`, not a static LOADED set):
   reads the visible sky light at the block's position (raw
   sky − ambient darkness), compares to the threshold, updates
   `LIT` if changed. The engine calls the ticker automatically —
   no static-registration boilerplate.
5. **Emission**: when `LIT=true`, emits redstone 15 via
   `emitsRedstonePower()` + `getWeakRedstonePower()` overrides.
6. **Drop on break**: `onStateReplaced` is overridden to spawn a
   fresh `ItemEntity(BLOCK)`.
7. **Visual variants**: blockstate JSON enumerates 32 variants
   (lit×threshold). `lit=true` → `daylight_detector_plus_lit`
   model (yellow top stripe). `lit=false` →
   `daylight_detector_plus_off` model (dark).

## Files

- `feature/daylight/DaylightDetectorLogic.java` — pure logic
  (cycle threshold, lit check, power output, threshold clamp,
  sky clamp)
- `feature/daylight/DaylightDetectorBootstrap.java` — Fabric wiring
  (block, BlockEntityType, ticker via `getTicker`, drop-on-break,
  BlockItem, ITEM_MODEL, variant textures, chat feedback)

## Tests

- `DaylightDetectorLogicTest` — 20 tests covering: constant bounds,
  cycle threshold at min/middle/max (with wrap), lit check
  (strict inequality), power output (15 when lit, 0 when off),
  threshold clamping, lit-from-sky-threshold combinations,
  sky clamp (1.0.14+), visible-sky formula pin (1.0.14+).
