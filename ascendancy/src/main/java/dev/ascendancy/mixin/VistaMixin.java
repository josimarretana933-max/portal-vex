package dev.ascendancy.mixin;

import dev.ascendancy.client.Cordura;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Con poca cordura la vista se abre y se cierra. */
@Mixin(GameRenderer.class)
public class VistaMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void ascendancy$respira(Camera camara, float delta, boolean cambia, CallbackInfoReturnable<Double> info) {
        if (cambia) {
            info.setReturnValue(info.getReturnValue() * Cordura.vista());
        }
    }
}
