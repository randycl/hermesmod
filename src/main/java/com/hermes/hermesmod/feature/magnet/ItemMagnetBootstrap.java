package com.hermes.hermesmod.feature.magnet;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/**
 * Fabric wiring for the <b>Item Magnet</b> feature.
 *
 * <p>Wearing the Magnet Ring (in any inventory slot) pulls dropped
 * item entities within {@link ItemMagnetLogic#RADIUS} blocks toward
 * the player at a fixed rate every server tick.
 *
 * <p>Strategy:
 * <ol>
 *   <li>Register a server-tick handler.</li>
 *   <li>For each online player with the magnet in their inventory,
 *       find nearby {@link ItemEntity} instances and apply a velocity
 *       toward the player proportional to distance.</li>
 *   <li>Use a cap on horizontal speed so the items don't shoot past
 *       the player.</li>
 * </ol>
 */
public final class ItemMagnetBootstrap {

    /** Item id: {@code hermesmod:magnet_ring}. */
    public static final Identifier ITEM_ID =
            Identifier.of(HermesMod.MOD_ID, "magnet_ring");

    /** Registry key for the item registration. */
    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, ITEM_ID);

    /** Item instance — built ONCE inside {@link #register()}, then reused. */
    private static Item itemInstance;

    /** Item instance accessor used by other parts of the mod. */
    public static Item item() {
        return itemInstance;
    }

    private ItemMagnetBootstrap() {}

    /** Called from {@code HermesMod#onInitialize}. */
    public static void register() {
        // Build the item ONCE in a registry-aware context. Reusing
        // the same instance in onServerTick avoids the "registry
        // can't create intrusive holders" crash that the lambda
        // version produced (because the lambda would create a new
        // Item on every tick call).
        itemInstance = new Item(new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(DataComponentTypes.ITEM_MODEL,
                        ITEM_ID.withPath("item/magnet_ring"))
                .maxCount(1)
                .rarity(net.minecraft.util.Rarity.UNCOMMON));
        // Register the item.
        Registry.register(Registries.ITEM, ITEM_KEY, itemInstance);
        // Drive the per-tick magnet pull.
        ServerTickEvents.END_SERVER_TICK.register(ItemMagnetBootstrap::onServerTick);
    }

    private static void onServerTick(net.minecraft.server.MinecraftServer server) {
        for (net.minecraft.server.network.ServerPlayerEntity p :
                server.getPlayerManager().getPlayerList()) {
            if (!hasMagnet(p)) continue;
            pullItems(p);
        }
    }

    /** True iff the player has at least one magnet ring in their inventory. */
    static boolean hasMagnet(PlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) {
            if (inv.getStack(i).getItem() == item()) return true;
        }
        return false;
    }

    /**
     * For every item entity in the player's pull radius, apply a
     * velocity toward the player. Uses squared-distance math to
     * avoid the sqrt cost on most calls.
     */
    private static void pullItems(PlayerEntity player) {
        World world = player.getWorld();
        if (world.isClient()) return;
        ServerWorld sw = (ServerWorld) world;
        double radius = ItemMagnetLogic.RADIUS;
        Box box = player.getBoundingBox().expand(radius);
        List<ItemEntity> items = sw.getEntitiesByClass(ItemEntity.class, box,
                e -> e.isAlive() && !e.cannotPickup()
                        && !ItemMagnetLogic.isOnCooldown(e));
        if (items.isEmpty()) return;
        for (ItemEntity item : items) {
            Vec3d toPlayer = player.getPos().add(0, player.getEyeHeight(player.getPose()) * 0.5, 0)
                    .subtract(item.getPos());
            double dist = toPlayer.length();
            if (dist < 0.01) continue;
            // Velocity grows with closeness (stronger pull when near)
            // but is capped so items don't fly past the player.
            double strength = ItemMagnetLogic.PULL_STRENGTH
                    * Math.min(1.0, ItemMagnetLogic.RADIUS / (dist + 1.0));
            Vec3d vel = toPlayer.normalize().multiply(strength);
            // Cap the horizontal speed to avoid rubber-banding.
            double maxH = ItemMagnetLogic.MAX_PULL_SPEED;
            double horiz = Math.hypot(vel.x, vel.z);
            if (horiz > maxH) {
                double scale = maxH / horiz;
                vel = new Vec3d(vel.x * scale, vel.y, vel.z * scale);
            }
            item.addVelocity(vel.x, vel.y * 0.3, vel.z);   // dampen vertical so items stay grounded
            item.velocityModified = true;
            // Visual sparkle so the player can see the magnet working.
            if (sw.getTime() % 4 == 0) {
                sw.spawnParticles(ParticleTypes.HAPPY_VILLAGER,
                        item.getX(), item.getY() + 0.2, item.getZ(),
                        1, 0.0, 0.1, 0.0, 0.0);
            }
            ItemMagnetLogic.markPulled(item);
        }
    }

    /**
     * Held-item hook so the magnet can show a brief hint when first
     * pulled. (Cosmetic only; the actual pulling happens in
     * {@link #onServerTick}.)
     */
    @SuppressWarnings("unused")
    private static ActionResult onUse(PlayerEntity player, World world, Hand hand) {
        return ActionResult.PASS;
    }
}
