package dev.ascendancy.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.function.ApplyBonusLootFunction;
import net.minecraft.registry.tag.BlockTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fortuna solo sirve en diamante, esmeralda, lapislázuli y redstone. */
@Mixin(ApplyBonusLootFunction.class)
public class ApplyBonusMixin {
    @Inject(method = "process", at = @At("HEAD"), cancellable = true)
    private void ascendancy$sinFortuna(ItemStack stack, LootContext context, CallbackInfoReturnable<ItemStack> info) {
        BlockState s = context.get(LootContextParameters.BLOCK_STATE);
        if (s == null) {
            return;
        }
        if (s.isIn(BlockTags.COAL_ORES) || s.isIn(BlockTags.IRON_ORES) || s.isIn(BlockTags.COPPER_ORES)
                || s.isIn(BlockTags.GOLD_ORES) || s.isOf(Blocks.NETHER_QUARTZ_ORE)) {
            info.setReturnValue(stack);
        }
    }
}
