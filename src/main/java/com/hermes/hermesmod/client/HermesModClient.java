package com.hermes.hermesmod.client;

import com.hermes.hermesmod.HermesMod;
import com.hermes.hermesmod.feature.itemsorter.ItemSorterScreen;
import com.hermes.hermesmod.feature.itemsorter.ItemSorterScreenHandler;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screen.ingame.HandledScreens;

/**
 * Client-side bootstrap (1.0.29).
 *
 * <p>This class is the entrypoint for everything that only
 * runs on the client (rendering, screen handlers, keybinds
 * that need the client). The corresponding
 * {@code "client"} entry in {@code fabric.mod.json}
 * registers this class.
 *
 * <h2>Why the Item Sorter GUI was missing (1.0.29 fix)</h2>
 *
 * <p>Pre-1.0.29, the sorter block's
 * {@link com.hermes.hermesmod.feature.itemsorter.ItemSorterBlock#createScreenHandlerFactory}
 * registered a {@code ScreenHandlerType} on the server, and
 * the server could tell the client "open screen X". But the
 * client never knew how to <em>render</em> screen X — there
 * was no {@link HandledScreens#register} call and no
 * {@code HandledScreen} subclass. The result: the server
 * sent the open packet, the client received it, found no
 * matching screen registration, and silently dropped it.
 * The player saw no GUI.
 *
 * <p>The fix is two lines of registration here, plus a
 * {@link ItemSorterScreen} class that knows how to draw
 * the sorter's inventory + the two flag toggle buttons.
 */
public class HermesModClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        HermesMod.LOGGER.info("[HermesMod v{}] client bootstrap — registering screens",
                HermesMod.VERSION);

        // The sorter GUI. The factory in the server-side
        // ItemSorterBootstrap creates the screen handler
        // with a SimpleInventory placeholder on the client;
        // the vanilla slot-sync machinery then fills the
        // slots from the server's real state. This
        // registration is what tells the client "when you
        // see a ScreenHandler of type X, render screen Y
        // for it".
        HandledScreens.register(ItemSorterScreenHandler.ITEM_SORTER_SCREEN_HANDLER_TYPE,
                ItemSorterScreen::new);
    }
}
