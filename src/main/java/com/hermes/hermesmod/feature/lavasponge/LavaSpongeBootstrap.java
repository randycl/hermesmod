package com.hermes.hermesmod.feature.lavasponge;

import com.hermes.hermesmod.HermesMod;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.HashSet;
import java.util.Set;

/**
 * Fabric wiring for the <b>Lava Sponge</b> feature.
 *
 * <p>Registers:
 * <ul>
 *   <li>The block itself ({@code hermesmod:lava_sponge}).</li>
 *   <li>Its block-entity type for storing the absorbed-lava count.</li>
 *   <li>Per-block-absorption logic in {@link LavaSpongeBlock#onBlockAdded}.</li>
 *   <li>Per-player release logic in {@link LavaSpongeBlock#onUseWithItem}.</li>
 * </ul>
 */
public final class LavaSpongeBootstrap {

    public static final Identifier BLOCK_ID =
            Identifier.of(HermesMod.MOD_ID, "lava_sponge");

    public static final RegistryKey<Block> BLOCK_KEY =
            RegistryKey.of(RegistryKeys.BLOCK, BLOCK_ID);

    /** Registry key for the block's in-inventory item form. */
    public static final RegistryKey<Item> ITEM_KEY =
            RegistryKey.of(RegistryKeys.ITEM, BLOCK_ID);

    /**
     * The actual block instance. Created and registered in
     * {@link #register()}. A separate BlockEntityType is built
     * once the block exists.
     */
    public static Block BLOCK;

    public static BlockEntityType<LavaSpongeBlockEntity> BLOCK_ENTITY_TYPE;

    private LavaSpongeBootstrap() {}

    /** Called from {@code HermesMod#onInitialize}. */
    public static void register() {
        // Build the block first so the BlockEntityType can reference it.
        BLOCK = new LavaSpongeBlock(AbstractBlock.Settings.create()
                .registryKey(BLOCK_KEY)
                .mapColor(MapColor.BRIGHT_RED)
                .strength(0.6f)
                .sounds(BlockSoundGroup.SPONGE));
        Registry.register(Registries.BLOCK, BLOCK_KEY, BLOCK);

        // Build the BlockEntityType that points to the block.
        BLOCK_ENTITY_TYPE = FabricBlockEntityTypeBuilder.create(
                LavaSpongeBlockEntity::new, BLOCK).build();
        Registry.register(Registries.BLOCK_ENTITY_TYPE,
                Identifier.of(HermesMod.MOD_ID, "lava_sponge"),
                BLOCK_ENTITY_TYPE);

        // 1.21.4: blocks need an explicit Item registered so they
        // can be /give-n, appear in creative, and be held in hand.
        // The ITEM_MODEL data component points the in-hand icon at
        // the block's model.
        BlockItem blockItem = new BlockItem(BLOCK, new Item.Settings()
                .registryKey(ITEM_KEY)
                .component(DataComponentTypes.ITEM_MODEL,
                        BLOCK_ID.withPath("block/lava_sponge")));
        Registry.register(Registries.ITEM, ITEM_KEY, blockItem);

        // Optional: keep a tick handler reserved for future use.
        ServerTickEvents.END_SERVER_TICK.register(LavaSpongeBootstrap::onServerTick);
    }

    private static void onServerTick(net.minecraft.server.MinecraftServer server) {
        // No-op: per-tick behavior is handled by the block's
        // onBlockAdded + onUseWithItem. The tick hook is kept here
        // so future enhancements have a registered slot.
    }
}
