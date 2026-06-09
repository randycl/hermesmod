package com.hermes.hermesmod.feature.totem;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.function.Supplier;

/**
 * Fabric wiring for the <b>Totem of Keeping</b> feature.
 *
 * <p>Registers a custom {@link TotemOfKeepingItem}. The save-from-death
 * behavior is hooked via
 * {@link ServerLivingEntityEvents#ALLOW_DEATH}: when a
 * {@link ServerPlayerEntity} is about to die, if they have a totem in
 * inventory, the death is cancelled, HP is set to 1, the totem is
 * consumed, and the player is given absorption + slowness + a title.
 *
 * <p>This is the modern 1.21.4 replacement for the removed
 * {@code LivingHurtCallback}: we cancel the death event itself
 * (rather than a damage event), which guarantees the save happens
 * before any respawn logic runs.
 *
 * <p><b>Note on 1.21.4:</b> the {@link Item} constructor in this
 * Minecraft version requires the {@link Item.Settings} to have a
 * {@code registryKey} set. We build the Item inside
 * {@link #register()} (called from the mod initializer, which runs
 * after Minecraft's registry bootstrap) and stash it behind a
 * {@link Supplier}.
 */
public final class TotemOfKeepingBootstrap {

    /** Mod-namespaced id of the totem item. */
    public static final Identifier ITEM_ID = Identifier.of(HermesMod.MOD_ID, "totem_of_keeping");

    /** Registry key for the totem item. */
    public static final RegistryKey<Item> ITEM_KEY = RegistryKey.of(RegistryKeys.ITEM, ITEM_ID);

    /** Lazy supplier of the registered item. */
    private static Supplier<Item> itemSupplier;

    /** Convenience accessor used by the rest of the mod. */
    public static Item item() {
        if (itemSupplier == null) {
            throw new IllegalStateException("TotemOfKeepingBootstrap.register() not called yet");
        }
        return itemSupplier.get();
    }

    private TotemOfKeepingBootstrap() {}

    /** Call from {@code HermesMod#onInitialize} to register everything. */
    public static void register() {
        // Build the Item after Minecraft's registry bootstrap has run.
        // We set the ITEM_MODEL data component explicitly so that the
        // item model is guaranteed to resolve to our JSON file, even
        // if the auto-discovery path changes in a future Fabric version.
        Item totem = new TotemOfKeepingItem(new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(net.minecraft.component.DataComponentTypes.ITEM_MODEL,
                        ITEM_ID.withPath("item/totem_of_keeping"))
                .maxCount(1)
                .rarity(net.minecraft.util.Rarity.UNCOMMON));
        Registry.register(Registries.ITEM, ITEM_KEY, totem);
        itemSupplier = () -> totem;

        // Primary save hook: intercept the death event. Returning false
        // here cancels the death entirely. The doc on ALLOW_DEATH
        // explicitly recommends that mods cancel death *and* set the
        // player's health to keep them alive.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayerEntity player)) {
                return true;   // not a player, let the death happen
            }
            if (!consumeOne(player)) {
                return true;   // no totem, let the death happen
            }
            applyKeep(player, player.getBlockPos());
            // Cancel the death.
            return false;
        });

        // Backstop: a per-tick health check catches the rare case where
        // a damage source bypasses the death event entirely (e.g. /kill).
        // This is a safety net, not the primary save path.
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                if (p.isDead() || p.isSpectator() || p.isRemoved()) {
                    continue;
                }
                if (p.getHealth() <= 0.5f && p.getHealth() > 0f) {
                    if (consumeOne(p)) {
                        applyKeep(p, p.getBlockPos());
                    }
                }
            }
        });
    }

    /**
     * @return true if a totem was found and removed from inventory.
     */
    static boolean consumeOne(PlayerEntity p) {
        PlayerInventory inv = p.getInventory();
        Item totem = item();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            if (s.getItem() == totem) {
                s.decrement(1);
                return true;
            }
        }
        return false;
    }

    /** Apply the keep-alive effect: HP, absorption, slowness, message, particles. */
    static void applyKeep(PlayerEntity p, BlockPos where) {
        p.setHealth(TotemLogic.SAVED_HP);
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.ABSORPTION,
                TotemLogic.ABSORPTION_TICKS,
                TotemLogic.ABSORPTION_LEVEL - 1,
                false, true, true));
        p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                net.minecraft.entity.effect.StatusEffects.SLOWNESS,
                TotemLogic.SLOWNESS_TICKS,
                TotemLogic.SLOWNESS_AMPLIFIER,
                false, true, true));
        if (p instanceof ServerPlayerEntity sp) {
            sp.sendMessage(Text.literal(strip(TotemLogic.savedMessage(where))), false);
            sp.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket(10, 40, 10));
            sp.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.SubtitleS2CPacket(
                    Text.literal(strip(TotemLogic.savedSubtitle()))));
            sp.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.TitleS2CPacket(
                    Text.literal(strip(TotemLogic.savedTitle()))));
        }
        HermesMod.LOGGER.info("[TotemOfKeeping] saved player {} at {}",
                p.getName().getString(), where);
    }

    /** Strip Minecraft formatting codes (e.g. {@code §6}) for plain logs. */
    private static String strip(String s) {
        return s.replaceAll("§.", "");
    }
}
