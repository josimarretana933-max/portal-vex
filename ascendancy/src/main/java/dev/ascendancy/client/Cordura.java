package dev.ascendancy.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/** Efectos de no dormir: solo se ven y se oyen, no hacen daño. */
public class Cordura {
    private static final SoundEvent[] RUIDOS = {
            SoundEvents.BLOCK_STONE_STEP, SoundEvents.ENTITY_ENDERMAN_STARE, SoundEvents.ENTITY_WARDEN_HEARTBEAT};

    static void tick(MinecraftClient mc) {
        int c = Estado.cordura;
        if (c >= 90 || mc.isPaused() || Estado.desmayo > 0) {
            return;
        }
        if (mc.player.getRandom().nextInt(50 + c * 3) == 0) {
            SoundEvent ruido = RUIDOS[mc.player.getRandom().nextInt(c < 60 ? RUIDOS.length : 2)];
            mc.getSoundManager().play(PositionedSoundInstance.master(ruido, 0.6f + mc.player.getRandom().nextFloat() * 0.4f, 1f));
        }
    }

    /** Sombra morada que late en los bordes. */
    static void dibujar(DrawContext d, int ancho, int alto) {
        if (Estado.cordura >= 90) {
            return;
        }
        float fuerza = 0.35f + 0.65f * (90 - Estado.cordura) / 90f;
        float latido = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / 350.0);
        int pasos = 12;
        for (int i = 0; i < pasos; i++) {
            int alfa = (int) (220 * fuerza * latido * (pasos - i) / pasos);
            int color = alfa << 24 | 0x1A0028;
            int g = Math.max(4, alto / 48);
            int a = i * g;
            d.fill(a, a, ancho - a, a + g, color);
            d.fill(a, alto - a - g, ancho - a, alto - a, color);
            d.fill(a, a + g, a + g, alto - a - g, color);
            d.fill(ancho - a - g, a + g, ancho - a, alto - a - g, color);
        }
    }
}
