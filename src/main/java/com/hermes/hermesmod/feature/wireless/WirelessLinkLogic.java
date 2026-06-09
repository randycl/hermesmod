package com.hermes.hermesmod.feature.wireless;

/**
 * Pure-logic helpers for the <b>Wireless Redstone Link</b> feature.
 *
 * <p>The transmitter and receiver blocks share a 64-bit "pair id"
 * (constructed from two 32-bit endpoints). When the transmitter's
 * redstone power level changes, the receiver's power level is
 * updated to match (if the receiver exists and is in range).
 *
 * <p>Range: {@value #MAX_RANGE} blocks (chebyshev distance — the
 * largest of dx, dy, dz across the cube).
 */
public final class WirelessLinkLogic {

    /** Maximum transmission range in blocks (chebyshev distance). */
    public static final int MAX_RANGE = 32;

    /** Squared range, for fast distance comparison. */
    public static final int MAX_RANGE_SQUARED = MAX_RANGE * MAX_RANGE;

    private WirelessLinkLogic() {}

    /**
     * @return true if the cube distance from
     *         {@code (ax, ay, az)} to {@code (bx, by, bz)} is at
     *         most {@link #MAX_RANGE}.
     */
    public static boolean isWithinRange(int ax, int ay, int az,
                                       int bx, int by, int bz) {
        int dx = Math.abs(ax - bx);
        int dy = Math.abs(ay - by);
        int dz = Math.abs(az - bz);
        // Chebyshev distance = max(dx, dy, dz)
        int chebyshev = Math.max(dx, Math.max(dy, dz));
        return chebyshev <= MAX_RANGE;
    }

    /** Squared euclidean distance, ignoring overflow concerns (small numbers). */
    public static int distanceSquared(int ax, int ay, int az,
                                     int bx, int by, int bz) {
        long dx = (long) ax - bx;
        long dy = (long) ay - by;
        long dz = (long) az - bz;
        return (int) (dx * dx + dy * dy + dz * dz);
    }

    /**
     * Combine two 32-bit ids into one 64-bit pair id. Used as the
     * key linking a transmitter to its receiver — both blocks
     * store the same id when paired, and the receiver's per-tick
     * scan looks for any block with a matching id.
     */
    public static long makePairId(long a, long b) {
        // Pack: high 32 bits = a, low 32 bits = b. XOR with a salt
        // to avoid collisions when a == b.
        return (a << 32) ^ (b & 0xFFFFFFFFL) ^ 0x9E3779B97F4A7C15L;
    }

    /**
     * Clamp an incoming power level to the valid redstone range [0, 15].
     * Defensive — power level can theoretically come from anywhere.
     */
    public static int clampPower(int power) {
        if (power < 0) return 0;
        if (power > 15) return 15;
        return power;
    }

    /**
     * Minimum channel value (inclusive). Channels are 0..15.
     */
    public static final int MIN_CHANNEL = 0;

    /**
     * Maximum channel value (inclusive). 16 channels total (0..15).
     */
    public static final int MAX_CHANNEL = 15;

    /**
     * @return the new channel value after one right-click cycle.
     *         Wraps from {@value #MAX_CHANNEL} back to
     *         {@value #MIN_CHANNEL}.
     *
     *         <p>1.0.14+ — channels are how the user assigns identity
     *         to a transmitter/receiver pair so multiple links can
     *         coexist in close proximity without cross-binding. Two
     *         blocks on different channels will never auto-bind to
     *         each other, regardless of distance.
     */
    public static int cycleChannel(int current) {
        int next = current + 1;
        if (next > MAX_CHANNEL) next = MIN_CHANNEL;
        return next;
    }

    /**
     * @return true if {@code a} and {@code b} are on the same
     *         channel. Used by the auto-bind filter so a receiver
     *         only binds to a transmitter with a matching
     *         CHANNEL state property.
     */
    public static boolean channelsMatch(int a, int b) {
        return a == b;
    }

    /**
     * Apply a right-click to a block, returning the new
     * (mode, channel) pair.
     *
     * <p>The two state properties are decoupled — one click
     * modifier per property, so the player can set the mode
     * and the channel independently:
     * <ul>
     *   <li>{@code sneaking = false} (plain right-click) →
     *       toggle TRANSMITTER mode. Channel is preserved.</li>
     *   <li>{@code sneaking = true} (sneak + right-click) →
     *       cycle the channel by one (wraps 15→0). Mode is
     *       preserved.</li>
     * </ul>
     *
     * <p>1.0.15: this replaces the 1.0.14 design where a single
     * right-click did both. That design forced the player to
     * keep both blocks on the same channel by careful
     * click-counting, which was brittle and easy to miscount
     * (the "every other number" symptom). Decoupling the
     * actions makes it possible to set (transmitter, ch 3) on
     * one block and (receiver, ch 3) on another with two clicks
     * each, in any order.
     *
     * @param currentMode     {@code true} if the block is currently
     *                        a transmitter, {@code false} if receiver.
     * @param currentChannel  the block's current channel (0..15).
     * @param sneaking        whether the player was sneaking when
     *                        they right-clicked.
     * @return a two-element array {@code [newMode, newChannel]}.
     */
    public static int[] applyRightClick(boolean currentMode,
                                       int currentChannel,
                                       boolean sneaking) {
        if (sneaking) {
            return new int[]{currentMode ? 1 : 0, cycleChannel(currentChannel)};
        }
        return new int[]{currentMode ? 0 : 1, currentChannel};
    }

    /**
     * Number of LED dots in the channel indicator (binary
     * representation: 4 dots = 4 bits = channels 0..15).
     */
    public static final int CHANNEL_INDICATOR_BITS = 4;

    /**
     * @return the bit value at {@code index} of {@code channel},
     *         where index 0 is the LEFTMOST (MSB) dot and index
     *         {@code CHANNEL_INDICATOR_BITS - 1} is the RIGHTMOST
     *         (LSB) dot. {@code true} = lit, {@code false} = dim.
     *
     *         <p>1.0.15+ — this is the on-block visual that tells
     *         the player which channel a block is set to without
     *         having to read chat. 4 LED dots encoding 4 bits of
     *         binary give 16 distinct visual states (channels
     *         0..15). Example: channel 13 (binary 1101) = lit,
     *         lit, dim, lit (MSB to LSB).
     */
    public static boolean channelIndicatorBit(int channel, int index) {
        int ch = clampChannel(channel);
        int idx = index;
        if (idx < 0) idx = 0;
        if (idx >= CHANNEL_INDICATOR_BITS) idx = CHANNEL_INDICATOR_BITS - 1;
        // MSB first: index 0 = bit 3, index 1 = bit 2, etc.
        int bit = (CHANNEL_INDICATOR_BITS - 1) - idx;
        return ((ch >> bit) & 1) == 1;
    }

    /**
     * @return a 4-character string of '#' (lit) and '.' (dim)
     *         representing the channel's binary encoding, MSB
     *         first. Example: channel 13 = "##.#".
     *
     *         <p>This is the format the texture generator script
     *         ({@code tools/gen_channel_indicator.py}) uses as a
     *         sanity check on its own output, and it's a useful
     *         debugging aid in the test suite.
     */
    public static String channelIndicatorPattern(int channel) {
        StringBuilder sb = new StringBuilder(CHANNEL_INDICATOR_BITS);
        for (int i = 0; i < CHANNEL_INDICATOR_BITS; i++) {
            sb.append(channelIndicatorBit(channel, i) ? '#' : '.');
        }
        return sb.toString();
    }

    /**
     * Clamp a channel value into the valid [0, 15] range.
     */
    public static int clampChannel(int ch) {
        if (ch < MIN_CHANNEL) return MIN_CHANNEL;
        if (ch > MAX_CHANNEL) return MAX_CHANNEL;
        return ch;
    }
}
