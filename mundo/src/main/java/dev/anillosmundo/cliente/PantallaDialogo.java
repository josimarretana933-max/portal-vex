package dev.anillosmundo.cliente;

import dev.anillosmundo.Red;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Ventana de dialogo con retrato y globo de texto. */
public class PantallaDialogo extends Screen {
    private final Red.Dialogo datos;
    private int x, y, ancho, alto;

    public PantallaDialogo(Red.Dialogo datos) {
        super(Text.empty());
        this.datos = datos;
    }

    @Override
    protected void init() {
        ancho = Math.min(width - 16, 340);
        alto = Math.min(height - 16, 190);
        x = (width - ancho) / 2;
        y = (height - alto) / 2;
        if (datos.pendiente()) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Entregar"),
                    b -> ClientPlayNetworking.send(new Red.Entregar(true)))
                    .dimensions(x + ancho - 170, y + alto - 26, 80, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal("Cerrar"), b -> close())
                .dimensions(x + ancho - 86, y + alto - 26, 80, 20).build());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(x - 2, y - 2, x + ancho + 2, y + alto + 2, 0xFF101010);
        ctx.fill(x, y, x + ancho, y + alto, 0xFFC6C6C6);
        // retrato
        int px = x + 8, py = y + 10;
        ctx.fill(px - 1, py - 1, px + 81, py + 113, 0xFF101010);
        ctx.fill(px, py, px + 80, py + 112, 0xFF5A5A62);
        ctx.drawTexture(CaballeroRenderer.PIEL, px + 16, py + 8, 48, 48, 8, 8, 8, 8, 64, 64);     // cabeza
        ctx.drawTexture(CaballeroRenderer.PIEL, px + 16, py + 56, 48, 56, 20, 20, 8, 10, 64, 64); // pecho
        ctx.drawTexture(CaballeroRenderer.PIEL, px + 4, py + 56, 12, 56, 44, 20, 4, 10, 64, 64);
        ctx.drawTexture(CaballeroRenderer.PIEL, px + 64, py + 56, 12, 56, 44, 20, 4, 10, 64, 64);
        // globo de texto
        int gx = x + 98, gy = y + 10, gw = ancho - 106, gh = alto - 44;
        ctx.fill(gx, gy, gx + gw, gy + gh, 0xFFF0ECE8);
        for (int i = 0; i < 7; i++) ctx.fill(gx - 7 + i, gy + 34 - i, gx - 6 + i, gy + 35 + i, 0xFFF0ECE8);
        List<OrderedText> lineas = new ArrayList<>();
        for (Text t : datos.lineas()) lineas.addAll(textRenderer.wrapLines(t, gw - 12));
        int ly = gy + 6;
        for (OrderedText l : lineas) {
            if (ly > gy + gh - 10) break;
            ctx.drawText(textRenderer, l, gx + 6, ly, 0xFF202020, false);
            ly += 11;
        }
    }
}
