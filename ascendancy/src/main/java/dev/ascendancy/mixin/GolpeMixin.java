package dev.ascendancy.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ShovelItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.TridentItem;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Una animación de golpe distinta por tipo de arma (primera persona). */
@Mixin(HeldItemRenderer.class)
public class GolpeMixin {
    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
    private void ascendancy$golpe(AbstractClientPlayerEntity jugador, float delta, float pitch, Hand mano, float golpe,
                                  ItemStack arma, float equipar, MatrixStack m, VertexConsumerProvider buffers, int luz,
                                  CallbackInfo info) {
        if (golpe <= 0 || mano != Hand.MAIN_HAND) {
            return;
        }
        float s = MathHelper.sin(golpe * MathHelper.PI);
        if (arma.getItem() instanceof SwordItem) {
            // Tajo en diagonal.
            m.translate(-0.35f * s, -0.1f * s, -0.1f * s);
            m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(60 * s));
        } else if (arma.getItem() instanceof AxeItem) {
            // Hachazo desde arriba.
            m.translate(0, 0.35f * MathHelper.sin(golpe * MathHelper.TAU), -0.15f * s);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-55 * s));
        } else if (arma.getItem() instanceof PickaxeItem) {
            m.translate(0, 0.15f * s, -0.3f * s);
            m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-30 * s));
        } else if (arma.getItem() instanceof ShovelItem) {
            m.translate(0, -0.2f * s, -0.4f * s);
        } else if (arma.getItem() instanceof HoeItem) {
            m.translate(0.2f * s, 0, 0.25f * s);
            m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(35 * s));
        } else if (arma.getItem() instanceof TridentItem) {
            // Estocada.
            m.translate(-0.15f * s, 0.05f * s, -0.7f * s);
        }
    }
}
