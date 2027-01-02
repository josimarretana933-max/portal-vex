package dev.ascendancy.mixin;

import dev.ascendancy.client.Fluido;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.EntityModel;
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
        float nadar = Fluido.agua(e, vel);
        float correr = e.hasVehicle() ? 0 : Fluido.correr(e, vel) * (1 - nadar);
        if (nadar > 0.001f) {
            float a = edad * 0.22f;
            rightArm.pitch = MathHelper.lerp(nadar, rightArm.pitch, -1.3f + MathHelper.sin(a) * 0.9f);
            leftArm.pitch = MathHelper.lerp(nadar, leftArm.pitch, -1.3f + MathHelper.sin(a) * 0.9f);
            rightArm.roll = MathHelper.lerp(nadar, rightArm.roll, 0.4f + MathHelper.cos(a) * 0.5f);
            leftArm.roll = MathHelper.lerp(nadar, leftArm.roll, -0.4f - MathHelper.cos(a) * 0.5f);
            rightLeg.pitch = MathHelper.lerp(nadar, rightLeg.pitch, MathHelper.sin(a * 1.5f) * 0.4f);
            leftLeg.pitch = MathHelper.lerp(nadar, leftLeg.pitch, -MathHelper.sin(a * 1.5f) * 0.4f);
        }
        rightArm.pitch *= 1 + 0.35f * correr;
        leftArm.pitch *= 1 + 0.35f * correr;
        rightArm.roll += 0.08f * correr;
        leftArm.roll -= 0.08f * correr;
        float t = ((EntityModel<?>) (Object) this).handSwingProgress;
        if (t > 0) {
            boolean derecha = (e.getMainArm() == Arm.RIGHT) == (e.preferredHand != Hand.OFF_HAND);
            ModelPart brazo = derecha ? rightArm : leftArm;
            // Entra y sale fundiéndose con la pose que ya tenía.
            float peso = Fluido.suave(t / 0.25f) * Fluido.suave((1 - t) / 0.35f);
            float clave = t < 0.4f ? MathHelper.lerp(Fluido.suave(t / 0.4f), -0.6f, -2.2f)
                    : MathHelper.lerp(Fluido.suave((t - 0.4f) / 0.6f), -2.2f, -0.3f);
            brazo.pitch = MathHelper.lerp(peso, brazo.pitch, clave);
            head.pitch += 0.08f * peso;
        }
    }
}
