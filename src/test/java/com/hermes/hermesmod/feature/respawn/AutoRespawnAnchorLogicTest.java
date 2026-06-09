package com.hermes.hermesmod.feature.respawn;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutoRespawnAnchorLogicTest {

    @Test
    void isInNether_dimensionIdCheck() {
        // The Nether dimension id is "minecraft:the_nether".
        assertTrue(AutoRespawnAnchorLogic.isInNether("minecraft:the_nether"));
        assertFalse(AutoRespawnAnchorLogic.isInNether("minecraft:overworld"));
        assertFalse(AutoRespawnAnchorLogic.isInNether("minecraft:the_end"));
    }

    @Test
    void chargeCount_requiredForSpawn() {
        // 1 charge is enough to set a spawn in the Nether.
        assertTrue(AutoRespawnAnchorLogic.canSetSpawn(1));
        // 0 charges cannot.
        assertFalse(AutoRespawnAnchorLogic.canSetSpawn(0));
        // Above 1 also fine (in case the mod triggers on an already-charged anchor).
        assertTrue(AutoRespawnAnchorLogic.canSetSpawn(2));
        assertTrue(AutoRespawnAnchorLogic.canSetSpawn(3));
        assertTrue(AutoRespawnAnchorLogic.canSetSpawn(4));
    }

    @Test
    void chargeCost_isOne() {
        // The mod auto-uses the cheapest possible charge: 1 glowstone.
        assertEquals(1, AutoRespawnAnchorLogic.chargeCost());
    }

    @Test
    void needsCharge_lowCharge() {
        assertTrue(AutoRespawnAnchorLogic.needsCharge(0));
        assertTrue(AutoRespawnAnchorLogic.needsCharge(1));
        assertTrue(AutoRespawnAnchorLogic.needsCharge(2));
        assertTrue(AutoRespawnAnchorLogic.needsCharge(3));
        assertFalse(AutoRespawnAnchorLogic.needsCharge(4));
    }

    @Test
    void glowstoneNeeded_isZeroWhenFullyCharged() {
        assertEquals(0, AutoRespawnAnchorLogic.glowstoneNeeded(4));
    }

    @Test
    void glowstoneNeeded_topsUpToFour() {
        // From 0 to full needs 4 glowstone.
        assertEquals(4, AutoRespawnAnchorLogic.glowstoneNeeded(0));
        // From 3 to full needs 1.
        assertEquals(1, AutoRespawnAnchorLogic.glowstoneNeeded(3));
    }

    @Test
    void maxCharges_isFour() {
        assertEquals(4, AutoRespawnAnchorLogic.MAX_CHARGES);
    }

    @Test
    void scan3D_denseFindsAnchorAtOffsetPosition() {
        // The previous stepped scan (every 4 blocks) would miss an
        // anchor placed at a non-grid position. The new dense scan
        // must find it.
        BlockPos origin = new BlockPos(0, 0, 0);
        // Anchor placed at +1, +1, +1 (one block offset from origin).
        java.util.List<BlockPos> positions = AutoRespawnAnchorBootstrap.scan3D(origin, 4, 1);
        assertTrue(positions.contains(new BlockPos(1, 1, 1)),
                "dense scan must include the (1,1,1) offset position");
    }

    @Test
    void scan3D_step4MissesOffsetPosition() {
        // Document the bug: a step-4 scan at radius=4, with origin=(0,0,0),
        // visits positions like (-4, -4, -4), (0, -4, -4), (4, -4, -4)
        // but does NOT visit (1, 1, 1). Step-4 was the original scan
        // and missed non-grid-aligned anchor positions.
        BlockPos origin = new BlockPos(0, 0, 0);
        java.util.List<BlockPos> positions = AutoRespawnAnchorBootstrap.scan3D(origin, 4, 4);
        assertEquals(false, positions.contains(new BlockPos(1, 1, 1)),
                "step-4 scan skips (1,1,1) — this is why we now use step-1");
    }

    @Test
    void scan3D_returnsCorrectSize() {
        BlockPos origin = new BlockPos(0, 0, 0);
        // radius=2, step=1: cube of side 5, so 125 positions.
        java.util.List<BlockPos> positions = AutoRespawnAnchorBootstrap.scan3D(origin, 2, 1);
        assertEquals(125, positions.size());
        // radius=2, step=2: cube of side 3 (dx,dy,dz in {-2,0,2}), so 27 positions.
        positions = AutoRespawnAnchorBootstrap.scan3D(origin, 2, 2);
        assertEquals(27, positions.size());
    }
}
