package dev.ascendancy.mixin;

import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Cambiar de herramienta o arma no reinicia el cooldown de ataque. */
@Mixin(PlayerEntity.class)
public class CambioArmaMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;resetLastAttackedTicks()V"))
    private void ascendancy$sinEspera(PlayerEntity jugador) {
        // Al cambiar de objeto se conserva la carga que ya tenías.
    }
}
