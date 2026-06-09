package com.hermes.hermesmod.feature.ores;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import java.util.function.Supplier;

/**
 * Fabric wiring for the <b>Ores Compass</b> feature.
 *
 * <h2>1.0.26 rework: lock-on, vertical, pings</h2>
 *
 * <p>Three changes that address the user's reported problems with
 * the 1.0.0..1.0.25 version:
 *
 * <ol>
 *   <li><b>Lock-on / hysteresis</b> via
 *       {@link OresCompassLogic#chooseTargetWithLock}. Once the
 *       compass is locked onto a vein, a different vein can
 *       only take over if it is at least 25% closer. Stops the
 *       "indicator flips to a farther vein" jitter.</li>
 *   <li><b>Vertical indicator</b>: action-bar text now includes
 *       ↑/↓/= plus the Y delta so the player knows whether to
 *       dig down or climb up.</li>
 *   <li><b>Fine-grained 16-direction arrow</b>: the action-bar
 *       text now shows a Unicode arrow (↑↗→↘↓↙←↖) in addition
 *       to the 8-way cardinal, so direction is readable at a
 *       glance.</li>
 *   <li><b>Metal-detector pings</b>: a continuous audio cue
 *       (vanilla {@link SoundEvents#ENTITY_EXPERIENCE_ORB_PICKUP}
 *       at varying pitch) whose interval shrinks as the player
 *       approaches the locked-on vein. Pitch also rises with
 *       proximity. The pings are the "are we still on the right
 *       vein" signal — the player walks toward the source of
 *       the pings, not the text label.</li>
 *   <li><b>"FOUND!" hot mode</b>: inside the
 *       {@link OresCompassLogic#HOT_RADIUS}-block radius, the
 *       action bar switches to a "FOUND!" message and the pings
 *       accelerate to the cap. Tells the player "you're on top
 *       of it, start mining."</li>
 * </ol>
 *
 * <h2>Per-player state</h2>
 *
 * <p>Two maps, both keyed on the server player:
 * <ul>
 *   <li>{@code lockedTargets}: the vein the compass is currently
 *       locked onto. Survives across ticks so the lock-on
 *       hysteresis works. Cleared on vein out-of-range or on
 *       item removal.</li>
 *   <li>{@code nextPingTick}: when the next ping should fire.
 *       Updated on every tick based on distance to the locked
 *       target. Cleared on target switch.</li>
 * </ul>
 *
 * <h2>Throttle</h2>
 *
 * <p>The text update is throttled to once every 2 seconds (40
 * ticks) to keep the action bar from flickering on every tick.
 * The pings are NOT throttled — they fire on the cadence
 * computed by {@link OresCompassLogic#pingIntervalTicks} so the
 * metal-detector feel is preserved.
 */
public final class OresCompassBootstrap {

    /** Mod-namespaced id of the compass item. */
    public static final Identifier ITEM_ID = Identifier.of(HermesMod.MOD_ID, "ores_compass");

    /** Registry key for the compass item. */
    public static final RegistryKey<Item> ITEM_KEY = RegistryKey.of(RegistryKeys.ITEM, ITEM_ID);

    /** Lazy supplier of the registered item. */
    private static Supplier<Item> itemSupplier;

    /** Convenience accessor. */
    public static Item item() {
        if (itemSupplier == null) {
            throw new IllegalStateException("OresCompassBootstrap.register() not called yet");
        }
        return itemSupplier.get();
    }

    /** The set of block ids we treat as "ores" worth pointing at. */
    public static final List<Identifier> ORE_IDS = List.of(
            Identifier.ofVanilla("diamond_ore"),
            Identifier.ofVanilla("deepslate_diamond_ore"),
            Identifier.ofVanilla("ancient_debris"),
            Identifier.ofVanilla("emerald_ore"),
            Identifier.ofVanilla("deepslate_emerald_ore"),
            Identifier.ofVanilla("gold_ore"),
            Identifier.ofVanilla("deepslate_gold_ore"));

    /** Compiled list of resolved block instances, lazily computed. */
    private static final List<Block> ORE_BLOCKS = new ArrayList<>();

    /** Last-update tick per player — used to throttle text. */
    private static final WeakHashMap<ServerPlayerEntity, Long> lastUpdateTick = new WeakHashMap<>();

    /** Per-player locked target (the vein we're currently tracking). */
    private static final WeakHashMap<ServerPlayerEntity, BlockPos> lockedTargets = new WeakHashMap<>();

    /** Per-player next-ping tick. */
    private static final WeakHashMap<ServerPlayerEntity, Long> nextPingTick = new WeakHashMap<>();

    /** Per-player in-hot-range state, to log once per entry. */
    private static final WeakHashMap<ServerPlayerEntity, Boolean> wasInHot = new WeakHashMap<>();

    /** Throttle text updates to once every 2 seconds. */
    private static final long UPDATE_INTERVAL_TICKS = 40L;

    /**
     * Per-mod sound toggle (1.0.27+). The 1.0.26 default of
     * "always on" was reported by the user as irritating. The
     * 1.0.27 default is OFF, set by
     * {@link OresCompassLogic#SOUND_ENABLED_DEFAULT}. Players
     * re-enable with {@code /orescompass sound on} (see
     * {@link #registerCommand()}).
     *
     * <p>This is intentionally a static field (not per-player):
     * the user's complaint was about the sound as a design
     * choice, not about a specific player. One switch for the
     * whole mod, persists for the server session.
     */
    private static boolean soundEnabled = OresCompassLogic.SOUND_ENABLED_DEFAULT;

    private OresCompassBootstrap() {}

    /** Call from {@code HermesMod#onInitialize} to register everything. */
    public static void register() {
        // Build the Item after Minecraft's registry bootstrap has run.
        // We set the ITEM_MODEL data component explicitly so that the
        // item model is guaranteed to resolve to our JSON file, even
        // if the auto-discovery path changes in a future Fabric version.
        Item compass = new OresCompassItem(new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(net.minecraft.component.DataComponentTypes.ITEM_MODEL,
                        ITEM_ID.withPath("item/ores_compass"))
                .maxCount(1)
                .rarity(net.minecraft.util.Rarity.UNCOMMON));
        Registry.register(Registries.ITEM, ITEM_KEY, compass);
        itemSupplier = () -> compass;

        for (Identifier id : ORE_IDS) {
            Block b = Registries.BLOCK.get(id);
            if (b != null) {
                ORE_BLOCKS.add(b);
            }
        }
        ServerTickEvents.END_SERVER_TICK.register(OresCompassBootstrap::onServerTick);
        registerCommand();
    }

    /**
     * Register the {@code /orescompass} server command (1.0.27+).
     * Subcommands:
     * <ul>
     *   <li>{@code /orescompass status} — print current sound state</li>
     *   <li>{@code /orescompass sound on} — enable the proximity pings</li>
     *   <li>{@code /orescompass sound off} — silence the pings (default)</li>
     *   <li>{@code /orescompass sound} — toggle</li>
     * </ul>
     * The command is registered with permission level 0 (any
     * player can use it) since the Ores Compass is a personal
     * QoL item — there's no reason to gate the toggle behind
     * op. The state is per-server, not per-player, so the
     * command affects everyone; that's the simplest model and
     * matches the user's complaint (the sound was irritating
     * as a default, not just for one player).
     */
    private static void registerCommand() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(net.minecraft.server.command.CommandManager.literal("orescompass")
                    .then(net.minecraft.server.command.CommandManager.literal("status")
                            .executes(ctx -> {
                                ctx.getSource().sendFeedback(
                                        () -> net.minecraft.text.Text.literal(
                                                "[OresCompass] sound: "
                                                        + (soundEnabled ? "ON" : "OFF")
                                                        + " (1.0.27+: 5s heartbeat, pitch varies with distance)"),
                                        false);
                                return 1;
                            }))
                    .then(net.minecraft.server.command.CommandManager.literal("sound")
                            .then(net.minecraft.server.command.CommandManager.literal("on")
                                    .executes(ctx -> {
                                        soundEnabled = true;
                                        ctx.getSource().sendFeedback(
                                                () -> net.minecraft.text.Text.literal(
                                                        "[OresCompass] sound ENABLED — 5s heartbeat"),
                                                true);
                                        HermesMod.LOGGER.info("[OresCompass] sound enabled by {}", ctx.getSource().getName());
                                        return 1;
                                    }))
                            .then(net.minecraft.server.command.CommandManager.literal("off")
                                    .executes(ctx -> {
                                        soundEnabled = false;
                                        ctx.getSource().sendFeedback(
                                                () -> net.minecraft.text.Text.literal(
                                                        "[OresCompass] sound DISABLED"),
                                                true);
                                        HermesMod.LOGGER.info("[OresCompass] sound disabled by {}", ctx.getSource().getName());
                                        return 1;
                                    }))
                            // `/orescompass sound` with no arg = toggle
                            .executes(ctx -> {
                                soundEnabled = !soundEnabled;
                                final boolean now = soundEnabled;
                                ctx.getSource().sendFeedback(
                                        () -> net.minecraft.text.Text.literal(
                                                "[OresCompass] sound "
                                                        + (now ? "ENABLED" : "DISABLED")
                                                        + " (5s heartbeat when on)"),
                                        true);
                                HermesMod.LOGGER.info("[OresCompass] sound toggled to {} by {}",
                                        now, ctx.getSource().getName());
                                return 1;
                            })));
        });
    }

    /** Test seam: read the current sound toggle. */
    public static boolean isSoundEnabled() {
        return soundEnabled;
    }

    /** Test seam: set the current sound toggle. */
    public static void setSoundEnabledForTesting(boolean enabled) {
        soundEnabled = enabled;
    }

    /** Test seam: which blocks count as ores. */
    public static List<Block> oreBlocks() {
        return List.copyOf(ORE_BLOCKS);
    }

    private static void onServerTick(net.minecraft.server.MinecraftServer server) {
        long tick = server.getTicks();
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            if (!hasCompass(player)) {
                // Player dropped the compass — clear state so a
                // future re-equip starts fresh.
                lockedTargets.remove(player);
                nextPingTick.remove(player);
                wasInHot.remove(player);
                continue;
            }
            tickPlayer(player, tick);
        }
    }

    private static void tickPlayer(ServerPlayerEntity player, long tick) {
        ServerWorld world = player.getServerWorld();
        BlockPos origin = player.getBlockPos();
        List<BlockPos> found = scanForOres(world, origin, OresCompassLogic.DEFAULT_RADIUS);
        BlockPos prev = lockedTargets.get(player);
        BlockPos target = OresCompassLogic.chooseTargetWithLock(prev, origin, found);
        if (target == null) {
            // No ore in range. If we were locked, the lock is
            // already cleared (chooseTargetWithLock returns null).
            // Tell the player and stop pinging.
            lockedTargets.remove(player);
            nextPingTick.remove(player);
            Boolean wasHot = wasInHot.remove(player);
            Long last = lastUpdateTick.get(player);
            if (last == null || tick - last >= UPDATE_INTERVAL_TICKS) {
                player.sendMessage(net.minecraft.text.Text.literal("No ores within 64 blocks"), true);
                lastUpdateTick.put(player, tick);
            }
            if (wasHot != null && wasHot) {
                HermesMod.LOGGER.debug("[OresCompass] left hot range");
            }
            return;
        }
        // If the target changed, reset the ping timer so the
        // first ping on the new vein fires on the new cadence.
        if (prev == null || !prev.equals(target)) {
            lockedTargets.put(player, target);
            nextPingTick.put(player, tick);   // ping immediately on switch
        }
        int sqDist = OresCompassLogic.squaredDistance(origin, target);
        int dist = (int) Math.sqrt(sqDist);
        boolean inHot = OresCompassLogic.isInHotRange(sqDist);
        // Text update (throttled).
        Long last = lastUpdateTick.get(player);
        if (last == null || tick - last >= UPDATE_INTERVAL_TICKS) {
            String msg = formatMessage(target, origin, dist, sqDist, inHot);
            player.sendMessage(net.minecraft.text.Text.literal(msg), true);
            lastUpdateTick.put(player, tick);
        }
        // Pings.
        if (inHot != wasInHot.getOrDefault(player, false)) {
            wasInHot.put(player, inHot);
            if (inHot) {
                HermesMod.LOGGER.debug("[OresCompass] entered hot range at {}", target.toShortString());
            } else {
                HermesMod.LOGGER.debug("[OresCompass] left hot range");
            }
        }
        Long nextPing = nextPingTick.get(player);
        if (nextPing == null || tick >= nextPing) {
            // 1.0.27+: gate the ping on the soundEnabled toggle.
            // Default is OFF; players re-enable with
            // `/orescompass sound on`.
            if (soundEnabled) {
                playPing(player, dist);
            }
            // Always advance the schedule so re-enabling audio
            // doesn't fire a burst of catch-up pings. The
            // interval is now a fixed 5s heartbeat
            // (PING_INTERVAL_TICKS), distance-independent.
            nextPingTick.put(player, tick + OresCompassLogic.pingIntervalTicks(dist));
        }
    }

    private static String formatMessage(BlockPos target, BlockPos origin,
                                        int dist, int sqDist, boolean inHot) {
        if (inHot) {
            int dy = OresCompassLogic.verticalDelta(origin, target);
            return "§a§lFOUND! §r" + dist + " blocks  "
                    + OresCompassLogic.verticalArrow(dy);
        }
        float angle = OresCompassLogic.angleDegrees(origin, target, 0f);
        String arrow = OresCompassLogic.angleToArrow(angle);
        String label = OresCompassLogic.angleToCompassLabel(angle);
        int dy = OresCompassLogic.verticalDelta(origin, target);
        return arrow + " " + dist + " blocks " + label + "  "
                + OresCompassLogic.verticalArrow(dy);
    }

    private static void playPing(ServerPlayerEntity player, int dist) {
        float pitch = OresCompassLogic.pingPitch(dist);
        // Play the orb-pickup sound ONLY to this player (not the
        // whole world). We use playSoundToPlayer so the ping is
        // personal to the holder — no leaking to other players
        // within earshot. PLAYERS category + 0.6 volume is a
        // compromise: audible but not obnoxious.
        player.playSoundToPlayer(
                SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,
                SoundCategory.PLAYERS,
                0.6f,
                pitch);
    }

    private static boolean hasCompass(ServerPlayerEntity p) {
        Item compass = item();
        for (int i = 0; i < p.getInventory().size(); i++) {
            if (p.getInventory().getStack(i).getItem() == compass) {
                return true;
            }
        }
        return false;
    }

    /**
     * Scan a 64-block cube for any block in {@link #ORE_BLOCKS}.
     * Pure function over the world for testability via mocking.
     */
    public static List<BlockPos> scanForOres(ServerWorld world, BlockPos origin, int radius) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx += 4) {   // step every 4 blocks for speed
            for (int dy = -radius; dy <= radius; dy += 4) {
                for (int dz = -radius; dz <= radius; dz += 4) {
                    BlockPos p = origin.add(dx, dy, dz);
                    Block b = world.getBlockState(p).getBlock();
                    if (ORE_BLOCKS.contains(b)) {
                        out.add(p.toImmutable());
                    }
                }
            }
        }
        return out;
    }
}
