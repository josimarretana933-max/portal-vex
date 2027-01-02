package dev.ascendancy.mixin;

import dev.ascendancy.client.Voxel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Oculta el muñeco original del protagonista y dibuja su brazo voxel en primera persona. */
@Mixin(PlayerEntityRenderer.class)
public class CuerpoMixin {
    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void ascendancy$ocultar(AbstractClientPlayerEntity jugador, CallbackInfo info) {
        if (jugador == MinecraftClient.getInstance().player) {
            ((PlayerEntityRenderer) (Object) this).getModel().setVisible(false);
        }
    }

    @Inject(method = "renderArm", at = @At("HEAD"), cancellable = true)
    private void ascendancy$brazo(MatrixStack m, VertexConsumerProvider buffers, int luz, AbstractClientPlayerEntity jugador,
                                  ModelPart brazo, ModelPart manga, CallbackInfo info) {
        if (jugador == MinecraftClient.getInstance().player) {
            var modelo = ((PlayerEntityRenderer) (Object) this).getModel();
            modelo.handSwingProgress = 0;
            modelo.sneaking = false;
            modelo.leaningPitch = 0;
            modelo.setAngles(jugador, 0, 0, 0, 0, 0);
            brazo.pitch = 0;
            Voxel.brazo(m, buffers, luz, brazo, brazo == modelo.rightArm);
            info.cancel();
        }
    }
}
