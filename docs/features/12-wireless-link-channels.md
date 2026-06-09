# Feature 12 — Wireless Link Channels (1.0.14)

## What it changes

Adds a new `CHANNEL` IntProperty (0-15) to the wireless redstone
link block. Right-click cycles the channel 0→1→…→15→0 (the same
way the daylight detector cycles its threshold). Auto-bind now
only pairs a receiver to a transmitter on the **same channel**.

This solves the tiling problem: place multiple transmitter +
receiver pairs near each other, set them to different channels,
and they no longer cross-bind.

## Why channels (not something else)

A "linked tool" / "wand" design was considered but requires a new
item, a new item model, and an additional UI surface. A "lock
state via sneak+use" was considered but is non-idempotent (you
have to remember which blocks are locked) and easy to mess up
when you break and re-place a block.

Channels are:

- **Idempotent**: placing a new receiver at channel 3 always picks
  up the nearest transmitter at channel 3, every time.
- **Self-documenting**: a receiver bound to channel 3 and a
  transmitter on channel 3 *visibly belong together* (the player
  picked the channel).
- **Tile-friendly**: place 8 transmitters in a row, give them
  channels 0-7, place 8 receivers, give them channels 0-7, and
  each receiver picks up its matching transmitter regardless of
  physical position.
- **16 channels is enough** for any realistic build (the max
  range of 32 blocks means a 16×16 tile grid of pairs is
  physically compact enough that you wouldn't realistically have
  more than ~16 simultaneously).

## How it works

1. **New state property**:
   ```java
   public static final IntProperty CHANNEL = IntProperty.of("channel", 0, 15);
   ```
   Added to the block via `appendProperties` and the constructor's
   `setDefaultState` chain. Default value `0`.

2. **Right-click behavior** — in addition to the existing toggle
   of `TRANSMITTER`, the click ALSO cycles `CHANNEL`:
   - Mode toggle and channel cycle are independent. Each right
     click: toggle mode + cycle channel.
   - Sneak+use no longer changes the channel (it still does the
     manual bind).
   - A chat message tells the user what the new channel is:
     `§a[WirelessLink]§r Channel set to 7`.

3. **Auto-bind filter**: in `autoBindToNearestTransmitter`, the
   inner loop now skips transmitters whose `CHANNEL` doesn't
   match the receiver's `CHANNEL`. The receiver still binds to
   the nearest *matching* transmitter; if none exists, it stays
   unbound.

4. **Blockstate JSON**: still maps to the same 3 textures
   (`transmitter`, `receiver`, `receiver_bound`) — the channel
   value doesn't change the visual. The blockstate JSON
   enumerates the same 3 × 16 channels = 48 entries (already
   supports 3 × 16 because we just add `channel=0..15` to each
   existing `transmitter/bound/power` combination).

   All channel variants of the same mode share the same texture,
   so the user can't visually distinguish channel 0 from channel
   7, but the chat feedback and the binding behavior make it
   clear which channel the block is on.

5. **NBT persistence**: the `CHANNEL` property is part of
   `BlockState` and is automatically persisted by Minecraft's
   chunk serialization. No new NBT code needed.

6. **Manual bind** (sneak+use): still works exactly as before, but
   the search is now channel-filtered too. A sneak+use on a
   receiver at channel 5 will only find transmitters at channel
   5, even if a closer transmitter exists on channel 3.

## Edge cases

- **Different channels in range**: receiver at ch 0, transmitter A
  at ch 0 (10 blocks away), transmitter B at ch 3 (5 blocks away).
  The receiver binds to A, not B. Distance loses to channel match.
- **No matching channel in range**: receiver stays unbound. Same
  as the current "no transmitter in range" case.
- **Place-and-forget**: if you place all blocks on default channel
  0, behavior is identical to 1.0.13. Channels are an opt-in
  feature.
- **Re-place after break**: the CHANNEL state is preserved in the
  block state, but if the block is broken and the dropped item is
  re-placed, the new instance is fresh (default ch 0). This is
  consistent with how TRANSMITTER and BOUND work.

## Visual

- The block looks identical to 1.0.13 for any given mode
  (transmitter / receiver / receiver-bound).
- Channel cycling has no visual cue on the block face — the
  click sound + chat message is the feedback.

## Files changed

- `feature/wireless/WirelessLinkBootstrap.java` — new `CHANNEL`
  IntProperty, right-click handler cycles the channel, auto-bind
  filters by channel, chat feedback on cycle
- `feature/wireless/WirelessLinkLogic.java` — small new helper
  `cycleChannel(int)` (mirrors `DaylightDetectorLogic.cycleThreshold`)
- `docs/features/10-wireless-link.md` — updated to document the
  channel mechanic
- New unit tests in `WirelessLinkLogicTest`:
  - `cycleChannel_wrapsFrom15To0`
  - `cycleChannel_atZeroAdvancesToOne`
  - `cycleChannel_inMiddleAdvancesByOne`
  - `channelFilter_bindsOnlyToSameChannel` (pure-logic pin)
  - `channelFilter_nearestTransmitterWinsAmongSameChannel`
- `docs/features/10-wireless-link.md` updated
- `gradle.properties` + `HermesMod.java` — version bump
- Smoke test in `JarResourcesTest` — assert the blockstate JSON
  has 48 variants (3 modes × 16 channels)

# Daylight Detector fix (1.0.14)

## What was wrong

The vanilla daylight detector computes the visible sky light as
`world.getLightLevel(LightType.SKY, pos) - world.getAmbientDarkness()`.
Our implementation used the raw `getLightLevel` without subtracting
`getAmbientDarkness()`. This caused two issues:

1. **Thunder / night-time sky darkening wasn't accounted for.**
   The block's `LIT` state is determined by `sky > threshold`, but
   `sky` is the raw value before darkening. The vanilla formula
   subtracts `getAmbientDarkness()` first, then clamps to [0, 15].
   Our version would over-report brightness on thunder nights,
   making the block stay lit when it shouldn't.

2. **No feedback for threshold cycles.** The user reported "I
   don't know how to test it." With default `THRESHOLD=0` and
   daytime sky=15, the block is lit, emits redstone 15, glows
   (luminance 15). This should be obvious. But the user clicked
   through thresholds expecting to see *something* change — and
   the only visible change is LIT transitioning on/off, which
   doesn't happen until the threshold crosses the current sky
   value. We add a chat message on cycle so the user gets
   feedback even when LIT doesn't change.

## Changes

1. **Use the vanilla formula**:
   ```java
   int rawSky = world.getLightLevel(LightType.SKY, pos);
   int ambient = world.getAmbientDarkness();
   int sky = Math.max(0, Math.min(15, rawSky - ambient));
   ```
   Then `shouldBeLit = sky > threshold`.

2. **Chat feedback on right-click**:
   `§a[DaylightDetector]§r Threshold set to 7 (current sky=15, lit=true)`.
   Tells the user the new threshold AND the current sky AND
   whether the block is currently lit. This is the "I don't know
   how to test" killer — the user can now read exactly what the
   block sees and what it's doing.

3. **Per-threshold visual** is out of scope for 1.0.14 (16
   additional textures is a lot). The chat message fills the
   feedback gap for now. A future 1.0.15 could add a "threshold
   indicator" texture (e.g. 4 buckets: 0-3, 4-7, 8-11, 12-15)
   but that's not blocking.

## Files changed

- `feature/daylight/DaylightDetectorBootstrap.java` — chat
  feedback, use vanilla formula
- `feature/daylight/DaylightDetectorLogic.java` — new helper
  `clampSky(int)` (clamps to 0-15 after subtracting darkness)
- `docs/features/11-daylight-detector-plus.md` — updated
- 2 new unit tests in `DaylightDetectorLogicTest`:
  - `clampSky_negativeClampedToZero`
  - `clampSky_over15ClampedTo15`
  - `clampSky_inRangeUnchanged`
- `gradle.properties` + `HermesMod.java` — version bump
- Smoke test in `JarResourcesTest` — assert the daylight detector
  blockstate JSON switches on `lit` for `lit=true` entries
  (already does)

## Files NEW (this plan)

This file: `docs/features/12-wireless-link-channels.md` documents
both the channels feature and the daylight detector fix.
