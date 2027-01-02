package dev.ascendancy.mixin;

import dev.ascendancy.client.Estado;
import dev.ascendancy.client.Transicion;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sin moverse mientras dura el cambio de protagonista. */
@Mixin(KeyboardInput.class)
public class InputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void ascendancy$quieto(boolean lento, float factor, CallbackInfo info) {
        if (Transicion.activa() || Estado.desmayo > 0 || dev.ascendancy.client.Preso.activo) {
            movementForward = 0;
            movementSideways = 0;
            jumping = false;
            sneaking = false;
        }
    }
}
