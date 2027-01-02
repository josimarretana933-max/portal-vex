package dev.ascendancy.mixin;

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
        float respiro = MathHelper.sin((edad + e.getId() * 7) * 0.09f) * 0.012f * (1 - vel);
        m.translate(0, Math.abs(MathHelper.sin(paso * 0.6662f)) * 0.07f * vel, 0);
        float correr = MathHelper.clamp((vel - 0.55f) * 2.2f, 0, 1);
        m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-9 * correr));
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(paso * 0.6662f) * 2.5f * vel));
        float golpe = MathHelper.sin(e.getHandSwingProgress(delta) * MathHelper.PI);
        if (golpe > 0) {
            m.translate(0, 0, -0.18f * golpe);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8 * golpe));
        }
        if (e.isTouchingWater() && !e.isOnGround()) {
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(MathHelper.sin(edad * 0.25f) * 7));
            m.translate(0, MathHelper.sin(edad * 0.18f) * 0.05f, 0);
        }
        m.scale(1 - respiro * 0.5f, 1 + respiro, 1 - respiro * 0.5f);
    }
}
