package com.hermes.hermesmod.feature.totem;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;

/**
 * The custom item registered as
 * {@code hermesmod:totem_of_keeping}. Single-use, gives the holder a
 * "saved from death" effect when their HP would drop to 0.
 *
 * <p>Most of the work happens server-side in
 * {@link TotemOfKeepingBootstrap#applyKeep} — this class is just the
 * item form.
 */
public class TotemOfKeepingItem extends Item {
    public TotemOfKeepingItem(Settings settings) {
        super(settings);
    }

    @Override
    public Text getName(ItemStack stack) {
        return Text.literal("§6Totem of Keeping");
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }

    @Override
    public ActionResult use(World world, net.minecraft.entity.player.PlayerEntity user,
                                    net.minecraft.util.Hand hand) {
        // Just a description item — no use action, so it cannot be eaten or thrown.
        return ActionResult.PASS;
    }
}
