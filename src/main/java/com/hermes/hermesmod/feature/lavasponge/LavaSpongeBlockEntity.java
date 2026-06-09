package com.hermes.hermesmod.feature.lavasponge;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/**
 * BlockEntity for the Lava Sponge block.
 *
 * <p>Stores the number of lava blocks the sponge has absorbed
 * (up to {@link LavaSpongeLogic#MAX_CAPACITY}). The count is
 * persisted to NBT so it survives chunk reloads.
 */
public class LavaSpongeBlockEntity extends BlockEntity {

    private int storedLava = 0;

    public LavaSpongeBlockEntity(BlockPos pos, BlockState state) {
        super(LavaSpongeBootstrap.BLOCK_ENTITY_TYPE, pos, state);
    }

    public int getStoredLava() {
        return storedLava;
    }

    public void setStoredLava(int n) {
        this.storedLava = LavaSpongeLogic.clampedAdd(0, n, LavaSpongeLogic.MAX_CAPACITY);
        markDirty();
    }

    /** Add to the stored count, capped. Returns the new count. */
    public int addStoredLava(int delta) {
        int newVal = LavaSpongeLogic.clampedAdd(storedLava, delta, LavaSpongeLogic.MAX_CAPACITY);
        if (newVal != storedLava) {
            this.storedLava = newVal;
            markDirty();
        }
        return newVal;
    }

    /** Decrement the count by 1 (releasing one lava block). */
    public int releaseOne() {
        int newVal = LavaSpongeLogic.releaseOne(storedLava);
        if (newVal != storedLava) {
            this.storedLava = newVal;
            markDirty();
        }
        return newVal;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.writeNbt(nbt, registries);
        nbt.putInt("storedLava", storedLava);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
        super.readNbt(nbt, registries);
        this.storedLava = nbt.getInt("storedLava");
        // Sanity: clamp to valid range.
        if (this.storedLava < 0) this.storedLava = 0;
        if (this.storedLava > LavaSpongeLogic.MAX_CAPACITY) {
            this.storedLava = LavaSpongeLogic.MAX_CAPACITY;
        }
    }

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        // Sync the stored count to the client (for the texture overlay).
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
        return createNbt(registries);
    }
}
