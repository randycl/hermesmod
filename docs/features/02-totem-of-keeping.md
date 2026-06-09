# Feature 2 — Totem of Keeping

## What it does

A new single-use item, **Totem of Keeping**, registered as
`hermesmod:totem_of_keeping`. When the holder would die (HP ≤ 0.5),
the totem is consumed and the holder is restored to 1 HP with
absorption II for 30 seconds and slowness I for 3 seconds. A title
"TOTEM SAVED" flashes on screen with a chat message reporting the
coordinates of the save.

## How it works

The mod hooks `ServerLivingEntityEvents.ALLOW_DEATH` — the modern
1.21.4 replacement for the removed `LivingHurtCallback`. The hook
fires for every entity that's about to die, including from damage
sources that bypass other callbacks (void, /kill, etc.).

1. The mod registers a `ALLOW_DEATH` listener.
2. When a `ServerPlayerEntity` is about to die, the listener checks
   the inventory for a `totem_of_keeping`.
3. If found: the totem is decremented, HP is set to 1, absorption II
   (30s) and slowness I (3s) are applied, the player gets a
   "TOTEM SAVED" title and a chat message reporting the save
   coordinates, and the death event is **cancelled** by returning
   `false`.
4. A per-tick health check (≤ 0.5 HP) is also registered as a
   backstop for the rare case where a damage source bypasses the
   death event entirely.

The activation logic (`TotemLogic.shouldConsume`) is **pure** and
fully tested — it takes (currentHp, incomingDamage, totemCount) and
returns whether the totem should fire.

## Why ALLOW_DEATH instead of a damage-event hook?

`LivingHurtCallback` was removed in 1.21.4's Fabric API. The
recommended replacement for "save from death" mechanics is
`ServerLivingEntityEvents.ALLOW_DEATH`, which fires for every
fatal-damage event, including damage sources that bypass other
callbacks (void, /kill, modded instant-kill, etc.).

The Fabric documentation explicitly says: "It's assumed that the
listener will do something to prevent this, for example, if the
entity is a player: ... setting their health to 20.0". Our
listener sets HP to 1 (the player keeps the totem's signature
"almost dead but still alive" effect) and consumes the totem.

## Tunable parameters

| Field                      | Default | Meaning                                |
|----------------------------|---------|----------------------------------------|
| `SAVED_HP`                 | 1.0     | HP the holder is reset to              |
| `ABSORPTION_LEVEL`         | 2       | Absorption level (golden-heart count)  |
| `ABSORPTION_TICKS`         | 600     | Absorption duration (30 seconds)       |
| `SLOWNESS_TICKS`           | 60      | Slowness duration (3 seconds)          |

## Test coverage

`TotemLogicTest` covers: lethal damage activates, non-lethal doesn't,
no totem in inventory doesn't, exact-zero damage does (because HP
"≤ 0" counts as fatal), and zero damage never fires. Also tests
position formatting and the title/subtitle strings.

## Files

- `feature/totem/TotemLogic.java` — pure decision logic
- `feature/totem/TotemOfKeepingItem.java` — the custom item
- `feature/totem/TotemOfKeepingBootstrap.java` — Fabric registration
  + `ALLOW_DEATH` listener + backstop tick
- `feature/totem/TotemLogicTest.java` — JUnit

## A note on Minecraft 1.21.4's Item constructor

The `Item` constructor in 1.21.4 throws an
`NullPointerException("Item id not set")` unless
`Item.Settings.registryKey(RegistryKey.of(RegistryKeys.ITEM, id))`
is called. We comply by setting the registry key on the Settings
**and** by building the Item inside `register()` (so the constructor
runs only after Minecraft's registry bootstrap, not at class-load
time).
