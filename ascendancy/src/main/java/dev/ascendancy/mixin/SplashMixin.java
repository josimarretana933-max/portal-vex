package dev.ascendancy.mixin;

import dev.ascendancy.client.Intro;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tapa la pantalla de Mojang Studios con la animación, solo en la carga inicial. */
@Mixin(SplashOverlay.class)
public class SplashMixin {
    @Shadow
    @Final
    private boolean reloading;

    @Shadow
    private float progress;

    @Inject(method = "render", at = @At("TAIL"))
    private void ascendancy$intro(DrawContext d, int x, int y, float delta, CallbackInfo info) {
        if (reloading || Intro.terminada()) {
            return;
        }
        d.draw();
        d.getMatrices().push();
        d.getMatrices().translate(0, 0, 500);
        Intro.dibujar(d);
        int ancho = d.getScaledWindowWidth();
        int alto = d.getScaledWindowHeight();
        d.fill(0, alto - 2, Math.round(ancho * progress), alto, 0xFF17E88F);
        d.draw();
        d.getMatrices().pop();
    }
}
