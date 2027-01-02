package dev.ascendancy.mixin;

import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** El brazo tarda un poco más en cada golpe, para que se vea el movimiento. */
@Mixin(LivingEntity.class)
public class GolpeLentoMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void ascendancy$pausado(CallbackInfoReturnable<Integer> info) {
        info.setReturnValue(Math.round(info.getReturnValue() * 1.5f));
    }
}
