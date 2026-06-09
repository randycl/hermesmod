package com.hermes.hermesmod.feature.treechopper;

import com.hermes.hermesmod.HermesMod;
import com.hermes.hermesmod.feature.veinminer.VeinMinerLogic;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Set;

/**
 * Fabric wiring for the <b>Tree Chopper</b> feature.
 *
 * <p>The Tree Chopper Ring is a wearable item (maxCount 1, UNCOMMON
 * rarity). When the player breaks a log block while the ring is in
 * their inventory (any slot), the mod breaks the entire connected
 * trunk of the same wood type — up to
 * {@link TreeChopperLogic#MAX_TREE_SIZE} blocks — in one pass.
 *
 * <p>Fast Leaf Decay (a separate feature in this mod) handles the
 * leaves: once the trunk is gone, the leaves become local orphans
 * and decay on the next schedule tick. The user typically sees the
 * entire tree vanish in ~0.5s.
 *
 * <p>The BFS is bounded by {@link TreeChopperLogic#MAX_TREE_SIZE}
 * (256). Dark-oak trees have ~80 logs, so this is a 3x safety
 * margin over vanilla's biggest tree. Modded trees that exceed 256
 * will leave a partial trunk standing — the user can finish it by
 * hand or by adjusting the cap.
 *
 * <p>Trunk-following rule: the BFS expands only into blocks of the
 * SAME block type as the broken log. Crossing wood-type
 * boundaries (e.g. an oak trunk fused with a spruce) is rejected.
 * Diagonal blocks are not followed (six-way neighbors only, same
 * as {@code VeinMinerLogic}).
 */
public final class TreeChopperBootstrap implements PlayerBlockBreakEvents.After {

    /** Item id: {@code hermesmod:tree_chopper_ring}. */
    public static final Identifier ITEM_ID =
            Identifier.of(HermesMod.MOD_ID, "tree_chopper_ring");

    /** Registry key for the item registration. */
    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, ITEM_ID);

    /** Item instance — built ONCE inside {@link #register()}, then reused. */
    private static Item itemInstance;

    /** Item instance accessor used by other parts of the mod. */
    public static Item item() {
        return itemInstance;
    }

    /** Singleton used by the fabric event bus. */
    public static final TreeChopperBootstrap INSTANCE = new TreeChopperBootstrap();

    private TreeChopperBootstrap() {}

    /** Called from {@code HermesMod#onInitialize}. */
    public static void register() {
        // Build the item ONCE in a registry-aware context. Reusing
        // the same instance on every event avoids the "registry
        // can't create intrusive holders" crash that a Supplier
        // factory would produce (because the factory would create
        // a new Item on every event call).
        itemInstance = new Item(new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(DataComponentTypes.ITEM_MODEL,
                        ITEM_ID.withPath("item/tree_chopper_ring"))
                .maxCount(1)
                .rarity(net.minecraft.util.Rarity.UNCOMMON));
        Registry.register(Registries.ITEM, ITEM_KEY, itemInstance);
        PlayerBlockBreakEvents.AFTER.register(INSTANCE);
    }

    @Override
    public void afterBlockBreak(World world, PlayerEntity player, BlockPos pos,
                                BlockState state, net.minecraft.block.entity.BlockEntity blockEntity) {
        if (world.isClient()) {
            return;
        }
        if (!hasRing(player)) {
            return;
        }
        if (!TreeChopperLogic.isLog(state)) {
            return;
        }
        // BFS for the connected same-wood-type trunk. We pass
        // `state` directly as the start value because the world
        // at `pos` is now air (the block was already broken
        // before AFTER fires). Without this, the BFS would
        // immediately return empty even though the rest of the
        // tree is intact.
        Block originBlock = state.getBlock();
        Set<BlockPos> tree = VeinMinerLogic.findConnected(
                world::getBlockState, pos, state,
                s -> s.getBlock() == originBlock,
                TreeChopperLogic.MAX_TREE_SIZE);
        // Remove origin (already broken) and break the rest.
        tree.remove(pos);
        if (tree.isEmpty()) {
            return;
        }
        ServerWorld sw = (ServerWorld) world;
        for (BlockPos p : tree) {
            BlockState s = sw.getBlockState(p);
            if (s.getBlock() == originBlock) {
                Block.dropStacks(s, sw, p, blockEntity, player, player.getMainHandStack());
                sw.breakBlock(p, false);   // no drops — we just dropped manually
            }
        }
        HermesMod.LOGGER.debug("[TreeChopper] chopped {} additional log blocks at {}",
                tree.size(), pos.toShortString());
    }

    /**
     * True iff the player has at least one tree-chopper ring in
     * their inventory. Same shape as the magnet ring's helper so
     * the user can mix and match accessories.
     */
    static boolean hasRing(PlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.getStack(i).getItem() == item()) return true;
        }
        return false;
    }
}
