package dev.ascendancy.mixin;

import dev.ascendancy.client.Estado;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class SkinMixin {
    @Inject(method = "getSkinTextures", at = @At("HEAD"), cancellable = true)
    private void ascendancy$skin(CallbackInfoReturnable<SkinTextures> info) {
        if ((Object) this == MinecraftClient.getInstance().player) {
            info.setReturnValue(Estado.skin());
        }
    }
}
