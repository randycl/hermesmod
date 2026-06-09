package com.hermes.hermesmod.feature.respawn;

import net.minecraft.util.Identifier;

/**
 * Pure-logic helpers for the <b>Auto-Respawn Anchor</b> feature.
 *
 * <p>In the vanilla game, a Respawn Anchor in the Nether must be
 * charged with 1–4 glowstone to set the spawn point. This mod
 * auto-uses 1 glowstone so the player can always set their spawn
 * with a single click.
 */
public final class AutoRespawnAnchorLogic {

    /** Maximum number of charges a respawn anchor can hold. */
    public static final int MAX_CHARGES = 4;

    /** Identifier of the Nether dimension. */
    public static final Identifier NETHER = Identifier.ofVanilla("the_nether");

    private AutoRespawnAnchorLogic() {}

    /** True if the dimension-id string refers to the Nether. */
    public static boolean isInNether(String dimId) {
        if (dimId == null) return false;
        return dimId.equals(NETHER.toString());
    }

    /** True if the anchor can set a spawn with the given charge count. */
    public static boolean canSetSpawn(int charges) {
        return charges >= 1;
    }

    /** Cost, in glowstone, to add one charge to an uncharged (or under-charged) anchor. */
    public static int chargeCost() {
        return 1;
    }

    /**
     * True if the anchor needs another charge (i.e. has fewer than
     * {@link #MAX_CHARGES}).
     */
    public static boolean needsCharge(int currentCharges) {
        return currentCharges < MAX_CHARGES;
    }

    /**
     * Returns the number of glowstone needed to top up the anchor to
     * {@link #MAX_CHARGES}.
     */
    public static int glowstoneNeeded(int currentCharges) {
        return Math.max(0, MAX_CHARGES - currentCharges);
    }
}
