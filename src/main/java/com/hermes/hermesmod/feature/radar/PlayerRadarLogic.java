package com.hermes.hermesmod.feature.radar;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure-logic helpers for the <b>Player Radar</b> feature.
 *
 * <p>The Player Radar shows a HUD overlay listing other players
 * within a configurable radius, sorted by distance. This class
 * implements the list-building logic in a way that is fully
 * testable without a live Minecraft client.
 *
 * <h2>Tested helpers</h2>
 * <ul>
 *   <li>{@link #findWithin(List, int, int)} — filter + sort + cap</li>
 *   <li>{@link #formatEntry(String, double)} — render an entry line</li>
 *   <li>{@link #formatHeader(int)} — render the radar title line</li>
 * </ul>
 */
public final class PlayerRadarLogic {

    /** Default scan radius in blocks. */
    public static final int DEFAULT_RADIUS = 200;

    /** Default maximum number of entries shown. */
    public static final int DEFAULT_MAX_ENTRIES = 5;

    /** Maximum entries the radar will ever show, regardless of config. */
    public static final int HARD_MAX_ENTRIES = 20;

    private PlayerRadarLogic() {}

    /**
     * Filter {@code candidates} to those within {@code radiusSquared}
     * of {@code self}, sort by distance ascending, and cap at
     * {@code maxEntries} (which is clamped to {@link #HARD_MAX_ENTRIES}).
     *
     * <p>The input {@code candidates} is a list of
     * {@code int[]{dx, dy, dz, squaredDistanceToSelf, nameHash}}.
     * Using a primitive array keeps the algorithm generic and
     * testable without any Minecraft API.
     */
    public static List<int[]> findWithin(List<int[]> candidates, int radiusSquared, int maxEntries) {
        Objects.requireNonNull(candidates, "candidates");
        int cap = Math.max(0, Math.min(maxEntries, HARD_MAX_ENTRIES));
        return candidates.stream()
                .filter(c -> c[3] <= radiusSquared)
                .sorted(Comparator.comparingInt(c -> c[3]))
                .limit(cap)
                .toList();
    }

    /** Format a single HUD line: {@code "  Bob — 23 m"}. */
    public static String formatEntry(String name, double distance) {
        return String.format("  §e%s§r — §a%.0f m", name, distance);
    }

    /** Format the radar header: {@code "§6[Player Radar] §rshowing 3 players"}. */
    public static String formatHeader(int count) {
        return String.format("§6[Player Radar]§r showing %d player%s within %d blocks",
                count, count == 1 ? "" : "s", DEFAULT_RADIUS);
    }

    /** Returns {@code true} if the radar should be drawn (toggle state). */
    public static boolean shouldDraw(boolean toggled) {
        return toggled;
    }
}
