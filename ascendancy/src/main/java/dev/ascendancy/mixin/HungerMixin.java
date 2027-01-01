package dev.ascendancy.mixin;

import net.minecraft.entity.player.HungerManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * El hambre baja como siempre, pero no hace daño ni decide la curación.
 * Lo único que provoca es no poder correr (con 6 puntos o menos, regla original).
 */
@Mixin(HungerManager.class)
public class HungerMixin {
    @Shadow
    private int foodLevel;
    @Shadow
    private float saturationLevel;
    @Shadow
    private float exhaustion;
    @Shadow
    private int foodTickTimer;
    @Shadow
    private int prevFoodLevel;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void ascendancy$hambre(PlayerEntity jugador, CallbackInfo info) {
        info.cancel();
        prevFoodLevel = foodLevel;
        if (exhaustion > 4) {
            exhaustion -= 4;
            if (saturationLevel > 0) {
                saturationLevel = Math.max(saturationLevel - 1, 0);
            } else if (jugador.getWorld().getDifficulty() != Difficulty.PEACEFUL) {
                foodLevel = Math.max(foodLevel - 1, 0);
            }
        }
        // Curación lenta y constante, con o sin hambre.
        if (jugador.getWorld().getGameRules().getBoolean(GameRules.NATURAL_REGENERATION) && jugador.canFoodHeal()) {
            if (++foodTickTimer >= 80) {
                jugador.heal(1);
                foodTickTimer = 0;
            }
        } else {
            foodTickTimer = 0;
        }
    }
}
