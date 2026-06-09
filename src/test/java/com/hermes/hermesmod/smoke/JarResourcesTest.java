package com.hermes.hermesmod.smoke;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Tests that the built mod jar contains the expected resource files
 * (textures and model JSONs) for the two custom items.
 *
 * <p>These tests are <b>only enabled when a built jar exists</b>
 * (i.e. after a {@code ./gradlew build}). Running them in
 * {@code ./gradlew test} without a preceding build will skip them
 * silently — they're smoke tests, not unit tests.
 */
@EnabledIf("isJarPresent")
class JarResourcesTest {

    static boolean isJarPresent() {
        // Loom 1.8+ places the dev jar in build/devlibs/ and the
        // remapped/published jar in build/libs/. The smoke test
        // should pick up EITHER — if the user ran `gradle build`
        // the published jar will be at libs/, but if they only
        // ran `gradle jar` the dev jar will be at devlibs/.
        String cwd = System.getProperty("user.dir");
        for (String subdir : new String[]{"build/libs", "build/devlibs"}) {
            java.io.File dir = new java.io.File(cwd, subdir);
            if (!dir.isDirectory()) continue;
            for (java.io.File f : dir.listFiles()) {
                if (f.getName().startsWith("hermesmod-") && f.getName().endsWith(".jar")
                        && !f.getName().endsWith("-sources.jar")) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void jarContainsTotemTextureAndModel() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            assertNotNull(z.getEntry("assets/hermesmod/textures/item/totem_of_keeping.png"),
                    "totem texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/models/item/totem_of_keeping.json"),
                    "totem model must be in the jar");
            // Verify the model JSON references the texture correctly.
            ZipEntry e = z.getEntry("assets/hermesmod/models/item/totem_of_keeping.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                if (!body.contains("hermesmod:item/totem_of_keeping")) {
                    fail("totem model does not reference its texture: " + body);
                }
            }
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsCompassTextureAndModel() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            assertNotNull(z.getEntry("assets/hermesmod/textures/item/ores_compass.png"),
                    "compass texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/models/item/ores_compass.json"),
                    "compass model must be in the jar");
            // 1.21.4 requires an item model DEFINITION in items/ too.
            // Without this file the item shows the missing-model
            // purple/black checker pattern.
            assertNotNull(z.getEntry("assets/hermesmod/items/ores_compass.json"),
                    "compass item model DEFINITION (1.21.4 format) must be in the jar");
            ZipEntry e = z.getEntry("assets/hermesmod/items/ores_compass.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                if (!body.contains("\"model\"")) {
                    fail("compass item model definition does not have 'model' key: " + body);
                }
            }
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsMagnetRingResources() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            assertNotNull(z.getEntry("assets/hermesmod/textures/item/magnet_ring.png"));
            assertNotNull(z.getEntry("assets/hermesmod/models/item/magnet_ring.json"));
            assertNotNull(z.getEntry("assets/hermesmod/items/magnet_ring.json"),
                    "magnet ring item model DEFINITION (1.21.4 format) must be in the jar");
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsTreeChopperRingResources() throws Exception {
        // 1.0.25+: Tree Chopper Ring — wearable ring that breaks
        // the entire connected trunk of the same wood type when
        // the player breaks one log block. Same 1.21.4 item model
        // file shape as the magnet ring (texture + model + items/
        // definition).
        ZipFile z = openBuiltJar();
        try {
            assertNotNull(z.getEntry("assets/hermesmod/textures/item/tree_chopper_ring.png"),
                    "tree chopper ring texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/models/item/tree_chopper_ring.json"),
                    "tree chopper ring model must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/items/tree_chopper_ring.json"),
                    "tree chopper ring item model DEFINITION (1.21.4 format) must be in the jar");
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsLavaSpongeResources() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/lava_sponge.png"));
            assertNotNull(z.getEntry("assets/hermesmod/blockstates/lava_sponge.json"));
            // Lava sponge is a block, but its in-hand item form still
            // needs an item model definition in 1.21.4.
            assertNotNull(z.getEntry("assets/hermesmod/items/lava_sponge.json"),
                    "lava sponge item model DEFINITION (1.21.4 format) must be in the jar");
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsItemSorterResources() throws Exception {
        // 1.0.29: Item Sorter — block with a 2-slot GUI
        // (filter + buffer), a SidedInventory interface, and
        // two configuration toggles (ALLOW_NO_FILTER,
        // AUTO_FILTER_FROM_BUFFER). The block has FOUR
        // state properties: FILTERED, ALLOW_NO_FILTER,
        // AUTO_FILTER_FROM_BUFFER, and FACING. The
        // blockstate JSON is in multipart format (1.0.29
        // change, see the block-and-blockentity skill's
        // pitfall 9) because the variant count (2*2*2*6 =
        // 48) makes the `variants` format painful.
        ZipFile z = openBuiltJar();
        try {
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/item_sorter.png"),
                    "item sorter texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/blockstates/item_sorter.json"),
                    "item sorter blockstate must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/models/block/item_sorter.json"),
                    "item sorter block model must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/models/item/item_sorter.json"),
                    "item sorter item model must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/items/item_sorter.json"),
                    "item sorter item model DEFINITION (1.21.4 format) must be in the jar");
            // 1.0.29: the blockstate JSON is now in multipart
            // format. We just verify the apply rule exists
            // and references our model. We do NOT check for
            // "filtered=false" / "filtered=true" variants
            // because those strings are no longer present in
            // multipart format — the FILTERED property is in
            // the BlockState code but doesn't drive any
            // visual variant (1.0.29 design: all visual
            // states share the same cube_all model).
            ZipEntry e = z.getEntry("assets/hermesmod/blockstates/item_sorter.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                if (!body.contains("hermesmod:block/item_sorter")) {
                    fail("item sorter blockstate must reference the item_sorter model: " + body);
                }
            }
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsWirelessLinkResources() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            // 1.0.9+: transmitter and receiver have distinct textures.
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/wireless_link_transmitter.png"),
                    "wireless link TRANSMITTER texture must be in the jar");
            // 1.0.13+: transmitter has a "powered" variant
            // (POWER > 0) with a white inner core in the red LED
            // so the user can see when the transmitter is powered.
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/wireless_link_transmitter_powered.png"),
                    "wireless link TRANSMITTER-POWERED texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/wireless_link_receiver.png"),
                    "wireless link RECEIVER texture must be in the jar");
            // 1.0.12+: bound receiver has a distinct texture (green
            // center indicator) so the user can see when the binding
            // is active.
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/wireless_link_receiver_bound.png"),
                    "wireless link RECEIVER-BOUND texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/blockstates/wireless_link.json"));
            assertNotNull(z.getEntry("assets/hermesmod/items/wireless_link.json"),
                    "wireless link item model DEFINITION (1.21.4 format) must be in the jar");
            // 1.0.15..1.0.20: channel indicator sprite sheet + 16
            // overlay models. The 16-cell sprite sheet encoded
            // each channel value as 4 LED dots in binary. The
            // overlay models were thin planes on the north face
            // of the block, picked by the multipart blockstate
            // to give the player a glanceable visual of the
            // channel without reading chat.
            //
            // 1.0.21: REMOVED. The indicator models + sprite
            // sheet caused the missing-model purple/black
            // checker on this user's 1.21.4 setup, even after
            // three successive rewrites (1.0.17 cube-parent
            // textures, 1.0.18 empty-parent overlay plane,
            // 1.0.19 empty-parent full cube). The simpler
            // 1.0.21 design just uses the base receiver /
            // transmitter / bound / powered cube models. The
            // CHANNEL state property still exists on the block
            // and is still used functionally (auto-bind
            // filter, chat feedback on right-click), but no
            // longer drives the model.
            //
            // The 16 indicator models and the sprite sheet
            // MUST NOT be in the jar.
            for (int ch = 0; ch <= 15; ch++) {
                String entry = "assets/hermesmod/models/block/wireless_link_indicator_ch" + ch + ".json";
                assertNull(z.getEntry(entry),
                        "1.0.21: channel indicator model for ch=" + ch
                                + " must NOT be in the jar — they were removed to fix "
                                + "the missing-texture checker. Delete the file from "
                                + "src/main/resources/.");
            }
            assertNull(z.getEntry("assets/hermesmod/textures/block/wireless_link_channel_indicators.png"),
                    "1.0.21: channel indicator sprite sheet must NOT be in the jar — "
                            + "it was removed to fix the missing-texture checker. "
                            + "Delete the file from src/main/resources/.");
            // Blockstate JSON: 1.0.15 refactored from the giant
            // 1.0.14 `variants` format (1024 channel-keyed entries,
            // many of which pointed to identical models) to a
            // `multipart` format that combines a base cube with a
            // channel-indicator overlay. The file is much smaller
            // (~4 KB vs ~130 KB) and more maintainable.
            ZipEntry e = z.getEntry("assets/hermesmod/blockstates/wireless_link.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                if (!body.contains("wireless_link_transmitter")) {
                    fail("wireless link blockstate does not reference transmitter model: " + body);
                }
                if (!body.contains("wireless_link_transmitter_powered")) {
                    fail("wireless link blockstate does not reference transmitter_powered model: " + body);
                }
                if (!body.contains("wireless_link_receiver")) {
                    fail("wireless link blockstate does not reference receiver model: " + body);
                }
                if (!body.contains("wireless_link_receiver_bound")) {
                    fail("wireless link blockstate does not reference receiver_bound model: " + body);
                }
                if (!body.contains("\"multipart\"")) {
                    fail("1.0.15: wireless link blockstate should be in `multipart` format, "
                            + "but no 'multipart' key found in: " + body.substring(0, Math.min(200, body.length())));
                }
                // 1.0.29 regression guard. The previous version
                // used the yarn-1.21.4 range-form key
                //     "power|1-15": ""
                // in a multipart `when` clause. Vanilla's
                // MultipartWhen parser in some 1.21.4 modded
                // loaders rejects the `|`-range form in the
                // property name with
                //   "Unknown property 'power|1-15' on 'Block{hermesmod:wireless_link}'"
                // and the entire blockstate fails to load.
                // Every variant then falls through to the
                // purple/black missing-model checker. Pin the
                // absence of the range form so this regression
                // cannot ship again.
                //
                // We match on the specific JSON-shape: a
                // quoted key containing `|N-M` (a `|` between
                // digits / digit-dash-digit). Plain `|`
                // characters in a docstring are fine; only the
                // range-form property name is the problem.
                java.util.regex.Pattern rangeFormKey =
                        java.util.regex.Pattern.compile(
                                "\"\\s*[a-zA-Z_][\\w]*\\|[0-9]+(?:-[0-9]+)?\\s*\"\\s*:");
                java.util.regex.Matcher m = rangeFormKey.matcher(body);
                if (m.find()) {
                    fail("1.0.29: wireless link blockstate must not use the '|' "
                            + "range form in a multipart when key (e.g. \"power|1-15\"). "
                            + "Found: " + m.group()
                            + " — enumerate the 15 power values explicitly. Body: " + body);
                }
                // 1.0.29: each of the 15 non-zero POWER values
                // (1..15) must appear as a literal "power": "N"
                // entry, pointing at the powered-transmitter
                // model. This pins the fix.
                for (int p = 1; p <= 15; p++) {
                    String needle = "\"power\": \"" + p + "\"";
                    if (!body.contains(needle)) {
                        fail("1.0.29: wireless link blockstate must explicitly enumerate "
                                + "power=" + p + " (no '|' range form). Missing entry: " + needle
                                + ". Body: " + body);
                    }
                }
                // 1.0.15: each of the 16 channel values must be
                // referenced by exactly one `apply` in the multipart
                // definition. If a future refactor drops one, the
                // player would see a missing-model checker on the
                // north face for that channel.
                //
                // 1.0.21: dropped the visual channel indicator.
                // The blockstate is now just 4 base-cube rules
                // (transmitter/bound/power), no channel overlay.
                // The CHANNEL state property still exists on the
                // block and is still used functionally (auto-bind
                // filter, chat feedback on right-click), but no
                // longer drives the model. The 16 indicator models
                // and the sprite sheet were deleted.
                //
                // 1.0.21: ensure the blockstate is in `multipart`
                // format (or `variants` if a future refactor
                // switches). Either way, the 4 base models
                // (receiver / receiver_bound / transmitter /
                // transmitter_powered) must be referenced.
                for (String needle : new String[]{
                        "wireless_link_transmitter",
                        "wireless_link_transmitter_powered",
                        "wireless_link_receiver",
                        "wireless_link_receiver_bound",
                }) {
                    if (!body.contains(needle)) {
                        fail("wireless link blockstate should reference " + needle
                                + " model, but it was not found. Body: "
                                + body.substring(0, Math.min(300, body.length())));
                    }
                }
                // 1.0.21: the channel indicator models must NOT be
                // referenced. If a future refactor accidentally
                // re-adds them, this test fails before the broken
                // models can ship.
                for (int ch = 0; ch <= 15; ch++) {
                    String needle = "wireless_link_indicator_ch" + ch;
                    if (body.contains(needle)) {
                        fail("1.0.21: wireless_link blockstate must not reference "
                                + "'" + needle + "' — channel indicator models were "
                                + "removed in 1.0.21 to fix the missing-texture "
                                + "checker. If you re-add them, also re-add the "
                                + "model files and texture.");
                    }
                }
            }
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsDaylightDetectorPlusResources() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            // 1.0.9+: lit and unlit have distinct textures.
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/daylight_detector_plus_off.png"),
                    "daylight detector OFF texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/textures/block/daylight_detector_plus_lit.png"),
                    "daylight detector LIT texture must be in the jar");
            assertNotNull(z.getEntry("assets/hermesmod/blockstates/daylight_detector_plus.json"));
            assertNotNull(z.getEntry("assets/hermesmod/items/daylight_detector_plus.json"),
                    "daylight detector item model DEFINITION (1.21.4 format) must be in the jar");
            // Blockstate JSON must switch on the LIT property.
            ZipEntry e = z.getEntry("assets/hermesmod/blockstates/daylight_detector_plus.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                if (!body.contains("daylight_detector_plus_lit")) {
                    fail("daylight detector blockstate does not reference lit model: " + body);
                }
                if (!body.contains("daylight_detector_plus_off")) {
                    fail("daylight detector blockstate does not reference off model: " + body);
                }
            }
        } finally {
            z.close();
        }
    }

    @Test
    void jarContainsLogicGatesResources() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            for (String name : new String[]{"and", "or", "xor", "nand", "nor"}) {
                assertNotNull(z.getEntry("assets/hermesmod/blockstates/logic_gate_" + name + ".json"),
                        "logic_gate_" + name + " blockstate must be in the jar");
                assertNotNull(z.getEntry("assets/hermesmod/models/block/logic_gate_" + name + ".json"),
                        "logic_gate_" + name + " model must be in the jar");
                assertNotNull(z.getEntry("assets/hermesmod/items/logic_gate_" + name + ".json"),
                        "logic_gate_" + name + " item model definition must be in the jar");
                assertNotNull(z.getEntry("assets/hermesmod/textures/block/logic_gate_" + name + ".png"),
                        "logic_gate_" + name + " texture must be in the jar");
            }
        } finally {
            z.close();
        }
    }

    @Test
    void fabricModJsonHasModId() throws Exception {
        ZipFile z = openBuiltJar();
        try {
            ZipEntry e = z.getEntry("fabric.mod.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                if (!body.contains("\"id\": \"hermesmod\"")) {
                    fail("fabric.mod.json is missing mod id: " + body);
                }
            }
        } finally {
            z.close();
        }
    }

    @Test
    void langHasAllItemDisplayNames() throws Exception {
        // Every custom item needs an entry in lang/en_us.json or it
        // shows up in the inventory as the raw key (e.g. "item.hermesmod.magnet_ring"
        // instead of "Magnet Ring"). 1.0.11 caught a missing
        // magnet_ring entry — this test pins the full set so a
        // future add-an-item change doesn't forget the lang.
        ZipFile z = openBuiltJar();
        try {
            ZipEntry e = z.getEntry("assets/hermesmod/lang/en_us.json");
            try (InputStream in = z.getInputStream(e)) {
                String body = new String(in.readAllBytes());
                for (String id : new String[]{
                        "totem_of_keeping",
                        "ores_compass",
                        "magnet_ring",
                        "tree_chopper_ring",
                        "lava_sponge",
                        "item_sorter",
                        "wireless_link",
                        "daylight_detector_plus",
                        "logic_gate_and",
                        "logic_gate_or",
                        "logic_gate_xor",
                        "logic_gate_nand",
                        "logic_gate_nor",
                }) {
                    String key = "\"item.hermesmod." + id + "\"";
                    if (!body.contains(key)) {
                        fail("lang/en_us.json is missing item key: " + key);
                    }
                }
            }
        } finally {
            z.close();
        }
    }

    private static ZipFile openBuiltJar() throws Exception {
        // Loom 1.8+ puts the dev jar in build/devlibs/ and the
        // remapped jar in build/libs/. Look in both, and pick the
        // NEWEST jar (by lastModified) so we always test the most
        // recent build even if older jars are still on disk.
        String cwd = System.getProperty("user.dir");
        java.io.File best = null;
        for (String subdir : new String[]{"build/libs", "build/devlibs"}) {
            java.io.File dir = new java.io.File(cwd, subdir);
            if (!dir.isDirectory()) continue;
            for (java.io.File f : dir.listFiles()) {
                if (f.getName().startsWith("hermesmod-") && f.getName().endsWith(".jar")
                        && !f.getName().endsWith("-sources.jar")) {
                    if (best == null || f.lastModified() > best.lastModified()) {
                        best = f;
                    }
                }
            }
        }
        if (best != null) {
            return new ZipFile(best);
        }
        fail("No built jar found in build/libs/ or build/devlibs/");
        return null;
    }
}
