package dev.ascendancy;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.BlockPos;

/** Recuerda qué escudo está clavado, con su desgaste y dibujo. */
public class EscudoEntity extends BlockEntity {
    public ItemStack escudo = ItemStack.EMPTY;

    public EscudoEntity(BlockPos pos, BlockState estado) {
        super(Combate.ESCUDO_ENTIDAD, pos, estado);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        super.writeNbt(nbt, registros);
        if (!escudo.isEmpty()) {
            nbt.put("escudo", escudo.encode(registros));
        }
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registros) {
        super.readNbt(nbt, registros);
        escudo = ItemStack.fromNbt(registros, nbt.getCompound("escudo")).orElse(ItemStack.EMPTY);
    }
}
