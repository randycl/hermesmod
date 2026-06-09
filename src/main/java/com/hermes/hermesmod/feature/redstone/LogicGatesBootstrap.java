package com.hermes.hermesmod.feature.redstone;

import com.hermes.hermesmod.HermesMod;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Bootstrap for the 5 redstone logic gates (AND, OR, XOR, NAND, NOR).
 *
 * <p>Registers 5 {@link Block} instances and 5 {@link BlockItem}
 * instances. Each gate has its own block, its own item, its own
 * model, its own texture, and its own blockstate JSON.
 *
 * <p>The 5 gates share a {@link LogicGateBlock} base class and
 * delegate the boolean computation to {@link LogicGatesLogic}.
 *
 * <h2>Why static {@code register()}</h2>
 *
 * <p>The static initializer at class-load time creates and
 * registers the 5 blocks and 5 items. {@link #register()} is a
 * no-op for symmetry with the other feature bootstraps that
 * perform work in {@code onInitialize}. Calling it from
 * {@code HermesMod#onInitialize} just forces the static block to
 * run.
 */
public final class LogicGatesBootstrap {
    /** All 5 gate blocks, in declaration order (AND, OR, XOR, NAND, NOR). */
    public static final List<Block> GATE_BLOCKS = new ArrayList<>();
    /** All 5 gate items, in declaration order (AND, OR, XOR, NAND, NOR). */
    public static final List<Item> GATE_ITEMS = new ArrayList<>();

    public static final Block AND_GATE;
    public static final Block OR_GATE;
    public static final Block XOR_GATE;
    public static final Block NAND_GATE;
    public static final Block NOR_GATE;

    public static final Item AND_GATE_ITEM;
    public static final Item OR_GATE_ITEM;
    public static final Item XOR_GATE_ITEM;
    public static final Item NAND_GATE_ITEM;
    public static final Item NOR_GATE_ITEM;

    static {
        AND_GATE  = registerBlock("logic_gate_and",  new AndGateBlock(baseSettings("logic_gate_and")));
        OR_GATE   = registerBlock("logic_gate_or",   new OrGateBlock(baseSettings("logic_gate_or")));
        XOR_GATE  = registerBlock("logic_gate_xor",  new XorGateBlock(baseSettings("logic_gate_xor")));
        NAND_GATE = registerBlock("logic_gate_nand", new NandGateBlock(baseSettings("logic_gate_nand")));
        NOR_GATE  = registerBlock("logic_gate_nor",  new NorGateBlock(baseSettings("logic_gate_nor")));

        AND_GATE_ITEM  = registerItem("logic_gate_and",  AND_GATE);
        OR_GATE_ITEM   = registerItem("logic_gate_or",   OR_GATE);
        XOR_GATE_ITEM  = registerItem("logic_gate_xor",  XOR_GATE);
        NAND_GATE_ITEM = registerItem("logic_gate_nand", NAND_GATE);
        NOR_GATE_ITEM  = registerItem("logic_gate_nor",  NOR_GATE);
    }

    private LogicGatesBootstrap() {}

    /**
     * Forces the static initializer to run, registering all 5
     * blocks and items with the vanilla registries. Called from
     * {@code HermesMod#onInitialize}.
     */
    public static void register() {
        // No-op: registration happens in the static initializer
        // above. This method exists so HermesMod can call it
        // uniformly with the other feature bootstraps.
    }

    /**
     * Build a fresh {@link AbstractBlock.Settings} for a gate
     * with the given registry key. Each gate has its own key so
     * {@code /setblock hermesmod:logic_gate_xor} resolves to
     * the XOR gate, not the AND gate.
     */
    private static AbstractBlock.Settings baseSettings(String name) {
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK,
                Identifier.of(HermesMod.MOD_ID, name));
        return AbstractBlock.Settings.create()
                .registryKey(key)
                .mapColor(MapColor.STONE_GRAY)
                .strength(0.5f)
                .sounds(BlockSoundGroup.STONE);
    }

    private static Block registerBlock(String name, Block block) {
        Identifier id = Identifier.of(HermesMod.MOD_ID, name);
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, id);
        GATE_BLOCKS.add(block);
        return Registry.register(Registries.BLOCK, key, block);
    }

    private static Item registerItem(String name, Block block) {
        Identifier id = Identifier.of(HermesMod.MOD_ID, name);
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);
        // 1.21.4: blocks need an explicit Item registered so they
        // can be /give-n, appear in creative, and be held in hand.
        // The ITEM_MODEL data component points the in-hand icon at
        // the block's model (matching the LavaSpongeBootstrap pattern).
        BlockItem item = new BlockItem(block, new Item.Settings()
                .registryKey(key)
                .component(DataComponentTypes.ITEM_MODEL,
                        id.withPath("block/" + name)));
        GATE_ITEMS.add(item);
        return Registry.register(Registries.ITEM, key, item);
    }
}
