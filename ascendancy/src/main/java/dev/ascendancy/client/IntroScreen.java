package dev.ascendancy.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Animación de inicio: 210 imágenes a 30 por segundo. Se salta con clic o cualquier tecla. */
public class IntroScreen extends Screen {
    private static final int CUADROS = 210;
    private static final int FPS = 30;
    private static final int ANCHO = 320;
    private static final int ALTO = 180;

    private final Screen siguiente;
    private long inicio = -1;
    private int anterior = -1;
    private boolean terminada = false;

    public IntroScreen(Screen siguiente) {
        super(Text.literal("ASCENDANCY"));
        this.siguiente = siguiente;
    }

    private static Identifier cuadro(int n) {
        return Identifier.of("ascendancy", String.format(java.util.Locale.ROOT, "textures/intro/f%03d.png", n));
    }

    @Override
    public void render(DrawContext dibujo, int mouseX, int mouseY, float delta) {
        dibujo.fill(0, 0, width, height, 0xFF000000);
        // Espera a que desaparezca la pantalla de Mojang Studios.
        if (client.getOverlay() != null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        if (inicio < 0) {
            inicio = ahora;
        }
        long paso = ahora - inicio;
        int n = (int) Math.min(CUADROS - 1, paso * FPS / 1000);

        float escala = Math.min(width / (float) ANCHO, height / (float) ALTO);
        int w = Math.round(ANCHO * escala);
        int h = Math.round(ALTO * escala);
        dibujo.drawTexture(cuadro(n), (width - w) / 2, (height - h) / 2, w, h, 0f, 0f, ANCHO, ALTO, ANCHO, ALTO);

        if (anterior >= 0 && anterior != n) {
            client.getTextureManager().destroyTexture(cuadro(anterior));
        }
        anterior = n;

        if (paso > CUADROS * 1000L / FPS + 900) {
            terminar();
        }
    }

    private void terminar() {
        if (terminada) {
            return;
        }
        terminada = true;
        if (anterior >= 0) {
            client.getTextureManager().destroyTexture(cuadro(anterior));
        }
        client.setScreen(siguiente);
    }

    private boolean saltar() {
        if (inicio >= 0 && System.currentTimeMillis() - inicio > 300) {
            terminar();
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        return saltar();
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        return saltar();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
