package com.hermes.hermesmod.feature.respawn;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Fabric wiring for the <b>Auto-Respawn Anchor</b> feature.
 *
 * <p>Strategy: we <b>do not intercept the right-click</b> on the
 * respawn anchor. Vanilla already handles the "consume 1 glowstone
 * to add 1 charge" behavior correctly. Instead, the mod only adds a
 * per-server-tick observer that, every 5 seconds, scans the player's
 * 16-block radius for any respawn anchor with fewer than 4 charges
 * and tops it up to 4. This means:
 *
 * <ul>
 *   <li>Right-click behavior is identical to vanilla.</li>
 *   <li>If the player forgets to charge the anchor, the mod silently
 *       keeps it topped up while the player is in the Nether.</li>
 *   <li>If the player is in the Overworld, vanilla respawn-anchor
 *       behavior is preserved (the anchor can still be placed but
 *       explodes on use, as in vanilla).</li>
 * </ul>
 *
 * <p>This is intentionally non-invasive. Previous versions of this
 * class tried to intercept {@code UseBlockCallback} and ended up
 * double-consuming the glowstone (vanilla also consumes one when
 * passing the event through), which made the mod feel broken. The
 * tick-based approach is simpler and just as useful.
 */
public final class AutoRespawnAnchorBootstrap {

    /** Identifier for the dimension check (kept for documentation). */
    public static final Identifier NETHER_ID = Identifier.ofVanilla("the_nether");

    /** Throttle: only re-check every 5 seconds. */
    public static final long THROTTLE_TICKS = 100L;

    private AutoRespawnAnchorBootstrap() {}

    /** Called from {@code HermesMod#onInitialize}. */
    public static void register() {
        // No UseBlockCallback hook — let vanilla handle the click.
        ServerTickEvents.END_SERVER_TICK.register(AutoRespawnAnchorBootstrap::onServerTick);
    }

    /**
     * Optional click hook retained as a no-op so any future change
     * has a place to add behavior. We intentionally do NOT consume
     * glowstone here — vanilla does that on its own.
     */
    @SuppressWarnings("unused")
    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand,
                                           BlockHitResult hitResult) {
        return ActionResult.PASS;
    }

    private static void onServerTick(net.minecraft.server.MinecraftServer server) {
        long tick = server.getTicks();
        if (tick % THROTTLE_TICKS != 0) return;
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!RespawnAnchorBlock.isNether(p.getWorld())) continue;
            // Walk all positions in a 16-block cube (33³ ≈ 36k blocks,
            // a cheap `getBlockState().isOf(...)` check). The previous
            // stepped scan (every 4 blocks) frequently missed the
            // anchor the player had just placed.
            BlockPos playerPos = p.getBlockPos();
            for (BlockPos candidate : scan3D(playerPos, 16, 1)) {
                if (!p.getWorld().getBlockState(candidate).isOf(Blocks.RESPAWN_ANCHOR)) continue;
                int charges = p.getWorld().getBlockState(candidate).get(RespawnAnchorBlock.CHARGES);
                if (!AutoRespawnAnchorLogic.needsCharge(charges)) continue;
                // RespawnAnchorBlock.charge() does the right thing: it
                // increments the charge count by 1 (no item needed, since
                // this is a server-side "silent" recharge).
                RespawnAnchorBlock.charge(p, p.getWorld(), candidate,
                        p.getWorld().getBlockState(candidate));
                HermesMod.LOGGER.info("[AutoRespawnAnchor] topped up anchor at {} (was {} charges)",
                        candidate, charges);
                // Only top up one per tick per player to keep the cost
                // bounded; the loop will catch any others in 5 seconds.
                break;
            }
        }
    }

    /**
     * Three-dimensional scan: every position in a cube of side
     * {@code 2*radius + 1}, with the given step. Step 1 gives a dense
     * scan; larger steps skip positions (cheaper but may miss blocks).
     */
    static java.util.List<BlockPos> scan3D(BlockPos origin, int radius, int step) {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int dx = -radius; dx <= radius; dx += step) {
            for (int dy = -radius; dy <= radius; dy += step) {
                for (int dz = -radius; dz <= radius; dz += step) {
                    out.add(origin.add(dx, dy, dz));
                }
            }
        }
        return out;
    }
}
