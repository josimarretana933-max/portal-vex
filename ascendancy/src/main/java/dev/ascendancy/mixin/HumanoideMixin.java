package dev.ascendancy.mixin;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Jugadores y humanoides: golpe y picada con impulso, carrera y brazadas. */
@Mixin(BipedEntityModel.class)
public class HumanoideMixin {
    @Shadow public ModelPart head;
    @Shadow public ModelPart body;
    @Shadow public ModelPart rightArm;
    @Shadow public ModelPart leftArm;
    @Shadow public ModelPart rightLeg;
    @Shadow public ModelPart leftLeg;

    @Inject(method = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ascendancy$animar(LivingEntity e, float paso, float vel, float edad, float yaw, float pitch, CallbackInfo info) {
        if (e.isInSwimmingPose() || e.isFallFlying()) {
            return;
        }
        if (e.isTouchingWater() && !e.isOnGround()) {
            float a = edad * 0.35f;
            rightArm.pitch = -1.4f + MathHelper.sin(a) * 1.0f;
            leftArm.pitch = -1.4f + MathHelper.sin(a) * 1.0f;
            rightArm.roll = 0.5f + MathHelper.cos(a) * 0.6f;
            leftArm.roll = -rightArm.roll;
            rightLeg.pitch = MathHelper.sin(a * 1.6f) * 0.5f;
            leftLeg.pitch = -rightLeg.pitch;
        } else if (vel > 0.6f && !e.hasVehicle()) {
            float correr = MathHelper.clamp((vel - 0.6f) * 2.5f, 0, 1);
            rightArm.pitch *= 1 + 0.6f * correr;
            leftArm.pitch *= 1 + 0.6f * correr;
            rightLeg.pitch *= 1 + 0.2f * correr;
            leftLeg.pitch *= 1 + 0.2f * correr;
            rightArm.roll += 0.12f * correr;
            leftArm.roll -= 0.12f * correr;
        }
        float t = e.getHandSwingProgress(edad - MathHelper.floor(edad));
        if (t > 0) {
            boolean derecha = (e.getMainArm() == Arm.RIGHT) == (e.preferredHand != Hand.OFF_HAND);
            ModelPart brazo = derecha ? rightArm : leftArm;
            ModelPart otro = derecha ? leftArm : rightArm;
            int lado = derecha ? 1 : -1;
            // Primero levanta, luego descarga.
            brazo.pitch = t < 0.35f ? MathHelper.lerp(t / 0.35f, -0.4f, -2.7f)
                    : MathHelper.lerp(Math.min(1, (t - 0.35f) / 0.35f), -2.7f, -0.2f);
            brazo.roll = 0.2f * lado * MathHelper.sin(t * MathHelper.PI);
            otro.pitch += 0.6f * MathHelper.sin(t * MathHelper.PI);
            body.yaw = lado * (t < 0.35f ? 0.35f * (t / 0.35f) : 0.35f - 0.75f * MathHelper.sin((t - 0.35f) / 0.65f * MathHelper.PI));
            head.pitch += 0.15f * MathHelper.sin(t * MathHelper.PI);
        }
    }
}
