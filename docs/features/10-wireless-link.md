# Feature 10 — Wireless Redstone Link

## What it does

A new block, **Wireless Link** (`hermesmod:wireless_link`). Place
two of them. Right-click one to make it a **transmitter** (red
center indicator on metallic panel), then either sneak+use the
second one OR just place the second block within 32 blocks of
the transmitter — the receiver **auto-binds** to the nearest
transmitter on the **same channel** (1.0.14+) on every tick. Any
redstone power the transmitter receives (level 0-15) is mirrored
on the receiver.

The block has distinct visuals for each mode:
- **Transmitter** (red center): sensor, samples incoming power
- **Receiver, unbound** (blue center): waiting for a transmitter
- **Receiver, bound** (green center): connected to a transmitter,
  forwarding its POWER value to adjacent redstone components

## How to use

**Simplest workflow** (1.0.12+):
1. Place block A → receiver (blue)
2. Place block B anywhere within 32 blocks, right-click B → transmitter (red)
3. Within ~1 second, A's center turns **green** (BOUND=true) — auto-bind succeeded
4. Power B with a lever/dust; A emits the same power to whatever it's next to

**Manual bind** (for specific pre-pairing):
- Right-click A to make it a receiver
- Right-click B to make it a transmitter
- Sneak+use A (or sneak+use B) → binds them explicitly

**Multiple receivers per transmitter**: a transmitter broadcasts
to ALL receivers within range on the same channel. Just place
more receivers and they'll all auto-bind to the same transmitter
(each receiver binds to its own nearest one, so if you have
multiple transmitters on different channels, receivers will pick
the one on the matching channel).

## Channels (1.0.14+) — tiling multiple links

The block has a fourth state property, `CHANNEL` (int 0-15).
**Right-click cycles the channel 0→1→…→15→0** in addition to
toggling the transmitter/receiver mode. The auto-bind logic
**only pairs receivers to transmitters on the same channel**.

This solves the tiling problem: place multiple transmitter +
receiver pairs in close proximity (e.g. an 8x8 grid of
alternating pairs), set each pair to a different channel, and
they no longer cross-bind.

```
+---+---+---+---+      Channel 0: A -> A'    (binds)
| A | B | C | D |      Channel 1: B -> B'    (binds)
+---+---+---+---+      Channel 2: C -> C'    (binds)
| A'| B'| C'| D'|      Channel 3: D -> D'    (binds)
+---+---+---+---+
```

Without channels, all four receivers in the example above would
auto-bind to whichever transmitter was nearest, scrambling the
wiring. With channels, each receiver binds to its intended
transmitter even though they're physically interleaved.

**Default channel is 0 for both modes.** A new block on default
channel 0 will auto-bind to any other default-channel block in
range — this is the "1.0.13 behavior" baseline. The channel
feature is opt-in.

**Chat feedback**: when you right-click, the nearest player
receives a chat message: `§a[WirelessLink]§r Channel set to 7
(transmitter)`. Channel cycling has no visual cue on the block
itself (all channel variants share the same texture); the chat
message is the only feedback.

## Tuning constants

| Constant | Value | Meaning |
|---|---|---|
| `MAX_RANGE`        | 32 blocks  | Chebyshev distance between paired blocks |
| `MAX_RANGE_SQUARED`| 1024       | Squared range, for fast distance comparison |
| `MIN_CHANNEL`      | 0          | Default channel for new blocks |
| `MAX_CHANNEL`      | 15         | 16 channels total (0-15) |

## Modes

The block has four state properties:

- `TRANSMITTER` (boolean) — false = receiver (default), true = transmitter
- `POWER` (int 0-15) — current power level
- `BOUND` (boolean) — receiver has a paired transmitter
- `CHANNEL` (int 0-15) — channel identity (1.0.14+); auto-bind
  only matches on the same channel

## How it works

1. **Block registration**: `Registry.register(Registries.BLOCK, ...)`
   in `WirelessLinkBootstrap.register()`. The block class extends
   `BlockWithEntity` to support the per-tick logic.
2. **BlockEntity**: stores the position of the paired transmitter
   (for receivers). Persists to NBT so bindings survive chunk
   reloads. The **BE constructor calls `onLoaded(this)`** to
   register itself in the in-memory tick set (without this, the
   per-tick loop iterates an empty set and nothing happens).
3. **Right-click (not sneaking)**: toggles the `TRANSMITTER`
   property AND cycles the `CHANNEL` (1.0.14+). Both
   actions are independent — toggling mode doesn't reset
   the channel.
4. **Sneak+use** (1.0.12+): bind to nearest partner on the same
   channel, regardless of whether this block is a transmitter
   or a receiver.
5. **Per-tick** (in-memory set iteration):
   - **Transmitter**: queries all 6 neighbor blocks for emitted
     redstone power, sets `POWER` to the max, marks dirty.
     The `Direction` arg must be `dir.getOpposite()` of the
     offset — see "Power-detection direction" below.
     **1.0.12+: the transmitter does NOT emit** (only the
     receiver does) to avoid a feedback loop.
   - **Receiver** (1.0.12+ auto-bind, 1.0.14+ channel-filtered):
     if `pairPos == null`, scans the 32-block chebyshev radius
     for the nearest transmitter on the **same channel** and
     binds to it. Then reads the paired transmitter's `POWER`,
     sets its own `POWER` to match. If the paired transmitter
     is gone (broken, chunk unloaded, channel changed), clears
     the pair so the auto-bind can find a new one next tick.
6. **Emission** (1.0.12+): `emitsRedstonePower()` and
   `getWeakRedstonePower()`/`getStrongRedstonePower()` return
   the current `POWER` value **ONLY when `TRANSMITTER=false`**.
   The receiver is the only thing that drives downstream
   redstone components; the transmitter is a sensor.
7. **Drop on break**: `onStateReplaced` is overridden to spawn a
   fresh `ItemEntity(BLOCK)`. Without this, breaking the block
   drops nothing (1.20.5+ default for BlockWithEntity).

### Power-detection direction (1.0.11+)

The transmitter's per-tick call is:

```java
for (Direction dir : Direction.values()) {
    BlockPos nbr = pos.offset(dir);
    int w = world.getEmittedRedstonePower(nbr, dir.getOpposite());
    if (w > power) power = w;
}
```

The `Direction` arg to `getEmittedRedstonePower` is "the
direction the power is flowing toward". To ask "what does the
lever deliver to me?" you point the direction BACK at yourself
(`dir.getOpposite()`). Using the forward `dir` was the
silent-bug-that-made-the-link-seem-dead — the lever emits
toward the wire, not away from it, so the wrong direction
always reads 0.

Equivalent shortcut: `world.getReceivedRedstonePower(selfPos)`
returns the max weak redstone power being delivered to the
block, summed across all 6 directions.

### Feedback loop fix (1.0.12+)

Before 1.0.12 the transmitter's `emitsRedstonePower` returned
`state.get(POWER) > 0`, so a powered transmitter emitted
redstone into the wire/dust between it and the source. The
dust then re-emitted that power, and the transmitter read its
own emission back, forming a feedback loop:

```
lever (15) → dust → transmitter emits 15 → dust re-emits 15
            → transmitter reads 15 → stays powered
```

The fix: `emitsRedstonePower` returns
`!state.get(TRANSMITTER) && state.get(POWER) > 0`. The
transmitter is a sensor only. This is the fix for "once
powered it stays powered even after the source is removed".

### Auto-bind (1.0.12+)

A receiver's per-tick handler, when it sees `pairPos == null`,
scans the full 32-block chebyshev radius for the nearest
transmitter and binds to it. This means:

- The user just places blocks within range — no sneak+use
  needed.
- If a bound transmitter is broken, the next tick the
  receiver clears its pair and re-binds to a new one
  (if any is in range on the same channel).
- Multiple receivers per transmitter just work — they each
  auto-bind to the nearest one on the same channel.

The auto-bind plays a brief `BLOCK_BEACON_ACTIVATE` sound when
it succeeds, so the user hears the connection happen.

### Channel filter (1.0.14+)

Auto-bind checks `state.get(CHANNEL) == myChannel` before
considering a transmitter. The `findNearestTransmitter` helper
takes a `channel` parameter; pass `-1` to disable filtering.
A receiver on channel 3 will never auto-bind to a transmitter
on channel 0, even if the channel 0 transmitter is closer.

If the user changes the receiver's channel after it's already
bound (via right-click cycling), the binding becomes stale —
on the next tick, the receiver sees the mismatch, clears the
pair, and re-binds to a matching transmitter if one is in
range on the new channel.

## Files

- `feature/wireless/WirelessLinkLogic.java` — pure logic
  (range check, power clamp, pair-id packing, channel cycle/filter)
- `feature/wireless/WirelessLinkBootstrap.java` — Fabric wiring
  (block, block entity, in-memory BE tracker, per-tick handler,
  drop-on-break, BlockItem, ITEM_MODEL, variant textures,
  feedback-loop-safe emission, auto-bind, manual bind from
  either mode, channel cycling and channel filter)

## Tests

- `WirelessLinkLogicTest` — 32 tests covering: range constant,
  within-range (3D chebyshev), out-of-range, squared distance,
  negative coords, max-range boundary, pair-id uniqueness, pair-id
  stability, pair-id collision check (99×99 distinct ids),
  power-level clamping, receiver copies transmitter power,
  receiver does not copy when out of range, transmitter takes
  max-neighbor power, transmitter uses `dir.getOpposite()` for
  power query (1.0.11 direction fix), transmitter does NOT emit
  power (1.0.12 feedback-loop fix), receiver auto-binds to
  nearest transmitter (1.0.12 UX), channel range constants,
  channel cycle (1.0.14+), channel-match helpers, channel
  filter in auto-bind, distance wins among same-channel
  transmitters, no-match returns null.
