package dev.ascendancy.client;

import dev.ascendancy.Personajes;
import dev.ascendancy.Red;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Rueda para elegir protagonista: se mantiene V, se apunta y se suelta. */
public class Selector extends Screen {
    private final KeyBinding tecla;
    private final long abierta = System.currentTimeMillis();
    private boolean soltada = false;
    private int elegido = -1;

    public Selector(KeyBinding tecla) {
        super(Text.literal("Characters"));
        this.tecla = tecla;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext d, int mouseX, int mouseY, float delta) {
        d.fill(0, 0, width, height, 0x90000814);
    }

    /** Según la dirección del mouse desde el centro: arriba, abajo a la derecha o abajo a la izquierda. */
    private int apuntado(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        if (dx * dx + dy * dy < 20 * 20) {
            return -1;
        }
        double grados = (Math.toDegrees(Math.atan2(dy, dx)) + 90 + 360) % 360;
        return (int) ((grados + 60) % 360 / 120);
    }

    @Override
    public void render(DrawContext d, int mouseX, int mouseY, float delta) {
        super.render(d, mouseX, mouseY, delta);
        elegido = apuntado(mouseX, mouseY);
        int cx = width / 2;
        int cy = height / 2;
        int radio = Math.min(80, height / 2 - 48);
        for (int i = 0; i < 3; i++) {
            double angulo = Math.toRadians(-90 + i * 120);
            int x = cx + (int) Math.round(Math.cos(angulo) * radio * 1.15);
            int y = cy + (int) Math.round(Math.sin(angulo) * radio);
            boolean marcado = i == elegido;
            int lado = marcado ? 72 : 64;
            Hud.imagen(d, marcado ? "rueda_elegida" : "rueda", x - lado / 2, y - lado / 2, lado, lado);
            PlayerSkinDrawer.draw(d, Estado.textura(i), x - 12, y - 18, 24);
            Text nombre = Hud.suave(Text.literal(Personajes.NOMBRES[i]));
            d.drawCenteredTextWithShadow(textRenderer, nombre, x, y + 30, marcado ? 0xFFE39A : 0xFFFFFF);
            barra(d, "barra_roja", x - 18, y + 10, Estado.vidas[i]);
            barra(d, "barra_gris", x - 18, y + 17, Estado.resistencias[i]);
            if (Estado.desmayos[i] > 0) {
                d.drawCenteredTextWithShadow(textRenderer,
                        Hud.suave(Text.literal(Estado.reloj(Estado.desmayos[i]))), x, y - 30, 0xFF7070);
            }
            if (i == Estado.activo) {
                d.drawCenteredTextWithShadow(textRenderer,
                        Hud.suave(Text.translatable("gui.ascendancy.active")), x, y + 40, 0x55FF99);
            }
        }
        d.drawCenteredTextWithShadow(textRenderer,
                Hud.suave(Text.translatable("gui.ascendancy.wheel_hint")), cx, cy - 4, 0xC8D0E0);
    }

    private void barra(DrawContext d, String color, int x, int y, float parte) {
        Hud.imagen(d, "barra_fondo", x, y, 36, 5);
        Hud.imagen(d, color, x, y, 36, 5, 0, Math.max(0, Math.min(1, parte)));
    }

    private void confirmar(int destino) {
        if (destino >= 0 && destino != Estado.activo) {
            ClientPlayNetworking.send(new Red.Cambiar(destino));
        }
        close();
    }

    /** Al soltar la tecla. Un toque corto sin apuntar deja la rueda abierta. */
    private void alSoltar() {
        soltada = true;
        if (elegido >= 0) {
            confirmar(elegido);
        } else if (System.currentTimeMillis() - abierta > 300) {
            close();
        }
    }

    @Override
    public boolean keyReleased(int codigo, int scan, int mods) {
        if (!soltada && tecla.matchesKey(codigo, scan)) {
            alSoltar();
            return true;
        }
        return super.keyReleased(codigo, scan, mods);
    }

    @Override
    public boolean keyPressed(int codigo, int scan, int mods) {
        if (tecla.matchesKey(codigo, scan)) {
            if (soltada) {
                confirmar(elegido);
            }
            return true;
        }
        if (codigo >= GLFW.GLFW_KEY_1 && codigo <= GLFW.GLFW_KEY_3) {
            confirmar(codigo - GLFW.GLFW_KEY_1);
            return true;
        }
        return super.keyPressed(codigo, scan, mods);
    }

    @Override
    public boolean mouseReleased(double x, double y, int boton) {
        if (!soltada && tecla.matchesMouse(boton)) {
            alSoltar();
            return true;
        }
        return super.mouseReleased(x, y, boton);
    }

    @Override
    public boolean mouseClicked(double x, double y, int boton) {
        int destino = apuntado(x, y);
        if (boton == 0 && destino >= 0) {
            confirmar(destino);
            return true;
        }
        return super.mouseClicked(x, y, boton);
    }
}
