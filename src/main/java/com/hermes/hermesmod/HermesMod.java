package com.hermes.hermesmod;

import com.hermes.hermesmod.feature.daylight.DaylightDetectorBootstrap;
import com.hermes.hermesmod.feature.leaves.FastLeafDecay;
import com.hermes.hermesmod.feature.lavasponge.LavaSpongeBootstrap;
import com.hermes.hermesmod.feature.magnet.ItemMagnetBootstrap;
import com.hermes.hermesmod.feature.nightvision.NightVisionBootstrap;
import com.hermes.hermesmod.feature.ores.OresCompassBootstrap;
import com.hermes.hermesmod.feature.itemsorter.ItemSorterBootstrap;
import com.hermes.hermesmod.feature.radar.PlayerRadarBootstrap;
import com.hermes.hermesmod.feature.redstone.LogicGatesBootstrap;
import com.hermes.hermesmod.feature.respawn.AutoRespawnAnchorBootstrap;
import com.hermes.hermesmod.feature.totem.TotemOfKeepingBootstrap;
import com.hermes.hermesmod.feature.treechopper.TreeChopperBootstrap;
import com.hermes.hermesmod.feature.veinminer.VeinMiner;
import com.hermes.hermesmod.feature.wireless.WirelessLinkBootstrap;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Hermes Mod — main entry point.
 *
 * <p>This class wires all the {@code *Bootstrap} classes for each
 * feature. Each feature lives in its own subpackage under
 * {@code com.hermes.hermesmod.feature.} and registers its own
 * events, keybinds, items, and tick handlers.
 *
 * <p>Features:
 * <ol>
 *   <li>{@link FastLeafDecay} — leaves near broken logs decay fast</li>
 *   <li>{@link TotemOfKeepingBootstrap} — single-use save-from-death item</li>
 *   <li>{@link OresCompassBootstrap} — points to nearest ore</li>
 *   <li>{@link PlayerRadarBootstrap} — HUD listing nearby players (keybind R)</li>
 *   <li>{@link NightVisionBootstrap} — toggleable night-vision (keybind N)</li>
 *   <li>{@link VeinMiner} — sneak+break-ore mines the whole vein</li>
 *   <li>{@link AutoRespawnAnchorBootstrap} — auto-uses 1 glowstone in the Nether</li>
 *   <li>{@link ItemMagnetBootstrap} — magnet ring pulls dropped items toward you</li>
 *   <li>{@link LavaSpongeBootstrap} — block that absorbs lava, sneak+use to release</li>
 *   <li>{@link LogicGatesBootstrap} — 5 redstone logic gates (AND/OR/XOR/NAND/NOR)</li>
 *   <li>{@link WirelessLinkBootstrap} — wireless redstone link block</li>
 *   <li>{@link DaylightDetectorBootstrap} — daylight detector + lamp in one block</li>
 *  <li>{@link ItemSorterBootstrap} — per-side-configurable item filter block; each of the 6 faces is independently set to DISABLED, INPUT (accept items pushed in), or OUTPUT (push items out); per-face pass-through flag bypasses the filter; can be chained sorter→sorter via hopper lines; configurable in-GUI</li>
 *   <li>{@link TreeChopperBootstrap} — ring that breaks the entire tree when one log is broken</li>
 * </ol>
 */
public final class HermesMod implements ModInitializer {
    /** SLF4J logger. */
    public static final Logger LOGGER = LoggerFactory.getLogger("hermesmod");

    /** Stable mod id used in registry keys and translation files. */
    public static final String MOD_ID = "hermesmod";

    /** Mod version mirrored from {@code gradle.properties}. */
    public static final String VERSION = "1.0.34";

    @Override
    public void onInitialize() {
        LOGGER.info("[HermesMod v{}] starting up — registering features:", VERSION);
        FastLeafDecay.INSTANCE.register();
        LOGGER.info("  + Fast Leaf Decay");
        TotemOfKeepingBootstrap.register();
        LOGGER.info("  + Totem of Keeping");
        OresCompassBootstrap.register();
        LOGGER.info("  + Ores Compass");
        PlayerRadarBootstrap.register();
        LOGGER.info("  + Player Radar");
        NightVisionBootstrap.register();
        LOGGER.info("  + Night Vision Toggle");
        VeinMiner.register();
        LOGGER.info("  + Vein Miner");
        AutoRespawnAnchorBootstrap.register();
        LOGGER.info("  + Auto-Respawn Anchor");
        ItemMagnetBootstrap.register();
        LOGGER.info("  + Item Magnet");
        LavaSpongeBootstrap.register();
        LOGGER.info("  + Lava Sponge");
        LogicGatesBootstrap.register();
        LOGGER.info("  + Logic Gates (AND, OR, XOR, NAND, NOR)");
        WirelessLinkBootstrap.register();
        LOGGER.info("  + Wireless Redstone Link");
        DaylightDetectorBootstrap.register();
        LOGGER.info("  + Daylight Detector Plus");
        ItemSorterBootstrap.register();
        LOGGER.info("  + Item Sorter");
        TreeChopperBootstrap.register();
        LOGGER.info("  + Tree Chopper Ring");
        LOGGER.info("[HermesMod] all features registered");
    }
}
