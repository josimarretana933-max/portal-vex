package dev.ascendancy.mixin;

import dev.ascendancy.Colocados;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public class ColocarMixin {
    @Inject(method = "place(Lnet/minecraft/item/ItemPlacementContext;)Lnet/minecraft/util/ActionResult;", at = @At("RETURN"))
    private void ascendancy$anotar(ItemPlacementContext contexto, CallbackInfoReturnable<ActionResult> info) {
        if (info.getReturnValue().isAccepted() && contexto.getPlayer() != null && contexto.getWorld() instanceof ServerWorld mundo) {
            Colocados.anotar(mundo, contexto.getBlockPos());
        }
    }
}
