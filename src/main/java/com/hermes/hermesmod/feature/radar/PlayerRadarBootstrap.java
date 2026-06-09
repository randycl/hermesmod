package com.hermes.hermesmod.feature.radar;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric wiring for the <b>Player Radar</b> feature.
 *
 * <p>Registers a key binding (default {@code R}) that toggles the
 * radar. While toggled, a HUD overlay shows other players in
 * {@link PlayerRadarLogic#DEFAULT_RADIUS} blocks, sorted by distance.
 */
public final class PlayerRadarBootstrap {

    /** Id of the key binding, used for options save. */
    private static final String KB_CATEGORY = HermesMod.MOD_ID + ".keys";
    public static final String KB_ID = "radar_toggle";

    /** The actual key binding instance. */
    public static final KeyBinding TOGGLE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.hermesmod.radar_toggle",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            KB_CATEGORY));

    /** Whether the radar is currently shown. */
    private static boolean toggled = false;

    private PlayerRadarBootstrap() {}

    /** Call from {@code HermesMod#onInitialize} (or client init). */
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (TOGGLE.wasPressed()) {
                toggled = !toggled;
                HermesMod.LOGGER.info("[PlayerRadar] toggled {}", toggled);
            }
        });
        HudRenderCallback.EVENT.register(PlayerRadarBootstrap::renderHud);
    }

    /** Test seam: get current toggle state. */
    public static boolean isToggled() { return toggled; }

    /** Test seam: set the toggle state. */
    public static void setToggled(boolean t) { toggled = t; }

    private static void renderHud(DrawContext ctx, net.minecraft.client.render.RenderTickCounter tickCounter) {
        if (!PlayerRadarLogic.shouldDraw(toggled)) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            return;
        }
        // Build candidate list of other players with squared distance.
        List<int[]> candidates = new ArrayList<>();
        var self = client.player.getPos();
        for (var p : client.world.getPlayers()) {
            if (p == client.player) continue;
            double dx = p.getX() - self.x;
            double dy = p.getY() - self.y;
            double dz = p.getZ() - self.z;
            int sq = (int) (dx * dx + dy * dy + dz * dz);
            int nameHash = p.getName().getString().hashCode();
            candidates.add(new int[]{(int) dx, (int) dy, (int) dz, sq, nameHash});
        }
        int radius = PlayerRadarLogic.DEFAULT_RADIUS;
        List<int[]> near = PlayerRadarLogic.findWithin(
                candidates, radius * radius, PlayerRadarLogic.DEFAULT_MAX_ENTRIES);
        // Render at top-left.
        int y = 8;
        ctx.drawText(client.textRenderer,
                Text.literal(stripFormatting(PlayerRadarLogic.formatHeader(near.size()))),
                8, y, 0xFFFFFFFF, true);
        y += 12;
        for (int[] c : near) {
            String name = nameOfHash(c[4], client);
            double dist = Math.sqrt(c[3]);
            ctx.drawText(client.textRenderer,
                    Text.literal(stripFormatting(PlayerRadarLogic.formatEntry(name, dist))),
                    8, y, 0xFFFFFFFF, true);
            y += 12;
        }
    }

    private static String stripFormatting(String s) {
        return s.replaceAll("§.", "");
    }

    /** Resolve a hashCode back to a player name. Tiny O(N) lookup. */
    private static String nameOfHash(int hash, MinecraftClient client) {
        for (var p : client.world.getPlayers()) {
            if (p.getName().getString().hashCode() == hash) {
                return p.getName().getString();
            }
        }
        return "?";
    }
}
