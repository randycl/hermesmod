package com.hermes.hermesmod.feature.leaves;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Fabric wiring for the <b>Fast Leaf Decay</b> feature.
 *
 * <p>On a player breaking a log, the {@link #afterBlockBreak} hook
 * scans a wide area around the broken log for leaves. Each leaf that
 * has no non-leaf, non-air neighbor (a "local orphan") is queued for
 * scheduled removal. The {@link #tick(ServerWorld)} method is invoked
 * once per server tick to advance the schedule and break blocks whose
 * timer has expired.
 *
 * <p>The class is <b>stateless from the perspective of pure logic</b>:
 * its local-orphan check uses {@link FastLeafDecayLogic} which has no
 * Fabric dependencies and is unit-tested directly.
 *
 * <h2>1.0.21: local-orphan check</h2>
 *
 * <p>1.0.0..1.0.20 used a BFS-based approach: for each leaf within
 * the scan radius, do a BFS through connected leaves to find the
 * nearest log within a BFS radius; if no log is reachable, the leaf
 * decays. The user reported that this was either too aggressive
 * (decaying leaves from other trees) or completely off (no decay at
 * all even when leaves were clearly floating).
 *
 * <p>The 1.0.21 fix replaces the BFS with a <b>local orphan check</b>
 * per the user's spec: a leaf decays if and only if all 6 of its
 * direct neighbors are air or other leaves. If even one neighbor is
 * a non-air, non-leaf block (wood, solid, anything), the leaf is
 * locally supported and stays put.
 *
 * <p>This is simpler, faster, and more predictable. The scan radius
 * is widened to 12 blocks (was 7) so leaves in the wider area are
 * caught in a single pass.
 */
public final class FastLeafDecay implements PlayerBlockBreakEvents.After {
    /** Tracked decay schedules: position → ticks until removal. */
    private final Map<BlockPos, Integer> schedule = new HashMap<>();

    /** Search radius around the broken log for the initial leaf scan. */
    private int radius = 12;

    /** Initial delay (in ticks) before a leaf is considered for decay. */
    private int baseDelay = 10;

    /** Singleton instance used by the bootstrap. */
    public static final FastLeafDecay INSTANCE = new FastLeafDecay();

    private FastLeafDecay() {}

    /** Wire the singleton into the fabric event bus. */
    public void register() {
        PlayerBlockBreakEvents.AFTER.register(this);
        // Drive the per-tick decay schedule. Without this hook the
        // leaves are queued in `schedule` but never actually decay.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var world : server.getWorlds()) {
                INSTANCE.tick(world);
            }
        });
    }

    @Override
    public void afterBlockBreak(World world, net.minecraft.entity.player.PlayerEntity player,
                                BlockPos pos, BlockState state,
                                net.minecraft.block.entity.BlockEntity blockEntity) {
        if (world.isClient()) {
            return;
        }
        if (!FastLeafDecayLogic.isLog(state)) {
            return;
        }
        // Scan a 3D box around the broken log and queue any leaf
        // that is a "local orphan" (all 6 neighbors are air or
        // other leaves — no wood, no solid, no anything else).
        // The local check is per-leaf, no BFS.
        int queued = 0;
        for (BlockPos candidate : neighbours3D(pos, radius)) {
            BlockState s = world.getBlockState(candidate);
            if (!FastLeafDecayLogic.isDecayingLeaf(s)) {
                continue;
            }
            if (FastLeafDecayLogic.isLocalOrphan(world, candidate)) {
                schedule.put(candidate.toImmutable(), baseDelay);
                queued++;
            }
        }
        if (queued > 0) {
            HermesMod.LOGGER.info(
                    "[FastLeafDecay] 1.0.21 log break at {}: queued {} local-orphan leaves within {} blocks",
                    pos.toShortString(), queued, radius);
        } else {
            HermesMod.LOGGER.debug(
                    "[FastLeafDecay] 1.0.21 log break at {}: no local-orphan leaves within {} blocks",
                    pos.toShortString(), radius);
        }
    }

    /**
     * Per-tick advance. Public so the server-tick bootstrap can call it.
     * @return number of blocks removed this tick (for tests/logging).
     */
    public int tick(ServerWorld world) {
        if (schedule.isEmpty()) {
            return 0;
        }
        int removed = 0;
        var it = schedule.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            int remaining = e.getValue() - 1;
            if (remaining <= 0) {
                BlockPos p = e.getKey();
                if (FastLeafDecayLogic.isDecayingLeaf(world.getBlockState(p))) {
                    world.breakBlock(p, true);
                    removed++;
                }
                it.remove();
            } else {
                e.setValue(remaining);
            }
        }
        if (removed > 0) {
            HermesMod.LOGGER.info("[FastLeafDecay] 1.0.21 removed {} leaves this tick (schedule size now {})",
                    removed, schedule.size());
        }
        return removed;
    }

    /** Test seam: peek the current schedule size. */
    public int scheduleSize() {
        return schedule.size();
    }

    /** Test seam: clear the schedule. */
    public void clear() {
        schedule.clear();
    }

    /** Test seam: register a position directly. */
    public void scheduleForTesting(BlockPos pos, int ticks) {
        schedule.put(pos.toImmutable(), ticks);
    }

    private static BlockPos[] neighbours3D(BlockPos origin, int r) {
        int side = r * 2 + 1;
        int volume = side * side * side;
        BlockPos[] out = new BlockPos[volume];
        int idx = 0;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    out[idx++] = origin.add(dx, dy, dz);
                }
            }
        }
        return out;
    }
}
