package dev.ascendancy.mixin;

import net.minecraft.entity.mob.AbstractSkeletonEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Los esqueletos casi no fallan. */
@Mixin(AbstractSkeletonEntity.class)
public class PunteriaMixin {
    @ModifyArg(method = "shootAt", index = 4, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/projectile/PersistentProjectileEntity;setVelocity(DDDFF)V"))
    private float ascendancy$punteria(float desvio) {
        return 1.0f;
    }
}
