package com.hermes.hermesmod.feature.ores;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/**
 * The custom item registered as {@code hermesmod:ores_compass}.
 *
 * <p>Pointing logic lives in {@link OresCompassBootstrap}; this class
 * is just the item form with a fancy name + glint.
 */
public class OresCompassItem extends Item {
    public OresCompassItem(Settings settings) {
        super(settings);
    }

    @Override
    public Text getName(ItemStack stack) {
        return Text.literal("§bOres Compass");
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }

    @Override
    public ActionResult use(World world, net.minecraft.entity.player.PlayerEntity user, Hand hand) {
        return ActionResult.PASS;
    }
}
