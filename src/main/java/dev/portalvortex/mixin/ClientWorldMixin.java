package dev.portalvortex.mixin;

import dev.portalvortex.PortalVortex;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
    @Inject(method = "handleBlockUpdate", at = @At("HEAD"), cancellable = true)
    private void portalvortex$retrasar(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        if (PortalVortex.interceptar((ClientWorld) (Object) this, pos, state)) ci.cancel();
    }
}
