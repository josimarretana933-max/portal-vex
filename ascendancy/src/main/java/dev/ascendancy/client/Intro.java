package dev.ascendancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.Locale;

/**
 * La animación de inicio, compartida por la pantalla de carga (en lugar de Mojang Studios)
 * y por IntroScreen. Los cuadros se leen del propio jar porque durante la carga
 * los recursos del juego todavía no existen.
 */
public class Intro {
    private static final int CUADROS = 210;
    private static final int FPS = 30;
    private static final int ANCHO = 320;
    private static final int ALTO = 180;
    private static final Identifier ID = Identifier.of("ascendancy", "dinamica/intro");

    private static NativeImageBackedTexture textura;
    private static long inicio = -1;
    private static int cargado = -1;
    private static boolean saltada = false;

    public static boolean terminada() {
        return saltada || (inicio >= 0 && System.currentTimeMillis() - inicio > CUADROS * 1000L / FPS + 900);
    }

    public static void saltar() {
        if (inicio >= 0 && System.currentTimeMillis() - inicio > 300) {
            saltada = true;
        }
    }

    public static void dibujar(DrawContext d) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (inicio < 0) {
            inicio = System.currentTimeMillis();
        }
        if (textura == null) {
            textura = new NativeImageBackedTexture(ANCHO, ALTO, true);
            mc.getTextureManager().registerTexture(ID, textura);
        }
        int n = (int) Math.min(CUADROS - 1, (System.currentTimeMillis() - inicio) * FPS / 1000);
        if (n != cargado) {
            cargado = n;
            String ruta = String.format(Locale.ROOT, "/assets/ascendancy/textures/intro/f%03d.png", n);
            try (InputStream en = Intro.class.getResourceAsStream(ruta);
                 NativeImage cuadro = NativeImage.read(en)) {
                textura.getImage().copyFrom(cuadro);
                textura.upload();
            } catch (Exception e) {
                saltada = true;
            }
        }
        int ancho = d.getScaledWindowWidth();
        int alto = d.getScaledWindowHeight();
        d.fill(0, 0, ancho, alto, 0xFF000000);
        d.draw();
        float escala = Math.min(ancho / (float) ANCHO, alto / (float) ALTO);
        int w = Math.round(ANCHO * escala);
        int h = Math.round(ALTO * escala);
        textura.setFilter(true, false);
        RenderSystem.disableBlend();
        d.drawTexture(ID, (ancho - w) / 2, (alto - h) / 2, w, h, 0f, 0f, ANCHO, ALTO, ANCHO, ALTO);
    }
}
