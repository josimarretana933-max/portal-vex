package dev.ascendancy.client;

import dev.ascendancy.Contenido;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class Hud {
    private static Identifier corazon(String n) {
        return Identifier.of("ascendancy", "textures/gui/" + n + ".png");
    }

    static int contar(PlayerEntity j, Item item) {
        int total = 0;
        for (int i = 0; i < j.getInventory().size(); i++) {
            ItemStack s = j.getInventory().getStack(i);
            if (s.isOf(item)) {
                total += s.getCount();
            }
        }
        return total;
    }

    public static void dibujar(DrawContext d) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerEntity j = mc.player;
        if (j == null || mc.options.hudHidden || j.isSpectator()) {
            return;
        }
        int ancho = d.getScaledWindowWidth();
        int alto = d.getScaledWindowHeight();

        // Barra vertical de 9, a la izquierda.
        int y0 = alto / 2 - 90;
        for (int i = 0; i < 9; i++) {
            int y = y0 + i * 20;
            boolean elegida = i == j.getInventory().selectedSlot;
            d.fill(3, y, 23, y + 20, elegida ? 0xFFF2D27A : 0xFF2F6FD0);
            d.fill(4, y + 1, 22, y + 19, 0xB0102348);
            ItemStack s = j.getInventory().getStack(i);
            d.drawItem(s, 5, y + 2);
            d.drawItemInSlot(mc.textRenderer, s, 5, y + 2);
        }
        ItemStack otra = j.getOffHandStack();
        if (!otra.isEmpty()) {
            d.fill(25, y0 + 160, 45, y0 + 180, 0xB0102348);
            d.drawItem(otra, 27, y0 + 162);
            d.drawItemInSlot(mc.textRenderer, otra, 27, y0 + 162);
        }

        if (!j.isCreative()) {
            // Corazón rojo grande (vida), azul (habilidad) y gris (resistencia).
            int cx = ancho / 2;
            int base = alto - 6;
            float vida = Math.min(1, j.getHealth() / j.getMaxHealth());
            d.drawTexture(corazon("vacio"), cx - 18, base - 30, 36, 30, 0, 0, 18, 15, 18, 15);
            int filas = (int) Math.ceil(vida * 15);
            d.drawTexture(corazon("rojo"), cx - 18, base - filas * 2, 36, filas * 2, 0, 15 - filas, 18, filas, 18, 15);
            String numero = String.valueOf((int) Math.ceil(j.getHealth()));
            d.drawCenteredTextWithShadow(mc.textRenderer, numero, cx, base - 20, 0xFFFFFF);

            d.drawTexture(corazon("azul"), cx - 42, base - 22, 18, 15, 0, 0, 18, 15, 18, 15);
            barra(d, cx - 104, base - 17, Estado.carga / 100f, 0xFF3C8CF0, true);
            d.drawTexture(corazon("gris"), cx + 24, base - 22, 18, 15, 0, 0, 18, 15, 18, 15);
            barra(d, cx + 44, base - 17, Estado.resistencia / 100f, Estado.agotado ? 0xFFD05050 : 0xFFB8BEC8, false);

            if (j.getAir() < j.getMaxAir()) {
                barra(d, cx - 30, base - 40, Math.max(0, j.getAir()) / (float) j.getMaxAir(), 0xFF80E0FF, false);
            }
            if (j.getHungerManager().getFoodLevel() <= 6) {
                Text aviso = Text.translatable("message.ascendancy.hambre");
                int w = mc.textRenderer.getWidth(aviso);
                d.fill(ancho - w - 14, alto - 24, ancho - 4, alto - 8, 0xB0000000);
                d.drawTextWithShadow(mc.textRenderer, aviso, ancho - w - 9, alto - 20, 0xFFD27A);
            }
        }

        // Dinero arriba a la izquierda.
        Item[] monedas = {Contenido.ORO, Contenido.PLATA, Contenido.BRONCE};
        int x = 5;
        for (Item m : monedas) {
            d.drawItem(new ItemStack(m), x, 4);
            String n = String.valueOf(contar(j, m));
            d.drawTextWithShadow(mc.textRenderer, n, x + 17, 9, 0xFFFFFF);
            x += 24 + mc.textRenderer.getWidth(n);
        }
    }

    private static void barra(DrawContext d, int x, int y, float parte, int color, boolean haciaIzquierda) {
        int largo = 60;
        int lleno = Math.round(largo * Math.max(0, Math.min(1, parte)));
        d.fill(x - 1, y - 1, x + largo + 1, y + 6, 0xFF1A1210);
        d.fill(x, y, x + largo, y + 5, 0xFF3A3238);
        if (haciaIzquierda) {
            d.fill(x + largo - lleno, y, x + largo, y + 5, color);
        } else {
            d.fill(x, y, x + lleno, y + 5, color);
        }
    }
}
