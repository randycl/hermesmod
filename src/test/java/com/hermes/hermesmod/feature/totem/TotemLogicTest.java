package com.hermes.hermesmod.feature.totem;

import net.minecraft.util.math.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TotemLogicTest {

    @Test
    void shouldConsume_fatalDamage() {
        assertTrue(TotemLogic.shouldConsume(2.0f, 5.0f, 1),
                "fatal damage with a totem in inventory should consume");
    }

    @Test
    void shouldConsume_nonFatalDamage() {
        assertFalse(TotemLogic.shouldConsume(20.0f, 1.0f, 1),
                "1 damage on a full-health player is not lethal — totem should not fire");
    }

    @Test
    void shouldConsume_noTotemInInventory() {
        assertFalse(TotemLogic.shouldConsume(1.0f, 5.0f, 0),
                "no totem in inventory means no consumption");
    }

    @Test
    void shouldConsume_exactZeroDamage() {
        assertTrue(TotemLogic.shouldConsume(5.0f, 5.0f, 1),
                "damage that lands the player at exactly 0 is fatal — totem fires");
    }

    @Test
    void shouldConsume_zeroDamage() {
        assertFalse(TotemLogic.shouldConsume(20.0f, 0.0f, 1),
                "zero damage should never fire the totem");
    }

    @Test
    void savedMessage_includesPosition() {
        BlockPos p = new BlockPos(12, 64, -7);
        String msg = TotemLogic.savedMessage(p);
        assertTrue(msg.contains("12"));
        assertTrue(msg.contains("64"));
        assertTrue(msg.contains("-7"));
    }

    @Test
    void savedTitle_isNotEmpty() {
        assertTrue(TotemLogic.savedTitle().length() > 0);
    }

    @Test
    void savedSubtitle_isNotEmpty() {
        assertTrue(TotemLogic.savedSubtitle().length() > 0);
    }
}
