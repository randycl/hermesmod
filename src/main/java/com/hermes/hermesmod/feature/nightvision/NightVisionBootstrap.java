package com.hermes.hermesmod.feature.nightvision;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.UUID;

/**
 * Fabric wiring for the <b>Night Vision Toggle</b> feature.
 *
 * <p>Pressing the {@code N} key (default) toggles a 10-minute
 * night-vision status effect on the local player. When the effect
 * is about to expire (less than {@link NightVisionLogic#REFRESH_THRESHOLD_TICKS}
 * remaining), a server-side tick handler refreshes it.
 */
public final class NightVisionBootstrap {

    private static final String KB_CATEGORY = HermesMod.MOD_ID + ".keys";

    /** The toggle key binding. */
    public static final KeyBinding TOGGLE = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.hermesmod.night_vision_toggle",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            KB_CATEGORY));

    /** Local toggle state. */
    private static boolean toggled = false;

    /** Server-side tracking of which players have it active. */
    private static final HashMap<UUID, Boolean> activeByPlayer = new HashMap<>();

    private NightVisionBootstrap() {}

    /** Call from {@code HermesMod#onInitialize}. */
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (TOGGLE.wasPressed()) {
                toggled = !toggled;
                HermesMod.LOGGER.info("[NightVision] toggled {}", toggled);
                ClientPlayerEntity p = client.player;
                if (p != null) {
                    applyClientEffect(p, toggled);
                }
            }
        });
        ServerTickEvents.END_SERVER_TICK.register((MinecraftServer server) -> {
            long tick = server.getTicks();
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                Boolean wants = activeByPlayer.get(p.getUuid());
                if (wants == null || !wants) continue;
                if (NightVisionLogic.shouldRefresh(currentDuration(p), tick, p.getUuid())) {
                    applyServerEffect(p);
                }
            }
        });
    }

    private static void applyClientEffect(ClientPlayerEntity p, boolean on) {
        int[] spec = NightVisionLogic.newEffectSpec();
        var inst = new StatusEffectInstance(StatusEffects.NIGHT_VISION,
                spec[1], spec[2], false, false);
        if (on) {
            p.addStatusEffect(inst);
        } else {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
    }

    private static void applyServerEffect(ServerPlayerEntity p) {
        int[] spec = NightVisionLogic.newEffectSpec();
        // spec: {key=0, duration, amplifier}
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,
                spec[1], spec[2], false, false));
    }

    /** Test seam: current remaining duration of the night-vision effect on a player. */
    static int currentDuration(ServerPlayerEntity p) {
        var e = p.getStatusEffect(StatusEffects.NIGHT_VISION);
        return e == null ? 0 : e.getDuration();
    }

    /** Test seam: get the server-side active map. */
    public static HashMap<UUID, Boolean> activeMap() {
        return activeByPlayer;
    }

    /** Test seam: set toggle state. */
    public static void setToggled(boolean t) { toggled = t; }
    /** Test seam: get toggle state. */
    public static boolean isToggled() { return toggled; }
}
