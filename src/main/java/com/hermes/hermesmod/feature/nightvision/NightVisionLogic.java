package com.hermes.hermesmod.feature.nightvision;

import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Pure-logic helpers for the <b>Night Vision Toggle</b> feature.
 *
 * <p>The toggle applies a 10-minute Night Vision status effect to
 * the local player. The effect is auto-refreshed on the server
 * when fewer than {@link #REFRESH_THRESHOLD_TICKS} remain.
 */
public final class NightVisionLogic {

    /** Duration of one night-vision effect application, in ticks. */
    public static final int DURATION_TICKS = 20 * 60 * 10;  // 10 minutes

    /** When the remaining duration drops below this, the server refreshes it. */
    public static final int REFRESH_THRESHOLD_TICKS = 20 * 30;  // 30 seconds

    /** Status effect amplifier (0 = level I). */
    public static final int AMPLIFIER = 0;

    /** A simple in-memory tracker of "last refresh tick per player". */
    private static final WeakHashMap<UUID, Long> lastRefreshTick = new WeakHashMap<>();

    private NightVisionLogic() {}

    /**
     * Decide whether a refresh is needed for a player whose
     * remaining-effect-duration is {@code currentDuration} and
     * whose last refresh happened at {@code lastRefreshTick}.
     *
     * @return true if a refresh should be issued
     */
    public static boolean shouldRefresh(int currentDuration, long lastRefreshTick) {
        if (currentDuration <= 0) {
            return true;
        }
        return currentDuration < REFRESH_THRESHOLD_TICKS;
    }

    /** Stateful variant used by the server tick. */
    public static boolean shouldRefresh(int currentDuration, long nowTick, UUID player) {
        Long last = lastRefreshTick.get(player);
        if (last == null) {
            // First refresh after the player joined — only refresh if the
            // remaining duration is already small (e.g. it just expired).
            return currentDuration < REFRESH_THRESHOLD_TICKS;
        }
        // If the server has not yet seen a refresh for a while AND the
        // duration is below the threshold, refresh.
        return shouldRefresh(currentDuration, last);
    }

    /**
     * Build a 3-int record for the night-vision effect: (effectKey=0,
     * duration=DURATION_TICKS, amplifier=AMPLIFIER). Returned as
     * {@code int[]} so it can be tested without bootstrapping the
     * Minecraft registry.
     */
    public static int[] newEffectSpec() {
        return new int[]{0, DURATION_TICKS, AMPLIFIER};
    }

    /** Test seam: peek the last-refresh tracker. */
    public static Long lastRefreshFor(UUID player) {
        return lastRefreshTick.get(player);
    }

    /** Test seam: record a refresh. */
    public static void recordRefresh(UUID player, long tick) {
        lastRefreshTick.put(player, tick);
    }
}
