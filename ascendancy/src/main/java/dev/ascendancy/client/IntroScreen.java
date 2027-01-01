package dev.ascendancy.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Termina la animación si la carga acabó antes que ella. Se salta con clic o cualquier tecla. */
public class IntroScreen extends Screen {
    private final Screen siguiente;

    public IntroScreen(Screen siguiente) {
        super(Text.literal("ASCENDANCY"));
        this.siguiente = siguiente;
    }

    @Override
    public void render(DrawContext dibujo, int mouseX, int mouseY, float delta) {
        if (Intro.terminada()) {
            client.setScreen(siguiente);
            return;
        }
        Intro.dibujar(dibujo);
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        Intro.saltar();
        return true;
    }

    @Override
    public boolean keyPressed(int tecla, int codigo, int modificadores) {
        Intro.saltar();
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
