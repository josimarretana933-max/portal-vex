package dev.ascendancy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.world.World;

/** Cara, ojos o figura de una alucinación. Solo la crea el cliente: el servidor no sabe que existe. */
public class VisionEntity extends Entity {
    public String textura = "cara0";
    public float ancho = 1;
    public float alto = 1;
    public int vida = 0;
    public int dura = 60;

    public VisionEntity(EntityType<? extends VisionEntity> tipo, World mundo) {
        super(tipo, mundo);
        noClip = true;
        ignoreCameraFrustum = true;
    }

    @Override
    public void tick() {
        baseTick();
        if (++vida >= dura) {
            discard();
        }
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
    }
}
