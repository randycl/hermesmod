package com.hermes.hermesmod.feature.totem;

import net.minecraft.util.math.BlockPos;

/**
 * Pure-logic helpers for the <b>Totem of Keeping</b> feature.
 *
 * <p>A Totem of Keeping is a single-use inventory item. When the
 * holder would take fatal damage, the totem is consumed and the
 * holder is kept at 1 HP with a short absorption buff and a
 * "Death saved" message. The totem is dropped on death with a
 * written book noting where it saved the player.
 */
public final class TotemLogic {

    /** The HP the holder is reset to. */
    public static final float SAVED_HP = 1.0f;

    /** Absorption level granted when the totem saves you. */
    public static final int ABSORPTION_LEVEL = 2;

    /** Absorption duration in ticks (30s). */
    public static final int ABSORPTION_TICKS = 20 * 30;

    /** Slowness duration in ticks (3s) — gives a clear "I just got saved" feel. */
    public static final int SLOWNESS_TICKS = 20 * 3;

    /** Slowness amplifier (0 = level I). */
    public static final int SLOWNESS_AMPLIFIER = 0;

    private TotemLogic() {}

    /**
     * Decide whether a totem should activate given the incoming
     * damage and the holder's current health.
     *
     * <p>The totem activates only on lethal damage: if health - damage
     * would drop to or below 0, and the holder has at least one totem
     * in inventory.
     *
     * @param currentHp     health before damage (0..20+)
     * @param incomingDamage the amount of damage about to be applied
     * @param totemCount    number of totems in inventory
     * @return true if the totem should fire
     */
    public static boolean shouldConsume(float currentHp, float incomingDamage, int totemCount) {
        if (totemCount <= 0) {
            return false;
        }
        if (incomingDamage <= 0) {
            return false;
        }
        return (currentHp - incomingDamage) <= 0.0f;
    }

    /** Build the "saved by totem" chat line for a position. */
    public static String savedMessage(BlockPos where) {
        return String.format(
                "§6[HermesMod] §aTotem of Keeping saved your life at §e%d, %d, %d§a.",
                where.getX(), where.getY(), where.getZ());
    }

    /** Build the title text shown on the saved-by-totem subtitle. */
    public static String savedTitle() {
        return "§c§lTOTEM SAVED";
    }

    /** Build the subtitle text shown under the title. */
    public static String savedSubtitle() {
        return "§eYou were kept at 1 HP";
    }
}
