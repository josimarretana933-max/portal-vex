package dev.ascendancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ascendancy.Contenido;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** HUD suave: texturas a 4x con filtrado lineal y letra sin píxeles. */
public class Hud {
    private static final Style SUAVE = Style.EMPTY.withFont(Identifier.of("ascendancy", "suave"));

    static Text suave(Text t) {
        return t.copy().fillStyle(SUAVE);
    }

    private static Identifier textura(String n) {
        Identifier id = Identifier.of("ascendancy", "textures/gui/" + n + ".png");
        MinecraftClient.getInstance().getTextureManager().getTexture(id).setFilter(true, false);
        return id;
    }

    /** Dibuja una parte (de u0 a u1, en fracción) de una textura hecha a 4x del tamaño pedido. */
    static void imagen(DrawContext d, String n, int x, int y, int w, int h, float u0, float u1) {
        int a = Math.round(w * u0);
        int b = Math.round(w * u1);
        if (b <= a) {
            return;
        }
        Identifier id = textura(n);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        d.drawTexture(id, x + a, y, b - a, h, a * 4f, 0f, (b - a) * 4, h * 4, w * 4, h * 4);
        RenderSystem.disableBlend();
    }

    static void imagen(DrawContext d, String n, int x, int y, int w, int h) {
        imagen(d, n, x, y, w, h, 0, 1);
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

    private static void desmayo(DrawContext d, MinecraftClient mc) {
        int cx = d.getScaledWindowWidth() / 2;
        int cy = d.getScaledWindowHeight() / 2;
        d.fill(0, 0, cx * 2 + 2, cy * 2 + 2, 0xFF000000);
        d.drawCenteredTextWithShadow(mc.textRenderer, suave(Text.translatable("gui.ascendancy.fainted")), cx, cy - 30, 0xE8E0D0);
        d.getMatrices().push();
        d.getMatrices().translate(cx, cy - 12, 0);
        d.getMatrices().scale(2.5f, 2.5f, 1f);
        d.drawCenteredTextWithShadow(mc.textRenderer, suave(Text.literal(Estado.reloj(Estado.desmayo))), 0, 0, 0xFFFFFF);
        d.getMatrices().pop();
        d.drawCenteredTextWithShadow(mc.textRenderer, suave(Text.translatable("gui.ascendancy.fainted_hint")), cx, cy + 24, 0x8890A0);
    }

    public static void dibujar(DrawContext d) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerEntity j = mc.player;
        if (j == null) {
            return;
        }
        if (Transicion.activa()) {
            Transicion.dibujar(d);
            return;
        }
        if (Estado.desmayo > 0) {
            desmayo(d, mc);
            return;
        }
        if (mc.options.hudHidden || j.isSpectator()) {
            return;
        }
        int ancho = d.getScaledWindowWidth();
        int alto = d.getScaledWindowHeight();

        // Barra vertical de 9, a la izquierda.
        int y0 = alto / 2 - 94;
        for (int i = 0; i < 9; i++) {
            int y = y0 + i * 21;
            boolean elegida = i == j.getInventory().selectedSlot;
            imagen(d, elegida ? "elegida" : "casilla", 3, y, 22, 22);
            ItemStack s = j.getInventory().getStack(i);
            d.drawItem(s, 6, y + 3);
            d.drawItemInSlot(mc.textRenderer, s, 6, y + 3);
        }
        ItemStack otra = j.getOffHandStack();
        if (!otra.isEmpty()) {
            imagen(d, "casilla", 28, y0 + 168, 22, 22);
            d.drawItem(otra, 31, y0 + 171);
            d.drawItemInSlot(mc.textRenderer, otra, 31, y0 + 171);
        }

        if (!j.isCreative()) {
            // Azul (habilidad), rojo (vida) y gris (resistencia).
            int cx = ancho / 2;
            int x = cx - 100;
            int y = alto - 25;
            imagen(d, "adorno", x, y, 200, 22);
            float carga = Math.max(0, Math.min(1, Estado.carga / 100f));
            imagen(d, "barra_fondo", x + 15, y + 9, 48, 6);
            imagen(d, "barra_azul", x + 15, y + 9, 48, 6, 1 - carga, 1);
            imagen(d, "barra_fondo", x + 137, y + 9, 48, 6);
            imagen(d, Estado.agotado ? "barra_roja" : "barra_gris", x + 137, y + 9, 48, 6,
                    0, Math.max(0, Math.min(1, Estado.resistencia / 100f)));
            imagen(d, "azul", cx - 36, y + 2, 18, 16);
            imagen(d, "gris", cx + 18, y + 2, 18, 16);

            float vida = Math.max(0, Math.min(1, j.getHealth() / j.getMaxHealth()));
            int hy = y - 3;
            imagen(d, "vacio", cx - 14, hy, 28, 25);
            int corte = Math.round(25 * (1 - vida));
            d.enableScissor(cx - 14, hy + corte, cx + 14, hy + 25);
            imagen(d, "rojo", cx - 14, hy, 28, 25);
            d.disableScissor();

            if (j.getAir() < j.getMaxAir()) {
                float aire = Math.max(0, j.getAir()) / (float) j.getMaxAir();
                imagen(d, "barra_fondo", cx - 24, y - 12, 48, 6);
                imagen(d, "barra_aire", cx - 24, y - 12, 48, 6, 0, aire);
            }
            if (j.getHungerManager().getFoodLevel() <= 6) {
                imagen(d, "aviso", 5, alto - 22, 110, 18);
                d.drawItem(new ItemStack(net.minecraft.item.Items.BREAD), 9, alto - 21);
                d.drawTextWithShadow(mc.textRenderer, suave(Text.translatable("message.ascendancy.hambre")),
                        29, alto - 18, 0xF2E8DA);
            }
        }

        // Dinero arriba a la derecha.
        Item[] monedas = {Contenido.ORO, Contenido.PLATA, Contenido.BRONCE};
        String[] nombres = {"moneda_oro", "moneda_plata", "moneda_bronce"};
        int arriba = j.getStatusEffects().isEmpty() ? 4 : 54;
        int x = ancho - 10;
        Text[] textos = new Text[3];
        int total = 0;
        for (int i = 0; i < 3; i++) {
            textos[i] = suave(Text.literal(String.valueOf(contar(j, monedas[i]))));
            total += 17 + mc.textRenderer.getWidth(textos[i]) + (i > 0 ? 7 : 0);
        }
        int panel = Math.max(96, total + 20);
        imagen(d, "panel", ancho - panel - 2, arriba, panel, 26);
        x = ancho - 2 - (panel + total) / 2;
        for (int i = 0; i < 3; i++) {
            imagen(d, nombres[i], x, arriba + 6, 14, 14);
            d.drawTextWithShadow(mc.textRenderer, textos[i], x + 17, arriba + 9, 0xFFFFFF);
            x += 24 + mc.textRenderer.getWidth(textos[i]);
        }
    }
}
