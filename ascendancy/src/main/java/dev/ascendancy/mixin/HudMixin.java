package dev.ascendancy.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Oculta la barra, los corazones, la comida y la experiencia originales. */
@Mixin(InGameHud.class)
public class HudMixin {
    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void ascendancy$hotbar(DrawContext d, RenderTickCounter t, CallbackInfo info) {
        info.cancel();
    }

    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void ascendancy$barras(DrawContext d, CallbackInfo info) {
        info.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void ascendancy$experiencia(DrawContext d, int x, CallbackInfo info) {
        info.cancel();
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void ascendancy$nivel(DrawContext d, RenderTickCounter t, CallbackInfo info) {
        info.cancel();
    }
}
