package dev.ascendancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ascendancy.Contenido;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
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

    private static float avisoHambre = 0;
    private static float avisoPierna = 0;
    private static int ultimaPierna = 0;
    private static long ultimoCuadro = 0;

    /** Los avisos suben desde abajo al aparecer y bajan al irse. */
    private static void avisos(DrawContext d, MinecraftClient mc, boolean hambre, int alto) {
        long ahora = System.currentTimeMillis();
        float paso = Math.min(100, ahora - ultimoCuadro) / 350f;
        ultimoCuadro = ahora;
        avisoHambre = MathHelper.clamp(avisoHambre + (hambre ? paso : -paso), 0, 1);
        avisoPierna = MathHelper.clamp(avisoPierna + (Estado.pierna > 0 ? paso : -paso), 0, 1);
        if (Estado.pierna > 0) {
            ultimaPierna = Estado.pierna;
        }
        float h = avisoHambre * avisoHambre * (3 - 2 * avisoHambre);
        if (avisoHambre > 0) {
            aviso(d, mc, Items.BREAD, Text.translatable("message.ascendancy.hambre"), Math.round(alto - 22 + (1 - h) * 26));
        }
        if (avisoPierna > 0) {
            float p = avisoPierna * avisoPierna * (3 - 2 * avisoPierna);
            int arriba = alto - 22 - Math.round(20 * h);
            aviso(d, mc, Items.BONE, Text.translatable("gui.ascendancy.leg", Estado.reloj(ultimaPierna)),
                    Math.round(arriba + (1 - p) * (alto - arriba + 4)));
        }
    }

    private static void aviso(DrawContext d, MinecraftClient mc, Item icono, Text texto, int y) {
        imagen(d, "aviso", 5, y, 110, 18);
        d.drawItem(new ItemStack(icono), 9, y + 1);
        d.drawTextWithShadow(mc.textRenderer, suave(texto), 29, y + 4, 0xF2E8DA);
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
            ItemStack s = Cordura.mentira(i, j.getInventory().getStack(i));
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
            Cordura.dibujar(d, ancho, alto);
            // Azul (habilidad), rojo (vida) y gris (resistencia).
            int cx = ancho / 2;
            int c = alto - 18;
            imagen(d, "adorno", cx - 114, c - 14, 228, 28);
            float carga = Math.max(0, Math.min(1, Estado.carga / 100f));
            imagen(d, "barra_fondo", cx - 98, c - 2, 44, 4);
            imagen(d, "barra_azul", cx - 98, c - 2, 44, 4, 1 - carga, 1);
            imagen(d, "barra_fondo", cx + 54, c - 2, 44, 4);
            imagen(d, Estado.agotado ? "barra_roja" : "barra_gris", cx + 54, c - 2, 44, 4,
                    0, Math.max(0, Math.min(1, Estado.resistencia / 100f)));
            imagen(d, "azul", cx - 52, c - 8, 19, 17);
            imagen(d, "gris", cx + 33, c - 8, 19, 17);

            float vida = Math.max(0, Math.min(1, j.getHealth() / j.getMaxHealth()));
            int hy = c - 12;
            imagen(d, "vacio", cx - 14, hy, 28, 25);
            int corte = Math.round(25 * (1 - vida));
            d.enableScissor(cx - 14, hy + corte, cx + 14, hy + 25);
            imagen(d, "rojo", cx - 14, hy, 28, 25);
            d.disableScissor();

            if (Estado.cordura < 100) {
                imagen(d, "barra_fondo", cx - 24, c - 21, 48, 5);
                imagen(d, "barra_cordura", cx - 24, c - 21, 48, 5, 0, Estado.cordura / 100f);
            }
            if (j.getAir() < j.getMaxAir()) {
                float aire = Math.max(0, j.getAir()) / (float) j.getMaxAir();
                imagen(d, "barra_fondo", cx - 24, c - 29, 48, 5);
                imagen(d, "barra_aire", cx - 24, c - 29, 48, 5, 0, aire);
            }
            avisos(d, mc, j.getHungerManager().getFoodLevel() <= 6, alto);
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
