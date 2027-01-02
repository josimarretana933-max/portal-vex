package dev.ascendancy.mixin;

import dev.ascendancy.client.Fluido;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vida para todos los mobs: respirar, rebotar al andar, inclinarse al correr, embestir y nadar. */
@Mixin(LivingEntityRenderer.class)
public class AnimaMixin {
    @Inject(method = "setupTransforms", at = @At("TAIL"))
    private void ascendancy$vida(LivingEntity e, MatrixStack m, float edad, float cuerpo, float delta, float escala, CallbackInfo info) {
        if (e instanceof ArmorStandEntity || e.isDead() || e.isSleeping() || e.isInSwimmingPose() || e.isFallFlying()) {
            return;
        }
        float vel = e.hasVehicle() ? 0 : Math.min(1, e.limbAnimator.getSpeed(delta));
        float paso = e.limbAnimator.getPos(delta);
        float respiro = MathHelper.sin((edad + e.getId() * 7) * 0.08f) * 0.009f * (1 - vel);
        // Coseno en vez de valor absoluto: rebote sin picos.
        m.translate(0, (1 - MathHelper.cos(paso * 1.3324f)) * 0.022f * vel, 0);
        float correr = Fluido.correr(e, vel);
        float nadar = Fluido.agua(e, vel);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-6 * correr));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(paso * 0.6662f) * 1.4f * vel
                + MathHelper.sin(edad * 0.16f) * 4 * nadar));
        float golpe = MathHelper.sin(e.getHandSwingProgress(delta) * MathHelper.PI);
        golpe *= golpe;
        m.translate(0, MathHelper.sin(edad * 0.12f) * 0.035f * nadar, -0.12f * golpe);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-5 * golpe));
        m.scale(1 - respiro * 0.5f, 1 + respiro, 1 - respiro * 0.5f);
    }
}
