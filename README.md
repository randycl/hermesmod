# Hermes Mod

A Fabric mod for **Minecraft 1.21.4** that bundles nine quality-of-life
and gameplay features into a single, drop-in mod jar.

## Features

| # | Feature                        | What it does                                                        |
|---|--------------------------------|---------------------------------------------------------------------|
| 1 | **Fast Leaf Decay**            | Leaves near broken logs decay in ~1-3s instead of 30s                |
| 2 | **Totem of Keeping**           | New single-use item that saves you from death (keeps you at 1 HP)   |
| 3 | **Ores Compass**               | New item that points to the nearest ore in a 64-block radius        |
| 4 | **Player Radar**               | Press `R` to show a HUD list of nearby players, sorted by distance  |
| 5 | **Night Vision Toggle**        | Press `N` to toggle a 10-min Night Vision effect (auto-refreshed)   |
| 6 | **Vein Miner**                 | Sneak + break an ore to break the whole connected vein (max 16)     |
| 7 | **Auto-Respawn Anchor**        | In the Nether, auto-uses 1 glowstone to charge respawn anchors      |
| 8 | **Item Magnet** *(1.0.6+)*     | Wearing the magnet ring pulls dropped items within 8 blocks toward you |
| 9 | **Lava Sponge** *(1.0.6+)*     | New block that absorbs lava in a 3×3×3 area, sneak+use to release  |
| 10 | **Wireless Redstone Link** *(1.0.8+)* | Two blocks (transmitter + receiver) mirror redstone power across 32 blocks |
| 11 | **Daylight Detector Plus** *(1.0.8+)* | Single block that emits redstone when sky light exceeds a threshold |

Each feature has its own JUnit-tested pure logic class and a Fabric-event
glue class. Per-feature docs live in `docs/features/`.

## Requirements

- Minecraft Java Edition **1.21.4**
- Fabric Loader **0.16.0 or newer**
- Fabric API **0.110.5+1.21.4 or newer** (matches the mod)
- Java 21 (recommended) or newer

## Installation (CurseForge / normal Fabric)

1. Install the [Fabric Loader](https://fabricmc.net) for Minecraft 1.21.4
   (if you don't already have it).
2. Make sure **Fabric API** is also installed in your `mods/` folder.
3. Drop `hermesmod-<version>.jar` into your Minecraft `mods/` folder.
4. Launch the game. You should see `[HermesMod v<version>] starting up`
   in the log.

## Build from source

```bash
cd minecraft-mod
./gradlew build
```

The compiled jar lands in `build/libs/hermesmod-<version>.jar`. Drop it
straight into your `mods/` folder.

## Test

```bash
./gradlew test
```

Runs all JUnit tests covering the pure-logic layer of every feature.
Currently 88 tests across 11 test classes (plus 3 smoke tests that
run only after a build).

## Layout

```
src/main/java/com/hermes/hermesmod/
  HermesMod.java               <- main entry point
  feature/
    leaves/        FastLeafDecay{Logic}
    totem/         TotemOfKeeping{Bootstrap,Item,Logic}
    ores/          OresCompass{Bootstrap,Item,Logic}
    radar/         PlayerRadar{Bootstrap,Logic}
    nightvision/   NightVision{Bootstrap,Logic}
    veinminer/     VeinMiner{Logic}
    respawn/       AutoRespawnAnchor{Bootstrap,Logic}
    magnet/        ItemMagnet{Logic}                    (1.0.6+)
    lavasponge/    LavaSponge{Block,BlockEntity,Logic}  (1.0.6+)
src/main/resources/
  fabric.mod.json
  assets/hermesmod/icon.png
src/test/java/com/hermes/hermesmod/feature/<each>/<Each>LogicTest.java
docs/PLAN.md
docs/INSTALL.md
docs/FEATURES.md
docs/features/01..09-*.md
```

## License

MIT. See `LICENSE`.
