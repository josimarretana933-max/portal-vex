package dev.ascendancy.mixin;

import dev.ascendancy.Personajes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PlayerEntity.class)
public class PlayerDamageMixin {
    @ModifyVariable(method = "applyDamage", at = @At("HEAD"), argsOnly = true)
    private float ascendancy$resistencia(float cantidad, DamageSource fuente) {
        if ((Object) this instanceof ServerPlayerEntity j) {
            return Personajes.golpe(j, cantidad, fuente.getAttacker() instanceof LivingEntity,
                    fuente.isIn(DamageTypeTags.IS_FALL));
        }
        return cantidad;
    }
}
