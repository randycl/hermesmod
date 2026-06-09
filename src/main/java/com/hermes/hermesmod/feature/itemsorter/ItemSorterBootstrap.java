package com.hermes.hermesmod.feature.itemsorter;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

/**
 * Fabric wiring for the <b>Item Sorter</b> feature.
 *
 * <p>Registers:
 * <ul>
 *   <li>1 block: {@code hermesmod:item_sorter}
 *   <li>1 block item (the in-hand form): {@code hermesmod:item_sorter}
 *   <li>1 block entity type: {@code hermesmod:item_sorter}
 *   <li>1 screen handler type: {@code hermesmod:item_sorter}
 *   <li>1 C2S payload: {@code hermesmod:item_sorter_update_face}
 * </ul>
 *
 * <p>The block entity's per-tick work (drain buffer to
 * OUTPUT-face inventories) is registered via
 * {@link ItemSorterBlock#getTicker}.
 */
public final class ItemSorterBootstrap {

    public static final Identifier BLOCK_ID =
            Identifier.of(HermesMod.MOD_ID, "item_sorter");

    public static final RegistryKey<Block> BLOCK_KEY =
            RegistryKey.of(RegistryKeys.BLOCK, BLOCK_ID);

    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, BLOCK_ID);

    public static Block BLOCK;
    public static Item ITEM;
    public static net.minecraft.block.entity.BlockEntityType<ItemSorterBlockEntity> BLOCK_ENTITY_TYPE;
    public static net.minecraft.screen.ScreenHandlerType<ItemSorterScreenHandler> SCREEN_HANDLER_TYPE;

    private ItemSorterBootstrap() {}

    public static void register() {
        // ---- Block ----
        BLOCK = new ItemSorterBlock(AbstractBlock.Settings.create()
                .registryKey(BLOCK_KEY)
                .mapColor(MapColor.IRON_GRAY)
                .strength(0.8f)
                .sounds(BlockSoundGroup.STONE)
                .requiresTool());
        Registry.register(Registries.BLOCK, BLOCK_KEY, BLOCK);

        // ---- Block entity type ----
        BLOCK_ENTITY_TYPE = FabricBlockEntityTypeBuilder.create(
                        ItemSorterBlockEntity::new, BLOCK)
                .build();
        Registry.register(Registries.BLOCK_ENTITY_TYPE,
                Identifier.of(HermesMod.MOD_ID, "item_sorter"),
                BLOCK_ENTITY_TYPE);

        // ---- Block item ----
        BlockItem blockItem = new BlockItem(BLOCK, new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(DataComponentTypes.ITEM_MODEL,
                        BLOCK_ID.withPath("block/item_sorter")));
        ITEM = blockItem;
        Registry.register(Registries.ITEM, ITEM_KEY, blockItem);

        // ---- Screen handler type ----
        // 1.0.32: use ExtendedScreenHandlerType to pass the
        // sorter's BlockPos from server to client. The client
        // needs the BlockPos to build C2S face-update
        // payloads on button clicks. Without the extended
        // type, the client-side screen handler is built with
        // a null sorterPos (the vanilla SimpleInventory
        // fallback) and the packet is never sent — every
        // button click becomes a silent no-op.
        SCREEN_HANDLER_TYPE = Registry.register(
                Registries.SCREEN_HANDLER,
                Identifier.of(HermesMod.MOD_ID, "item_sorter"),
                new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType<>(
                        ItemSorterScreenHandler::new,
                        net.minecraft.util.math.BlockPos.PACKET_CODEC));

        // ---- C2S payload for face-mode / pass-through updates ----
        ItemSorterUpdateFacePayload.register();
    }
}
