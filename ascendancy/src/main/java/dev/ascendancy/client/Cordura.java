package dev.ascendancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Efectos de no dormir: solo se ven y se oyen, no hacen daño. */
public class Cordura {
    // Sonidos propios del mod, del más leve al más fuerte.
    private static final SoundEvent PASOS = sonido("footsteps");
    private static final SoundEvent RESPIRO = sonido("breathing");
    private static final SoundEvent SUSURROS = sonido("whispers");
    private static final SoundEvent ZUMBIDO = sonido("drone");
    private static final SoundEvent LATIDO = sonido("heartbeat");
    private static int espera = 60;

    private static SoundEvent sonido(String nombre) {
        return SoundEvent.of(Identifier.of("ascendancy", "sanity." + nombre));
    }

    static void tick(MinecraftClient mc) {
        int c = Estado.cordura;
        if (!mc.isPaused() && Estado.desmayo <= 0) {
            Alucinacion.actualizar(mc);
            caras(mc);
        } else if (Estado.desmayo > 0) {
            Alucinacion.quitar();
        }
        if (c >= 90 || mc.isPaused() || Estado.desmayo > 0) {
            return;
        }
        if (--espera > 0) {
            return;
        }
        Random azar = mc.player.getRandom();
        // Cuanta menos cordura, más seguidos.
        espera = 110 + c * 3 + azar.nextInt(100);
        SoundEvent[] posibles = c < 40 ? new SoundEvent[]{PASOS, RESPIRO, SUSURROS, ZUMBIDO, LATIDO}
                : c < 65 ? new SoundEvent[]{PASOS, RESPIRO, SUSURROS, ZUMBIDO}
                : new SoundEvent[]{PASOS, RESPIRO};
        SoundEvent elegido = posibles[azar.nextInt(posibles.length)];
        float tono = 0.92f + azar.nextFloat() * 0.16f;
        if (elegido == ZUMBIDO || elegido == LATIDO) {
            mc.getSoundManager().play(PositionedSoundInstance.master(elegido, tono, 1f));
        } else {
            // Suenan a la espalda, un poco hacia un lado.
            Vec3d mira = mc.player.getRotationVec(1f);
            double lado = azar.nextBoolean() ? 2 : -2;
            mc.getSoundManager().play(new PositionedSoundInstance(elegido, SoundCategory.AMBIENT, 1f, tono, Random.create(),
                    mc.player.getX() - mira.x * 3 - mira.z * lado, mc.player.getEyeY(),
                    mc.player.getZ() - mira.z * 3 + mira.x * lado));
        }
    }

    private static int esperaCara = 100;
    private static long caraDesde = 0;
    private static int cara = 0;
    private static float caraX;
    private static float caraY;

    private static void caras(MinecraftClient mc) {
        if (Estado.cordura >= 65 || --esperaCara > 0) {
            return;
        }
        Random azar = mc.player.getRandom();
        esperaCara = 80 + Estado.cordura * 4 + azar.nextInt(160);
        cara = azar.nextInt(3);
        // Hacia los lados, para no tapar del todo el centro.
        caraX = azar.nextBoolean() ? 0.08f + azar.nextFloat() * 0.25f : 0.67f + azar.nextFloat() * 0.25f;
        caraY = 0.2f + azar.nextFloat() * 0.5f;
        caraDesde = System.currentTimeMillis();
    }

    private static void dibujarCara(DrawContext d, int ancho, int alto) {
        float t = (System.currentTimeMillis() - caraDesde) / 1600f;
        if (t >= 1 || Estado.cordura >= 65) {
            return;
        }
        float alfa = (float) Math.sin(Math.PI * t) * 0.8f;
        int h = (int) (alto * (0.38f + 0.12f * t));
        int w = h * 4 / 5;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        d.setShaderColor(1, 1, 1, alfa);
        d.drawTexture(Identifier.of("ascendancy", "textures/gui/cara" + cara + ".png"),
                (int) (ancho * caraX) - w / 2, (int) (alto * caraY) - h / 2, w, h, 0f, 0f, 128, 160, 128, 160);
        d.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    /** Grados que se desvía la vista: {horizontal, vertical}. Solo visual, no cambia a dónde apuntas. */
    public static float[] mareo() {
        if (Estado.cordura >= 75 || Estado.desmayo > 0) {
            return null;
        }
        float fuerza = 2 + 8 * (75 - Estado.cordura) / 75f;
        double s = System.currentTimeMillis() % 1_000_000L / 1000.0;
        return new float[]{(float) (Math.sin(s * 0.7) + 0.4 * Math.sin(s * 0.23)) * fuerza,
                (float) Math.sin(s * 0.47 + 1) * fuerza * 0.55f};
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
        dibujarCara(d, ancho, alto);
    }
}
