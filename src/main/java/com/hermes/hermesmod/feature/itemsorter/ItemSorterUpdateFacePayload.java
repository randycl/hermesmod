package com.hermes.hermesmod.feature.itemsorter;

import net.minecraft.block.BlockState;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.listener.ServerPlayPacketListener;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.Packet;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/**
 * Client-to-server packet: the player clicked a face-mode
 * button in the Item Sorter GUI, requesting a change to that
 * face's mode or pass-through flag.
 *
 * <p><b>Why this exists (the 1.0.32 toggle-persistence fix):</b>
 * Pre-1.0.32, the GUI buttons called
 * {@code sorterBE.setAllowNoFilter(...)} directly. The setter
 * mutated the BlockState via {@code world.setBlockState(...)},
 * but only when {@code !world.isClient()}. The button click
 * fired on the CLIENT (it's a client-side widget click), so
 * {@code world.isClient()} was true, the setter was a no-op,
 * and the BlockState never changed. The local copy in the BE
 * mirror WAS updated, but on GUI close the chunk reload
 * re-read the BlockState and the change was lost.
 *
 * <p>1.0.32 fix: the GUI buttons send this packet to the
 * server, the server mutates the BlockState, and the BlockState
 * syncs back to the client via the standard chunk sync. The
 * state now persists across GUI open/close and chunk reload.
 *
 * <h2>Payload</h2>
 * <ul>
 *   <li>{@code pos} — BlockPos of the sorter
 *   <li>{@code face} — which face (0-5, the Direction id)
 *   <li>{@code modeOrPassThrough} — 0 = cycle face mode,
 *       1 = toggle pass-through
 * </ul>
 */
public record ItemSorterUpdateFacePayload(
        BlockPos pos, int faceId, int action) implements CustomPayload {

    public static final CustomPayload.Id<ItemSorterUpdateFacePayload> ID =
            new CustomPayload.Id<>(Identifier.of(
                    com.hermes.hermesmod.HermesMod.MOD_ID,
                    "item_sorter_update_face"));

    public static final PacketCodec<PacketByteBuf, ItemSorterUpdateFacePayload> CODEC =
            PacketCodec.of(
                    (payload, buf) -> {
                        buf.writeBlockPos(payload.pos);
                        buf.writeByte(payload.faceId);
                        buf.writeByte(payload.action);
                    },
                    buf -> new ItemSorterUpdateFacePayload(
                            buf.readBlockPos(), (int) buf.readByte(),
                            (int) buf.readByte()));

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    // -----------------------------------------------------------------
    // Registration (called from HermesMod.onInitialize)
    // -----------------------------------------------------------------

    /**
     * Register the payload type and the server-side handler.
     * Called once from the common initializer.
     */
    public static void register() {
        PayloadTypeRegistry.playC2S().register(ID, CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ID, ItemSorterUpdateFacePayload::handle);
    }

    /**
     * Server-side handler: mutate the BlockState at the
     * given position. The change syncs back to all clients
     * via the standard chunk sync (BlockState change →
     * chunk update packet).
     */
    private static void handle(ItemSorterUpdateFacePayload payload,
                               ServerPlayNetworking.Context context) {
        ServerPlayerEntity player = context.player();
        // Only mutate blocks within reach — defensive against
        // packet-spoofing clients.
        if (player.squaredDistanceTo(
                payload.pos.getX() + 0.5,
                payload.pos.getY() + 0.5,
                payload.pos.getZ() + 0.5) >= 64) {
            return;
        }
        if (!(player.getWorld().getBlockEntity(payload.pos)
                instanceof ItemSorterBlockEntity sorter)) {
            return;
        }
        BlockState state = player.getWorld().getBlockState(payload.pos);
        Direction[] faces = Direction.values();
        if (payload.faceId < 0 || payload.faceId >= faces.length) return;
        Direction face = faces[payload.faceId];
        if (payload.action == 0) {
            // Cycle the face mode.
            EnumProperty<ItemSorterLogic.FaceMode> prop =
                    ItemSorterBlock.modePropertyFor(face);
            ItemSorterLogic.FaceMode current = state.get(prop);
            ItemSorterLogic.FaceMode next = current.next();
            player.getWorld().setBlockState(payload.pos, state.with(prop, next));
            com.hermes.hermesmod.HermesMod.LOGGER.info(
                    "[ItemSorter] face {} mode {} -> {} at {}",
                    face, current, next, payload.pos.toShortString());
        } else if (payload.action == 1) {
            // Toggle pass-through.
            BooleanProperty prop = ItemSorterBlock.passThroughPropertyFor(face);
            boolean current = state.get(prop);
            player.getWorld().setBlockState(payload.pos, state.with(prop, !current));
            com.hermes.hermesmod.HermesMod.LOGGER.info(
                    "[ItemSorter] face {} pass-through {} -> {} at {}",
                    face, current, !current, payload.pos.toShortString());
        }
    }
}
