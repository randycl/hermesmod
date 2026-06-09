# HermesMod — Crafting Recipe Spec

The mod has 13 items / block-as-items, none with recipes yet.
Fill in the spec below for each one. I'll convert your spec into
the JSON datapack files at `src/main/resources/data/hermesmod/recipe/`.

## Vanilla item shorthand

Use Minecraft's registry names. Common ones:

| Item               | id                       |
| ------------------ | ------------------------ |
| Any plank          | `minecraft:oak_planks` (also acacia, birch, dark_oak, jungle, mangrove, spruce, cherry, bamboo) |
| Iron ingot         | `minecraft:iron_ingot`   |
| Gold ingot         | `minecraft:gold_ingot`   |
| Diamond            | `minecraft:diamond`      |
| Redstone dust      | `minecraft:redstone`     |
| Redstone torch     | `minecraft:redstone_torch` |
| Redstone repeater  | `minecraft:repeater`     |
| Redstone comparator| `minecraft:comparator`   |
| Compass            | `minecraft:compass`      |
| Clock              | `minecraft:clock`        |
| Sponge             | `minecraft:sponge`       |
| Bucket             | `minecraft:bucket`       |
| Hopper             | `minecraft:hopper`       |
| Chest              | `minecraft:chest`        |
| Daylight detector  | `minecraft:daylight_detector` |
| Redstone lamp      | `minecraft:redstone_lamp` |
| Glass              | `minecraft:glass`        |
| Note block         | `minecraft:note_block`   |
| Ender pearl        | `minecraft:ender_pearl`  |
| Emerald            | `minecraft:emerald`      |
| Netherite ingot    | `minecraft:netherite_ingot` |
| Totem of undying   | `minecraft:totem_of_undying` |
| Heart of the sea   | `minecraft:heart_of_the_sea` |
| Ghast tear         | `minecraft:ghast_tear`   |
| Phantom membrane   | `minecraft:phantom_membrane` |
| Any log            | `minecraft:oak_log` (also all wood types) |
| Bricks             | `minecraft:bricks`       |
| Nether brick       | `minecraft:nether_brick` |
| Stone              | `minecraft:stone`        |
| Cobblestone        | `minecraft:cobblestone`  |
| Iron block         | `minecraft:iron_block`   |
| Gold block         | `minecraft:gold_block`   |
| Obsidian           | `minecraft:obsidian`     |

For shaped recipes, use a 3x3 grid. Use spaces for empty cells.
For shapeless, just list the items in any order.

---

## The 13 recipes

### 1. totem_of_keeping
Shaped 3x3

```
Diamond Compass Diamond
Emerald Totem of undying Emerald
Iron Ingot Obsidian Iron Ingot
```

Result count: 1
Notes:

### 2. ores_compass
Shaped 3x3

```
Gold Ingot Any log Gold Ingot 
Iron Ingot Compass Iron Ingot
Diamond Stone Diamond
```

Result count: 1
Notes:

### 3. magnet_ring
Shaped 3x3

```
Diamond Redstone Torch Diamond
Iron Ingot Compass Iron Ingot
Diamond Heart of the sea Diamond
```

Result count: 1
Notes:

### 4. tree_chopper_ring
Shaped 3x3

```
Any Log Diamond Any Log
Any Log . Any Log
Any Log Any Log Any Log
```

Result count: 1
Notes:

### 5. lava_sponge
Shaped 3x3

```
Diamond Sponge Diamond
Diamond Lava Bucket Diamond
Diamond Obsidian Diamond
```

Result count: 1
Notes:

### 6. item_sorter
Shaped 3x3

```
Iron Ingot Comparator Iron Ingot
Stone Chest Stone
Redstone Torch Ingot Hopper Redstone Torch
```

Result count: 1
Notes:

### 7. wireless_link
Shaped 3x3

```
Redstone Block Comparator Redstone Block
Iron Ingot Compass Iron Ingot
Iron Ingot Observer Iron Ingot
```

Result count: 1
Notes:

### 8. daylight_detector_plus
Shaped 3x3

```
Gold Ingot Repeater Gold Ingot
Copper Ingot Daylight Detector Copper Ingot
Diamond Comparator Diamond
```

Result count: 1
Notes:

### 9-13. logic_gate_and / or / xor / nand / nor
Shaped 3x3

```
Any Log Iron Nugget Any Log
Redstone . Redstone
Stone Stone Stone
```

Result count: 1
Notes (are all 5 the same? different?): 
These share a common pattern. Modify the center square with a vanilla item that matches the color of the block. You choose the item.

---

## Output format reminder

- Each recipe goes in `src/main/resources/data/hermesmod/recipe/<id>.json`
- I'll generate them as shaped (3x3) or shapeless depending on what you write
- The build will pick them up automatically — no Java code changes needed
- All recipes can be reloaded in-game with `/reload` (no restart)

Paste your recipes back as a chat message, or edit this file directly.
