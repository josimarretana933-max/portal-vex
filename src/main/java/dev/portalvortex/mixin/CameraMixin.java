package dev.portalvortex.mixin;

import dev.portalvortex.Cinematica;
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

    @Inject(method = "update", at = @At("TAIL"))
    private void portalvortex$cinematica(BlockView area, Entity entity, boolean thirdPerson,
                                         boolean inverseView, float delta, CallbackInfo ci) {
        if (!Cinematica.activa()) return;
        Vec3d[] c = Cinematica.camara(delta);
        Vec3d d = c[1].subtract(c[0]);
        float yaw = (float) (MathHelper.atan2(-d.x, d.z) * 180.0 / Math.PI);
        float pitch = (float) (-MathHelper.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * 180.0 / Math.PI);
        setRotation(yaw, pitch);
        setPos(c[0].x, c[0].y, c[0].z);
    }
}
