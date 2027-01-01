package dev.ascendancy.client;

import dev.ascendancy.Personajes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

/** Cambio de protagonista estilo GTA: la cámara sube a saltos, viaja y baja sobre el otro. */
public class Transicion {
    private static int tick = -1;
    private static Perspective antes;
    private static double tope = 60;

    public static boolean activa() {
        return tick >= 0;
    }

    public static void empezar() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        tick = 0;
        antes = mc.options.getPerspective();
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        tope = altura(mc);
    }

    private static double altura(MinecraftClient mc) {
        int suelo = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, mc.player.getBlockX(), mc.player.getBlockZ());
        return Math.max(60, suelo - mc.player.getY() + 40);
    }

    public static void tick(MinecraftClient mc) {
        if (tick < 0) {
            return;
        }
        if (mc.player == null || mc.world == null) {
            terminar(mc);
            return;
        }
        tick++;
        // Un golpe de sonido en cada salto de la cámara.
        if (tick == 1 || tick == 9 || tick == 17) {
            sonido(mc, 0.6f + tick * 0.02f);
        } else if (tick == Personajes.BAJADA || tick == Personajes.BAJADA + 8 || tick == Personajes.BAJADA + 16) {
            sonido(mc, 1.2f - (tick - Personajes.BAJADA) * 0.02f);
        }
        if (tick == Personajes.BAJADA) {
            tope = altura(mc);
        }
        if (tick >= Personajes.FIN) {
            terminar(mc);
        }
    }

    private static void sonido(MinecraftClient mc, float tono) {
        mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, tono));
    }

    private static void terminar(MinecraftClient mc) {
        tick = -1;
        if (antes != null) {
            mc.options.setPerspective(antes);
        }
    }

    /** Tres saltos: cada uno acelera, frena y se queda quieto un instante. */
    private static float saltos(float t) {
        float[] nivel = {0f, 0.2f, 0.5f, 1f};
        int paso = MathHelper.clamp((int) (t / 8f), 0, 2);
        float parte = MathHelper.clamp((t - paso * 8f) / 5f, 0f, 1f);
        parte = parte * parte * (3 - 2 * parte);
        return MathHelper.lerp(parte, nivel[paso], nivel[paso + 1]);
    }

    /** Cuánto está subida la cámara, de 0 (en el personaje) a 1 (arriba del todo). */
    private static float subida(float delta) {
        float t = tick + delta;
        if (t < Personajes.CAMBIO) {
            return saltos(t);
        }
        if (t < Personajes.BAJADA) {
            return 1;
        }
        return 1 - saltos(t - Personajes.BAJADA);
    }

    public static double metros(float delta) {
        return subida(delta) * tope;
    }

    /** 0 = vista normal, 1 = mirando desde arriba. */
    public static float mezcla(float delta) {
        return MathHelper.clamp(subida(delta) * 5f, 0f, 1f);
    }

    static void dibujar(DrawContext d) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float delta = mc.getRenderTickCounter().getTickDelta(false);
        float t = tick + delta;
        // Destello blanco mientras se viaja al otro protagonista.
        float blanco = MathHelper.clamp(Math.min((t - Personajes.CAMBIO + 5) / 5f, (Personajes.BAJADA - t) / 6f), 0f, 1f);
        int ancho = d.getScaledWindowWidth();
        int alto = d.getScaledWindowHeight();
        if (blanco > 0.02f) {
            d.fill(0, 0, ancho, alto, ((int) (blanco * 245) << 24) | 0xDDE8F0);
        }
        if (t >= Personajes.BAJADA) {
            Text nombre = Hud.suave(Text.literal(Personajes.NOMBRES[Estado.activo]));
            d.getMatrices().push();
            d.getMatrices().translate(ancho - 16 - mc.textRenderer.getWidth(nombre) * 2f, alto - 40, 0);
            d.getMatrices().scale(2f, 2f, 1f);
            d.drawTextWithShadow(mc.textRenderer, nombre, 0, 0, 0xFFFFFF);
            d.getMatrices().pop();
        }
    }
}
