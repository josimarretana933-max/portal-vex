package dev.sensorblock;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/** Recuerda con que bloque esta camuflado el sensor. */
public class SensorBlockEntity extends BlockEntity {
    private BlockState camuflaje;

    public SensorBlockEntity(BlockPos pos, BlockState estado) {
        super(SensorMod.ENTIDAD, pos, estado);
    }

    public BlockState camuflaje() {
        return camuflaje;
    }

    public void camuflar(BlockState nuevo) {
        camuflaje = nuevo;
        markDirty();
        if (world != null) world.updateListeners(pos, getCachedState(), getCachedState(), 3);
    }

    @Override
    public Object getRenderData() {
        return camuflaje;
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        super.writeNbt(nbt, registros);
        nbt.putBoolean("v", true);
        if (camuflaje != null) nbt.put("camuflaje", NbtHelper.fromBlockState(camuflaje));
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        super.readNbt(nbt, registros);
        camuflaje = nbt.contains("camuflaje")
                ? NbtHelper.toBlockState(registros.getWrapperOrThrow(RegistryKeys.BLOCK), nbt.getCompound("camuflaje"))
                : null;
        if (world != null && world.isClient) world.updateListeners(pos, getCachedState(), getCachedState(), 3);
    }

    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registros) {
        return createNbt(registros);
    }
}
