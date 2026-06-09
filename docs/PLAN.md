# Hermes Mod — Fabric Minecraft Mod Implementation Plan

> **For Hermes:** Build a Fabric mod for Minecraft 1.21.4 (Java Edition) with
> at least 5 well-documented, testable features. Deliver as a `.jar` ready for
> the CurseForge `mods/` folder.

**Goal:** Produce a working Fabric mod that adds Quality-of-Life and
gameplay features to Minecraft 1.21.4, fully documented, tested, and
delivered as a CurseForge-installable `.jar`.

**Architecture:** Standard Fabric mod with a single main entrypoint,
mixin-free implementation using Fabric API events and registries. Item/block
registries via `DeferredRegister`. Features are isolated into their own
package (`feature.<name>`) with a JUnit test covering each.

**Tech Stack:**

- Minecraft `1.21.4`
- Fabric Loader `0.16.9` + Fabric API `0.110.5+1.21.4`
- Java 21 (Gradle toolchain)
- Gradle 8.10 with Fabric Loom `1.8-SNAPSHOT`
- Yarn mappings `1.21.4+build.1`
- JUnit 5 for unit tests
- License: MIT

**Mod Coordinates:**

- id: `hermesmod`
- name: `Hermes Mod`
- version: `1.0.0`
- author: `Hermes`
- description: `Quality-of-life and gameplay features: fast leaf decay,
  totem of keeping, ores compass, player radar, night vision toggle, vein miner,
  auto-respawn anchor.`

---

## Features (5+)

1. **Fast Leaf Decay** — leaves around broken trees decay quickly.
2. **Totem of Keeping** — new item that keeps you at 1 HP on death, consumed
   once and dropped on death with death coordinates.
3. **Ores Compass** — new item that points to the nearest ore of a configured
   type in a 64-block radius, updates every 2 seconds.
4. **Player Radar** — keybind cycles a HUD that lists nearby players in a
   configurable radius, sorted by distance.
5. **Night Vision Toggle** — keybind toggles a long-duration night-vision
   status effect on the player (default 10 minutes, refreshable).
6. **Vein Miner** — sneak + break an ore; breaks the whole connected vein
   (cap 16 blocks) of the same block type.
7. **Auto-Respawn Anchor** — placing a respawn anchor in the Nether auto-uses
   the cheapest charge so the anchor never "expires" unexpectedly.

> The 5+ requirement is comfortably exceeded (7 features). Each feature
> lives in its own subpackage under `com.hermes.hermesmod.feature.<name>`
> with documentation, registration, and at least one JUnit test.

---

## Task Structure

### Task 1: Scaffold Gradle Fabric project

**Files:**
- `settings.gradle`
- `build.gradle`
- `gradle.properties`
- `gradle/wrapper/gradle-wrapper.properties`
- `gradlew`, `gradlew.bat`
- `.gitignore`

**Steps:**

1. Create `settings.gradle` with `pluginManagement` + `include "minecraft"`
2. Create `build.gradle` with Fabric Loom plugin, minecraft, mappings, mod
   config, repositories (mavenCentral + fabricmc), dependencies (fabric-api,
   minecraft), Java 21 toolchain, and JUnit test config.
3. Create `gradle.properties` with mod id, version, mc version, yarn build.
4. Generate Gradle wrapper (`gradle wrapper --gradle-version 8.10`).
5. Verify: `./gradlew tasks` runs.

---

### Task 2: Create main mod class & entrypoint

**Files:**
- `src/main/java/com/hermes/hermesmod/HermesMod.java`
- `src/main/resources/fabric.mod.json`
- `src/main/resources/assets/hermesmod/icon.png` (16x16 placeholder)
- `src/main/resources/assets/hermesmod/lang/en_us.json`

**Steps:**

1. Implement `HermesMod implements ModInitializer` that logs "Hermes Mod
   loaded" with the mod version.
2. Write `fabric.mod.json` with id `hermesmod`, name, version 1.0.0,
   environment `*`, entrypoints `main`, mixins `[]`, depends on fabric-api.
3. Create a 16x16 placeholder icon (purple square) — generated programmatically.
4. Create `en_us.json` with all feature names.
5. Test: `./gradlew build` produces a jar with `fabric.mod.json` inside.

---

### Task 3: Feature 1 — Fast Leaf Decay

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/leaves/FastLeafDecay.java`
- `src/test/java/com/hermes/hermesmod/feature/leaves/FastLeafDecayTest.java`
- `docs/features/01-fast-leaf-decay.md`

**Behavior:** when a log is broken, leaves within a 6-block radius decay
over the next ~2 seconds. Implemented via per-tick server-side decay with
a 4% chance per leaf per tick until a configurable max ticks.

**Steps:**

1. Register `BlockBreakCallback`. On log break, queue leaf positions.
2. Server tick handler picks a queue, decrements one leaf's distance state.
3. Schedule via `ServerTickEvents.END_SERVER_TICK`.
4. Unit test: queue logic drops a queued position after N ticks.
5. Document in `docs/features/01-fast-leaf-decay.md`.

---

### Task 4: Feature 2 — Totem of Keeping

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/totem/TotemOfKeeping.java`
- `src/main/java/com/hermes/hermesmod/feature/totem/TotemOfKeepingItem.java`
- `src/main/java/com/hermes/hermesmod/feature/totem/ModItems.java`
- `src/test/java/com/hermes/hermesmod/feature/totem/TotemOfKeepingTest.java`
- `docs/features/02-totem-of-keeping.md`

**Behavior:** new item. On fatal damage in inventory, consume one and set
HP to 1.0 with absorption II for 30s. On death, drop a written book with
`Death saved by Totem of Keeping at X,Y,Z`.

**Steps:**

1. Register item in `ModItems` via `DeferredRegister.Items`.
2. Implement `TotemOfKeepingItem extends Item` with settings.
3. Hook `LivingHurtCallback` to detect fatal damage and apply keep effect.
4. Unit test: pure logic function `shouldConsume(health, dmg) -> bool`.
5. Document.

---

### Task 5: Feature 3 — Ores Compass

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/ores/OresCompassItem.java`
- `src/main/java/com/hermes/hermesmod/feature/ores/OresCompass.java`
- `src/main/java/com/hermes/hermesmod/feature/ores/ModOreTargets.java`
- `src/test/java/com/hermes/hermesmod/feature/ores/OresCompassTest.java`
- `docs/features/03-ores-compass.md`

**Behavior:** new item. While in inventory, points the player toward the
nearest configured ore in a 64-block sphere. Update every 2 seconds.
Supported ores: `diamond_ore`, `deepslate_diamond_ore`, `ancient_debris`,
`emerald_ore`, `gold_ore`. Pure-Java nearest-ore function tested.

**Steps:**

1. Register item.
2. Implement pure `findNearestOre(origin, world, target, radius) -> BlockPos`.
3. Hook `ServerTickEvents.END_SERVER_TICK` to update pointer state.
4. Unit test: nearest-ore selection with a fixed list of candidate positions.
5. Document.

---

### Task 6: Feature 4 — Player Radar

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/radar/PlayerRadar.java`
- `src/main/java/com/hermes/hermesmod/feature/radar/RadarKeybinds.java`
- `src/main/java/com/hermes/hermesmod/feature/radar/RadarHud.java`
- `src/test/java/com/hermes/hermesmod/feature/radar/PlayerRadarTest.java`
- `docs/features/04-player-radar.md`

**Behavior:** keybind `R` (default) toggles a HUD overlay listing players
in a 200-block radius, sorted by distance, max 5 entries.

**Steps:**

1. Register keybind via `KeyBindingHelper` in `RadarKeybinds`.
2. Server-side `findNearbyPlayers` pure function (testable).
3. `RadarHud` renders text overlay using `DrawContext` in
   `HudRenderCallback`.
4. Unit test: `findNearbyPlayers` sorts + caps at 5.
5. Document.

---

### Task 7: Feature 5 — Night Vision Toggle

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/nightvision/NightVisionToggle.java`
- `src/main/java/com/hermes/hermesmod/feature/nightvision/NightVisionKeybinds.java`
- `src/test/java/com/hermes/hermesmod/feature/nightvision/NightVisionToggleTest.java`
- `docs/features/05-night-vision-toggle.md`

**Behavior:** keybind `N` toggles a 10-minute night-vision status effect
on the local player. When the effect is about to expire (under 30s left)
auto-refreshes.

**Steps:**

1. Register keybind.
2. Implement `toggle(player)` and `refresh(player)` pure helpers.
3. Hook `ClientTickEvents.END_CLIENT_TICK` for toggle.
4. Hook `ServerTickEvents` for auto-refresh.
5. Unit test: toggle on/off cycle & refresh threshold.
6. Document.

---

### Task 8: Feature 6 — Vein Miner

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/veinminer/VeinMiner.java`
- `src/main/java/com/hermes/hermesmod/feature/veinminer/VeinMinerConfig.java`
- `src/test/java/com/hermes/hermesmod/feature/veinminer/VeinMinerTest.java`
- `docs/features/06-vein-miner.md`

**Behavior:** when a player sneaks and breaks an ore, the mod breaks all
connected blocks of the same type up to 16 blocks. Implemented with BFS
over a `Set<BlockPos>` capped at `MAX_VEIN_SIZE`.

**Steps:**

1. Implement pure BFS `findVein(origin, world, predicate, max) -> Set<BlockPos>`.
2. Hook `PlayerBlockBreakEvents.AFTER` for sneak+ore break.
3. Server-side: break blocks in the vein (drop loot via `Block.dropStacks`).
4. Unit test: BFS capped, correct type, correct boundary cases.
5. Document.

---

### Task 9: Feature 7 — Auto-Respawn Anchor

**Files:**
- `src/main/java/com/hermes/hermesmod/feature/respawn/AutoRespawnAnchor.java`
- `src/test/java/com/hermes/hermesmod/feature/respawn/AutoRespawnAnchorTest.java`
- `docs/features/07-auto-respawn-anchor.md`

**Behavior:** when a player places a respawn anchor in the Nether, the mod
auto-uses the cheapest charge (1 glowstone) to set the spawn. Skips if the
anchor is already charged.

**Steps:**

1. Pure helper `needsCharge(anchor) -> boolean` and `chargeCost()`.
2. Hook `BlockPlaceCallback` (server) for respawn anchor + nether.
3. Add a `ServerTickEvents` check: re-set spawn every 5 seconds if below
   threshold and the player is in the Nether with a placed anchor nearby.
4. Unit test: charge-cost logic and "is in nether" check.
5. Document.

---

### Task 10: README, .gitignore, build & deliver

**Files:**
- `README.md`
- `.gitignore`
- `LICENSE` (MIT)
- `docs/INSTALL.md`
- `docs/FEATURES.md` (index of feature docs)

**Steps:**

1. Write top-level `README.md` summarizing features & build.
2. Add `.gitignore` for `.gradle/`, `build/`, `run/`, `out/`, `*.iml`,
   `.idea/`, `classes/`.
3. Run `./gradlew clean build` to produce the mod jar in `build/libs/`.
4. Inspect the jar: ensure `fabric.mod.json` and the main class are present.
5. Copy the jar to a known delivery path and document in `docs/INSTALL.md`.
6. Final commit.

---

## Verification

- `./gradlew build` exits 0.
- `build/libs/hermesmod-1.0.0.jar` exists.
- `unzip -l <jar>` shows `fabric.mod.json`, `assets/hermesmod/icon.png`,
  `com/hermes/hermesmod/HermesMod.class`.
- `./gradlew test` runs all JUnit tests, all pass.
- `docs/FEATURES.md` lists all 7 features with links to per-feature docs.

## Notes

- No mixins; this keeps the mod source-only and Fabric-version-portable.
- Tests focus on pure functions (BFS, nearest-ore selection, charge logic)
  rather than game-state mutation, which is impossible to run in plain JUnit.
- The mod is **singleplayer + multiplayer-safe**: no client-only gameplay
  logic, no exploit of network trust.
