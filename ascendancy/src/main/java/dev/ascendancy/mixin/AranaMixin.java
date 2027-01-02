package dev.ascendancy.mixin;

import dev.ascendancy.client.Preso;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.SpiderEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La araña levanta la parte trasera antes de lanzar la bola. */
@Mixin(SpiderEntityModel.class)
public class AranaMixin {
    @Shadow @Final private ModelPart root;

    @Inject(method = "setAngles", at = @At("TAIL"))
    private void ascendancy$levantar(Entity e, float paso, float vel, float edad, float yaw, float pitch, CallbackInfo info) {
        float k = Preso.levantada(e, edad - MathHelper.floor(edad));
        ModelPart trasera = root.getChild("body1");
        trasera.pitch = k * 1.1f + MathHelper.sin((edad + e.getId()) * 0.12f) * 0.04f;
        trasera.pivotY = 15 - 5 * k;
    }
}
