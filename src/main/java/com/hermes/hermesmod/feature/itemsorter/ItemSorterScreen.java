package com.hermes.hermesmod.feature.itemsorter;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

/**
 * Client-side screen for the <b>Item Sorter</b> GUI (1.0.32).
 *
 * <h2>Layout (1.0.32)</h2>
 *
 * <pre>
 *   y=8   . F . . . . . . . .      ← filter slot (x=80)
 *   y=26  [B B B B B ]              ← 5 buffer slots (x=8..88)
 *   y=50  [DOWN:INPUT ] [PT:OFF ]   ← face row 1: DOWN
 *   y=70  [NORTH:DIS  ] [PT:OFF ]   ← face row 2: NORTH
 *   y=90  [EAST:DIS   ] [PT:OFF ]   ← face row 3: EAST
 *   y=110 [SOUTH:DIS  ] [PT:OFF ]   ← face row 4: SOUTH
 *   y=130 [UP:DIS     ] [PT:OFF ]   ← face row 5: UP
 *   y=150 [WEST:DIS   ] [PT:OFF ]   ← face row 6: WEST
 *   y=180 [P P P P P P P P P]        ← player inventory row 1
 *   y=198 [P P P P P P P P P]
 *   y=216 [P P P P P P P P P]
 *   y=234 [H H H H H H H H H]        ← player hotbar
 *   y=252 (end of background)
 * </pre>
 *
 * <p>Each face has 2 buttons: a "mode" button (cycles
 * DISABLED → INPUT → OUTPUT → DISABLED) and a "pass-through"
 * button (toggles on/off). All button clicks are sent to the
 * server via {@link ItemSorterUpdateFacePayload}; the server
 * mutates the BlockState and the change syncs back to all
 * clients.
 *
 * <h2>Button rendering</h2>
 *
 * <p>Button labels are rebuilt on every render frame to
 * reflect the live BlockState. This means: the server
 * mutates the state, the chunk-update packet arrives, the
 * client's view of the state changes, and the button labels
 * update on the next frame. No client-side state cache to
 * keep in sync.
 */
public class ItemSorterScreen extends HandledScreen<ItemSorterScreenHandler> {

    private static final Identifier TEXTURE =
            Identifier.ofVanilla("textures/gui/container/hopper.png");

    /** Width of the vanilla small-inventory background. */
    private static final int BACKGROUND_WIDTH = 176;

    /**
     * 1.0.32: tall background to fit the 6 face rows (2 buttons
     * each = 12 widgets) plus the filter/buffer slots and the
     * player inventory.
     */
    private static final int BACKGROUND_HEIGHT = 252;

    /** Y of the first face row. */
    private static final int FACE_ROW_START_Y = 50;
    /** Height of each face row. */
    private static final int FACE_ROW_HEIGHT = 20;
    /** X of the mode button (left column). */
    private static final int MODE_BUTTON_X = 8;
    /** X of the pass-through button (right column). */
    private static final int PT_BUTTON_X = 92;
    /** Width of each face button. */
    private static final int FACE_BUTTON_WIDTH = 80;
    /** Height of each face button. */
    private static final int FACE_BUTTON_HEIGHT = 18;

    /** Y of the player inventory's first row. */
    private static final int PLAYER_INVENTORY_Y = 180;

    /** Mode buttons indexed by Direction.ordinal() (UP=0..WEST=5). */
    private final ButtonWidget[] modeButtons = new ButtonWidget[6];
    /** Pass-through buttons indexed by Direction.ordinal(). */
    private final ButtonWidget[] ptButtons = new ButtonWidget[6];

    public ItemSorterScreen(ItemSorterScreenHandler handler,
                            PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundHeight = BACKGROUND_HEIGHT;
        this.playerInventoryTitleY = 170;
    }

    @Override
    protected void init() {
        super.init();
        this.titleX = (this.backgroundWidth - this.textRenderer.getWidth(this.title)) / 2;
        Direction[] faces = Direction.values();
        for (int i = 0; i < faces.length; i++) {
            Direction face = faces[i];
            int rowY = this.y + FACE_ROW_START_Y + i * FACE_ROW_HEIGHT;
            // Mode button: cycles DISABLED → INPUT → OUTPUT.
            this.modeButtons[i] = ButtonWidget.builder(
                    modeLabel(face, currentModeOf(face)),
                    button -> {
                        ItemSorterUpdateFacePayload payload =
                                this.handler.buildFaceUpdatePayload(face, 0);
                        if (payload != null) {
                            ClientPlayNetworking.send(payload);
                        }
                        // Optimistic local update — the
                        // server's response will overwrite
                        // this when the chunk update arrives.
                        // The optimistic update is so the
                        // button feels responsive even if the
                        // server is lagging.
                        ItemSorterLogic.FaceMode current = currentModeOf(face);
                        button.setMessage(modeLabel(face, current.next()));
                    })
                    .dimensions(this.x + MODE_BUTTON_X, rowY,
                            FACE_BUTTON_WIDTH, FACE_BUTTON_HEIGHT)
                    .build();
            // Pass-through button: toggles on/off.
            this.ptButtons[i] = ButtonWidget.builder(
                    passThroughLabel(face, isPassThroughOf(face)),
                    button -> {
                        ItemSorterUpdateFacePayload payload =
                                this.handler.buildFaceUpdatePayload(face, 1);
                        if (payload != null) {
                            ClientPlayNetworking.send(payload);
                        }
                        button.setMessage(passThroughLabel(face, !isPassThroughOf(face)));
                    })
                    .dimensions(this.x + PT_BUTTON_X, rowY,
                            FACE_BUTTON_WIDTH, FACE_BUTTON_HEIGHT)
                    .build();
            this.addDrawableChild(this.modeButtons[i]);
            this.addDrawableChild(this.ptButtons[i]);
        }
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        int i = this.x;
        int j = this.y;
        context.drawTexture(RenderLayer::getGuiTextured, TEXTURE,
                i, j, 0f, 0f,
                BACKGROUND_WIDTH, BACKGROUND_HEIGHT,
                BACKGROUND_WIDTH, BACKGROUND_HEIGHT);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Refresh the button labels on every render so the
        // state shown matches the live BlockState.
        Direction[] faces = Direction.values();
        for (int i = 0; i < faces.length; i++) {
            Direction face = faces[i];
            if (this.modeButtons[i] != null) {
                this.modeButtons[i].setMessage(modeLabel(face, currentModeOf(face)));
            }
            if (this.ptButtons[i] != null) {
                this.ptButtons[i].setMessage(passThroughLabel(face, isPassThroughOf(face)));
            }
        }
        super.render(context, mouseX, mouseY, delta);
        this.drawMouseoverTooltip(context, mouseX, mouseY);
    }

    /**
     * Read the live BlockState at the sorter's position. On
     * the client, the BE is null (the client doesn't have
     * direct access to other chunks' BEs in vanilla), so we
     * read the BlockState from the client world directly.
     * The BlockState is synced to all clients via the
     * standard chunk-update packet, so this returns the
     * latest state.
     */
    private BlockState sorterState() {
        // 1.0.32 fix: read from the client world at the
        // sorter's position, not from the BE. The BE is null
        // on the client (we use a SimpleInventory placeholder
        // there).
        if (this.client == null || this.client.world == null) return null;
        net.minecraft.util.math.BlockPos pos =
                this.handler.getSorterPos();
        if (pos == null) return null;
        return this.client.world.getBlockState(pos);
    }

    private ItemSorterLogic.FaceMode currentModeOf(Direction face) {
        BlockState s = sorterState();
        if (s == null) return ItemSorterLogic.FaceMode.DISABLED;
        EnumProperty<ItemSorterLogic.FaceMode> prop = ItemSorterBlock.modePropertyFor(face);
        return s.get(prop);
    }

    private boolean isPassThroughOf(Direction face) {
        BlockState s = sorterState();
        if (s == null) return false;
        BooleanProperty prop = ItemSorterBlock.passThroughPropertyFor(face);
        return s.get(prop);
    }

    /**
     * Build the mode-button label. Format: "DOWN: INPUT"
     * (face name + colon + mode). Mode is colored:
     * DISABLED = gray, INPUT = green, OUTPUT = blue.
     */
    private static Text modeLabel(Direction face, ItemSorterLogic.FaceMode mode) {
        int color = switch (mode) {
            case DISABLED -> 0xFFAA_AA_AA;
            case INPUT -> 0xFF55_FF55;
            case OUTPUT -> 0xFF55_55FF;
        };
        return Text.literal(faceName(face) + ": ")
                .append(Text.literal(mode.name()).withColor(color));
    }

    /**
     * Build the pass-through-button label. Format: "PT: ON"
     * (or "PT: OFF"). ON is green, OFF is gray.
     */
    private static Text passThroughLabel(Direction face, boolean on) {
        return Text.literal("PT: ")
                .append(Text.literal(on ? "ON" : "OFF")
                        .withColor(on ? 0xFF55_FF55 : 0xFFAA_AA_AA));
    }

    /** Short name of a Direction: "DOWN", "UP", "NORTH", etc. */
    private static String faceName(Direction face) {
        return switch (face) {
            case DOWN -> "DOWN";
            case UP -> "UP";
            case NORTH -> "NORTH";
            case SOUTH -> "SOUTH";
            case EAST -> "EAST";
            case WEST -> "WEST";
        };
    }
}
