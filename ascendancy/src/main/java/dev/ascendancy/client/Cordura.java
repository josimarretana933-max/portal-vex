package dev.ascendancy.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/**
 * Director de las alucinaciones. Por niveles de cordura; cuanto más baja, más fuertes y seguidas.
 * Nada de esto hace daño ni existe en el servidor.
 * 90: sombra en los bordes, pasos, respiración.
 * 75: cámara que se mece, golpes en madera, figura negra.
 * 60: caras, ojos rojos, mensajes falsos, susurros, zumbido.
 * 45: enderman, la barra miente, la vista respira.
 * 30: golpes que no existen, apagones, latidos.
 * 15: criaturas que atacan.
 */
public class Cordura {
    private static final SoundEvent PASOS = sonido("footsteps");
    private static final SoundEvent RESPIRO = sonido("breathing");
    private static final SoundEvent SUSURROS = sonido("whispers");
    private static final SoundEvent ZUMBIDO = sonido("drone");
    private static final SoundEvent LATIDO = sonido("heartbeat");
    private static final SoundEvent TOQUES = sonido("knock");
    static final SoundEvent GRUNIDO = sonido("growl");

    private static final String[] MENSAJES = {"<???> behind you", "<???> wake up", "??? joined the game",
            "<???> don't turn around", "<???> I can see you", "<???> why won't you sleep?"};
    private static final ItemStack[] MENTIRAS = {new ItemStack(Items.ROTTEN_FLESH), new ItemStack(Items.BONE),
            new ItemStack(Items.ENDER_EYE), new ItemStack(Items.SPIDER_EYE), new ItemStack(Items.SKELETON_SKULL)};

    private static int esperaSonido = 60;
    private static int esperaMensaje = 300;
    private static int esperaMentira = 200;
    private static int esperaGolpe = 200;
    private static int esperaApagon = 300;
    private static long mentiraHasta = 0;
    private static long apagonHasta = 0;
    private static int semilla = 0;

    private static SoundEvent sonido(String nombre) {
        return SoundEvent.of(Identifier.of("ascendancy", "sanity." + nombre));
    }

    /** De 0 (cuerdo) a 1 (sin cordura). */
    static float fuerza() {
        return MathHelper.clamp((90 - Estado.cordura) / 90f, 0, 1);
    }

    /** Siguiente espera en ticks: se acorta al bajar la cordura. */
    static int pausa(Random azar, int base) {
        return (int) (base * (1.4f - fuerza())) + azar.nextInt(base / 2);
    }

    static void tick(MinecraftClient mc) {
        if (mc.isPaused()) {
            return;
        }
        if (Estado.desmayo > 0 || Estado.cordura >= 90) {
            Visiones.limpiar();
            Alucinacion.quitar();
            Falso.quitar();
            return;
        }
        int c = Estado.cordura;
        Random azar = mc.player.getRandom();
        Alucinacion.actualizar(mc);
        Visiones.tick(mc);
        Falso.tick(mc);

        if (--esperaSonido <= 0) {
            esperaSonido = pausa(azar, 140);
            SoundEvent[] posibles = c < 30 ? new SoundEvent[]{PASOS, RESPIRO, TOQUES, SUSURROS, ZUMBIDO, LATIDO}
                    : c < 60 ? new SoundEvent[]{PASOS, RESPIRO, TOQUES, SUSURROS, ZUMBIDO}
                    : c < 75 ? new SoundEvent[]{PASOS, RESPIRO, TOQUES}
                    : new SoundEvent[]{PASOS, RESPIRO};
            sonar(mc, posibles[azar.nextInt(posibles.length)]);
        }
        if (c < 60 && --esperaMensaje <= 0) {
            esperaMensaje = pausa(azar, 600);
            mc.inGameHud.getChatHud().addMessage(
                    Text.literal(MENSAJES[azar.nextInt(MENSAJES.length)]).formatted(Formatting.GRAY, Formatting.ITALIC));
        }
        if (c < 45 && --esperaMentira <= 0) {
            esperaMentira = pausa(azar, 400);
            mentiraHasta = System.currentTimeMillis() + 900 + (long) (fuerza() * 1800);
            semilla = azar.nextInt(1000);
        }
        if (c < 30 && --esperaGolpe <= 0) {
            esperaGolpe = pausa(azar, 360);
            mc.player.animateDamage(azar.nextFloat() * 360);
            sonar(mc, TOQUES);
        }
        if (c < 30 && --esperaApagon <= 0) {
            esperaApagon = pausa(azar, 600);
            apagonHasta = System.currentTimeMillis() + 300 + (long) (fuerza() * 900);
        }
    }

    static void sonar(MinecraftClient mc, SoundEvent s) {
        Random azar = mc.player.getRandom();
        float tono = 0.9f + azar.nextFloat() * 0.18f;
        float volumen = 0.45f + 0.55f * fuerza();
        if (s == ZUMBIDO || s == LATIDO) {
            mc.getSoundManager().play(PositionedSoundInstance.master(s, tono, volumen));
        } else {
            // Suena a la espalda, un poco hacia un lado.
            Vec3d mira = mc.player.getRotationVec(1f);
            double lado = azar.nextBoolean() ? 2 : -2;
            mc.getSoundManager().play(new PositionedSoundInstance(s, SoundCategory.AMBIENT, volumen, tono, Random.create(),
                    mc.player.getX() - mira.x * 3 - mira.z * lado, mc.player.getEyeY(),
                    mc.player.getZ() - mira.z * 3 + mira.x * lado));
        }
    }

    /** La barra de objetos enseña cosas que no tienes. */
    static ItemStack mentira(int casilla, ItemStack real) {
        if (System.currentTimeMillis() >= mentiraHasta || (casilla + semilla) % 2 == 0) {
            return real;
        }
        return MENTIRAS[(casilla + semilla) % MENTIRAS.length];
    }

    /** Grados que se desvía la vista: {horizontal, vertical}. Solo visual. */
    public static float[] mareo() {
        if (Estado.cordura >= 75 || Estado.desmayo > 0) {
            return null;
        }
        float grados = 1.5f + 10 * (75 - Estado.cordura) / 75f;
        double s = System.currentTimeMillis() % 1_000_000L / 1000.0;
        return new float[]{(float) (Math.sin(s * 0.7) + 0.4 * Math.sin(s * 0.23)) * grados,
                (float) Math.sin(s * 0.47 + 1) * grados * 0.55f};
    }

    /** Cuánto se abre y se cierra la vista (1 = normal). */
    public static double vista() {
        if (Estado.cordura >= 45 || Estado.desmayo > 0) {
            return 1;
        }
        double s = System.currentTimeMillis() % 1_000_000L / 1000.0;
        return 1 + Math.sin(s * 1.3) * 0.14 * (45 - Estado.cordura) / 45.0;
    }

    static void dibujar(DrawContext d, int ancho, int alto) {
        if (Estado.cordura >= 90) {
            return;
        }
        if (System.currentTimeMillis() < apagonHasta) {
            d.fill(0, 0, ancho, alto, 0xF8000000);
        }
        // Sombra morada que late en los bordes.
        float latido = 0.75f + 0.25f * (float) Math.sin(System.currentTimeMillis() / (420.0 - 250 * fuerza()));
        int pasos = 12;
        for (int i = 0; i < pasos; i++) {
            int alfa = (int) (230 * (0.25f + 0.75f * fuerza()) * latido * (pasos - i) / pasos);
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
