package com.hermes.hermesmod.feature.magnet;

import net.minecraft.entity.ItemEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-logic helpers for the <b>Item Magnet</b> feature.
 *
 * <p>Kept stateless (other than a small cooldown map) so the unit
 * tests can exercise the math without spinning up a Minecraft world.
 */
public final class ItemMagnetLogic {

    /** Pull radius in blocks. */
    public static final double RADIUS = 8.0;

    /** Base pull velocity (blocks per tick) at the edge of the radius. */
    public static final double PULL_STRENGTH = 0.45;

    /** Cap on horizontal speed to prevent rubber-banding past the player. */
    public static final double MAX_PULL_SPEED = 0.75;

    /** Cooldown between magnet pulls for the same item entity (ms). */
    public static final long COOLDOWN_MS = 250L;

    /** Backing store: per-entity timestamp of last pull. Package-private for tests. */
    static final Map<UUID, Long> LAST_PULLED = new HashMap<>();

    private ItemMagnetLogic() {}

    /**
     * @return true if this item entity is not currently on cooldown
     *         and so should be pulled this tick.
     */
    public static boolean isOnCooldown(ItemEntity entity) {
        Long last = LAST_PULLED.get(entity.getUuid());
        if (last == null) return false;
        return System.currentTimeMillis() - last < COOLDOWN_MS;
    }

    /** Stamp the current time as the entity's last-pulled time. */
    public static void markPulled(ItemEntity entity) {
        LAST_PULLED.put(entity.getUuid(), System.currentTimeMillis());
    }

    /**
     * Compute the desired velocity for an item being pulled toward a
     * player. Pure function of the positions — no entity state read.
     *
     * <p>Velocity falls off linearly with distance: at {@code dist=0}
     * the item gets the full {@code strength}, at {@code dist=RADIUS}
     * it gets none. This means closer items get a stronger pull.
     *
     * @param from      the item's current position
     * @param to        the target (typically the player) position
     * @param strength  pull strength multiplier
     * @return          the velocity vector to apply
     */
    public static double[] pullVelocity(double[] from, double[] to, double strength) {
        double dx = to[0] - from[0];
        double dy = to[1] - from[1];
        double dz = to[2] - from[2];
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 0.01) return new double[]{0, 0, 0};
        // Linear falloff: s(strength, dist) = strength * (1 - dist/RADIUS)
        // Clamp to [0, strength] so we don't reverse direction at the edge.
        double s = strength * Math.max(0.0, 1.0 - dist / RADIUS);
        return new double[]{dx * s, dy * s * 0.3, dz * s};
    }

    /**
     * Cap the horizontal speed of a velocity vector to {@code maxH}.
     * Vertical component is left untouched.
     */
    public static double[] capHorizontal(double[] v, double maxH) {
        double h = Math.hypot(v[0], v[2]);
        if (h <= maxH || h == 0) return v;
        double scale = maxH / h;
        return new double[]{v[0] * scale, v[1], v[2] * scale};
    }

    /** Reset cooldown state — useful for tests. */
    static void clearCooldowns() {
        LAST_PULLED.clear();
    }
}
