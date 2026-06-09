# Installing Hermes Mod

## Step 1 — Install Fabric Loader (if not already)

1. Download the Fabric Installer from
   [fabricmc.net/use](https://fabricmc.net/use).
2. Run it and select:
   - **Minecraft version:** 1.21.4
   - **Loader version:** 0.16.9 (or newer 0.16.x)
   - **Fabric API:** (we'll add this manually below)
3. Click **Install**. This adds a new "fabric-loader" profile to the
   Minecraft launcher.

## Step 2 — Install Fabric API

1. Download Fabric API for 1.21.4 from
   [modrinth.com/mod/fabric-api](https://modrinth.com/mod/fabric-api).
2. Drop the `fabric-api-...-1.21.4.jar` file into your `mods/`
   folder.

## Step 3 — Install Hermes Mod

### From the prebuilt jar

1. Take `hermesmod-1.0.0.jar` (delivered alongside this README).
2. Drop it into your Minecraft `mods/` folder. The path is usually:
   - **Windows:** `%APPDATA%\.minecraft\mods\`
   - **macOS:** `~/Library/Application Support/minecraft/mods/`
   - **Linux:** `~/.minecraft/mods/`

### From source

```bash
cd minecraft-mod
./gradlew build
# The jar is at build/libs/hermesmod-1.0.0.jar
cp build/libs/hermesmod-1.0.0.jar ~/.minecraft/mods/
```

## Step 4 — Launch

1. In the Minecraft launcher, select the **fabric-loader** profile.
2. Click **Play**.
3. The first launch will show the Fabric API banner; after that you
   should see the Hermes Mod banner in the log:
   ```
   [HermesMod v1.0.0] starting up — registering features:
   [HermesMod] all features registered
   ```

## Step 5 — Verify

1. Load a world.
2. Chop a tree — the leaves should fall within ~1–3 seconds.
3. Press `R` — the Player Radar should appear in the top-left.
4. Press `N` — the screen should immediately brighten (Night
   Vision).
5. Sneak + break a coal ore — the whole connected vein should drop.
6. Place a respawn anchor in the Nether with a glowstone in hand —
   it should charge with one click.

If any of these don't work, check the log (`latest.log` in your
`logs/` folder) for `[HermesMod]` messages.

## CurseForge packaging

To upload this mod to CurseForge, zip the contents of `build/libs/`
(`hermesmod-1.0.0.jar` and `hermesmod-1.0.0-sources.jar`) and submit
the zip as a release. The jar is self-contained — Fabric Loader
discovers it via `fabric.mod.json` inside the jar.
