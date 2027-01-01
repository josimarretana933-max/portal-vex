package dev.ascendancy.mixin;

import dev.ascendancy.client.Estado;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public class SprintMixin {
    @Inject(method = "canSprint", at = @At("HEAD"), cancellable = true)
    private void ascendancy$agotado(CallbackInfoReturnable<Boolean> info) {
        if ((Estado.agotado || Estado.pierna > 0)) {
            info.setReturnValue(false);
        }
    }
}
