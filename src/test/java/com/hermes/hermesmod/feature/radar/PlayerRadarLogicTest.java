package com.hermes.hermesmod.feature.radar;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerRadarLogicTest {

    private static int[] playerAt(int x, int y, int z, String name) {
        int dx = x; int dy = y; int dz = z;
        int sq = dx * dx + dy * dy + dz * dz;
        return new int[]{dx, dy, dz, sq, name.hashCode()};
    }

    @Test
    void findWithin_filtersOutsideRadius() {
        List<int[]> in = List.of(
                playerAt(5, 0, 0, "Alice"),
                playerAt(500, 0, 0, "Bob"),
                playerAt(10, 0, 0, "Carol"));
        // 10 blocks => radius² = 100
        List<int[]> out = PlayerRadarLogic.findWithin(in, 100, PlayerRadarLogic.DEFAULT_MAX_ENTRIES);
        assertEquals(2, out.size());
    }

    @Test
    void findWithin_sortsByDistance() {
        List<int[]> in = new ArrayList<>(List.of(
                playerAt(20, 0, 0, "Far"),
                playerAt(1, 0, 0, "Near"),
                playerAt(5, 0, 0, "Mid")));
        List<int[]> out = PlayerRadarLogic.findWithin(in, 400, PlayerRadarLogic.DEFAULT_MAX_ENTRIES);
        assertEquals(3, out.size());
        assertEquals("Near", nameFromHash(out.get(0)[4]));
        assertEquals("Mid",  nameFromHash(out.get(1)[4]));
        assertEquals("Far",  nameFromHash(out.get(2)[4]));
    }

    @Test
    void findWithin_capsAtMaxEntries() {
        List<int[]> in = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            in.add(playerAt(i + 1, 0, 0, "P" + i));
        }
        List<int[]> out = PlayerRadarLogic.findWithin(in, 10000, 3);
        assertEquals(3, out.size());
    }

    @Test
    void findWithin_capsAtHardMax() {
        // Even with maxEntries=100, we should clamp to HARD_MAX_ENTRIES=20.
        List<int[]> in = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            in.add(playerAt(i + 1, 0, 0, "P" + i));
        }
        List<int[]> out = PlayerRadarLogic.findWithin(in, 100000, 100);
        assertEquals(PlayerRadarLogic.HARD_MAX_ENTRIES, out.size());
    }

    @Test
    void findWithin_emptyInput() {
        assertTrue(PlayerRadarLogic.findWithin(List.of(), 100, 5).isEmpty());
    }

    @Test
    void formatEntry_includesNameAndDistance() {
        String s = PlayerRadarLogic.formatEntry("Bob", 23.4);
        assertTrue(s.contains("Bob"));
        assertTrue(s.contains("23"));
    }

    @Test
    void formatHeader_includesCount() {
        String s = PlayerRadarLogic.formatHeader(3);
        assertTrue(s.contains("3"));
        assertTrue(s.contains("Player Radar"));
    }

    @Test
    void formatHeader_singularForOne() {
        String s = PlayerRadarLogic.formatHeader(1);
        assertTrue(s.contains("1 player "), "should say '1 player' not '1 players'");
    }

    @Test
    void shouldDraw_followsToggle() {
        assertTrue(PlayerRadarLogic.shouldDraw(true));
        assertEquals(false, PlayerRadarLogic.shouldDraw(false));
    }

    private static String nameFromHash(int hash) {
        // The candidates use .hashCode() of the name. Reverse by trial.
        String[] names = {"Near", "Mid", "Far", "Alice", "Bob", "Carol"};
        for (String n : names) {
            if (n.hashCode() == hash) return n;
        }
        return "?";
    }
}
