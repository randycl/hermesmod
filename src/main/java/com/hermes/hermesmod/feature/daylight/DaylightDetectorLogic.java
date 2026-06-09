package com.hermes.hermesmod.feature.daylight;

/**
 * Pure-logic helpers for the <b>Daylight Detector Plus</b> feature.
 *
 * <p>A single block that combines a daylight detector and a redstone
 * lamp: when the sky light is above the configured threshold, the
 * block is "lit" and emits redstone power. Right-click cycles the
 * threshold (0-15).
 */
public final class DaylightDetectorLogic {

    public static final int MIN_THRESHOLD = 0;
    public static final int MAX_THRESHOLD = 15;

    private DaylightDetectorLogic() {}

    /**
     * @return the new threshold value after one right-click cycle.
     *         Wraps from {@value #MAX_THRESHOLD} back to
     *         {@value #MIN_THRESHOLD}.
     */
    public static int cycleThreshold(int current) {
        int next = current + 1;
        if (next > MAX_THRESHOLD) next = MIN_THRESHOLD;
        return next;
    }

    /**
     * @return true if the block should be "lit" given the current
     *         sky-light level and the threshold.
     *
     * <p>1.0.20: inverted. The Daylight Detector Plus is a
     * <b>night light</b>, not a standard daylight detector. The
     * block lights up when the sky is <em>dark</em> (sky level
     * drops below the threshold) and turns off when the sky is
     * bright. The threshold is the darkness floor: at threshold
     * 0 the block is always lit (sky is always >= 0); at
     * threshold 15 the block only lights up at full night
     * (sky strictly below 15).
     *
     * <p>Strict inequality on the dark side: the block only
     * lights up when the sky is strictly less than the
     * threshold. At threshold 15, the block is lit at sky
     * levels 0..14 (i.e., any visible darkness) and unlit at
     * sky level 15 (full daylight). At threshold 0, the block
     * is lit at sky level -1..-1 (never), so it stays unlit
     * all the time — useful for a "disabled" state.
     *
     * <p>The original 1.0.0..1.0.19 implementation was the
     * standard daylight-detector direction (lit when sky
     * exceeded the threshold). The user reported that as
     * "contrary" to their expectation — they wanted the
     * block to be useful as a night light, not a day
     * sensor.
     */
    public static boolean isLit(int skyLight, int threshold) {
        return skyLight < clampThreshold(threshold);
    }

    /**
     * @return the redstone power level to emit. Lit blocks emit 15,
     *         unlit blocks emit 0. The daylight detector emits a
     *         full-strength signal when lit (this is the standard
     *         vanilla behavior).
     */
    public static int redstonePower(boolean lit) {
        return lit ? 15 : 0;
    }

    /** Clamp an arbitrary threshold value into the valid [0, 15] range. */
    public static int clampThreshold(int t) {
        if (t < MIN_THRESHOLD) return MIN_THRESHOLD;
        if (t > MAX_THRESHOLD) return MAX_THRESHOLD;
        return t;
    }

    /**
     * Clamp the visible sky-light level into the valid redstone
     * range [0, 15]. 1.0.14+: the visible sky level is
     * {@code getLightLevel(SKY, pos) - getAmbientDarkness()}, but
     * the subtraction can produce a negative value when the block
     * has no sky access. Clamp to 0 so the threshold comparison is
     * sane.
     *
     * <p>This is the helper the per-tick handler uses to derive
     * the "sky brightness" fed into the lit check. It's a pure
     * function so it can be unit-tested without a Minecraft world.
     */
    public static int clampSky(int sky) {
        if (sky < 0) return 0;
        if (sky > 15) return 15;
        return sky;
    }
}
