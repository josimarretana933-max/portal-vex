package dev.ascendancy.mixin;

import dev.ascendancy.client.Cordura;
import dev.ascendancy.client.Transicion;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract Vec3d getPos();

    @Inject(method = "update", at = @At("TAIL"))
    private void ascendancy$transicion(BlockView mundo, Entity jugador, boolean tercera, boolean inversa, float delta,
                                       CallbackInfo info) {
        if (!Transicion.activa()) {
            float[] mareo = Cordura.mareo();
            if (mareo != null && jugador instanceof PlayerEntity) {
                Camera camara = (Camera) (Object) this;
                setRotation(camara.getYaw() + mareo[0], MathHelper.clamp(camara.getPitch() + mareo[1], -90f, 90f));
            }
            return;
        }
        float k = Transicion.mezcla(delta);
        Vec3d normal = getPos();
        Vec3d arriba = jugador.getLerpedPos(delta).add(0, 2 + Transicion.metros(delta), 0);
        setPos(MathHelper.lerp(k, normal.x, arriba.x), MathHelper.lerp(k, normal.y, arriba.y),
                MathHelper.lerp(k, normal.z, arriba.z));
        setRotation(jugador.getYaw(delta), MathHelper.lerp(k, jugador.getPitch(delta), 90f));
    }
}
