package dev.ascendancy.mixin;

import dev.ascendancy.client.Fluido;
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.render.entity.model.QuadrupedEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animales: cabeceo al andar y galope al correr. */
@Mixin(QuadrupedEntityModel.class)
public class CuadrupedoMixin {
    @Shadow @Final protected ModelPart head;
    @Shadow @Final protected ModelPart rightHindLeg;
    @Shadow @Final protected ModelPart leftHindLeg;
    @Shadow @Final protected ModelPart rightFrontLeg;
    @Shadow @Final protected ModelPart leftFrontLeg;

    @Inject(method = "setAngles(Lnet/minecraft/entity/Entity;FFFFF)V", at = @At("TAIL"))
    private void ascendancy$animar(Entity e, float paso, float vel, float edad, float yaw, float pitch, CallbackInfo info) {
        head.pitch += MathHelper.sin(paso * 1.3324f) * 0.12f * Math.min(1, vel)
                + MathHelper.sin((edad + e.getId()) * 0.05f) * 0.04f;
        float correr = e instanceof LivingEntity vivo ? Fluido.correr(vivo, vel) : 0;
        if (correr > 0.001f) {
            float patas = MathHelper.cos(paso * 0.6662f) * 1.4f * Math.min(1, vel);
            rightFrontLeg.pitch = MathHelper.lerp(correr, rightFrontLeg.pitch, patas);
            leftFrontLeg.pitch = MathHelper.lerp(correr, leftFrontLeg.pitch, patas * 0.8f);
            rightHindLeg.pitch = MathHelper.lerp(correr, rightHindLeg.pitch, -patas);
            leftHindLeg.pitch = MathHelper.lerp(correr, leftHindLeg.pitch, -patas * 0.8f);
        }
    }
}
