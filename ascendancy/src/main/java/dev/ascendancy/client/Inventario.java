package dev.ascendancy.client;

import dev.ascendancy.Personajes;
import dev.ascendancy.mixin.SlotAccessor;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;

/** Inventario propio: 27 casillas, 9 en vertical a la izquierda y tiras de crafteo, guías y misiones. */
public class Inventario extends HandledScreen<PlayerScreenHandler> {
    private static final int ORO = 0xFFD9A93B;
    private static final int PANEL = 0xF01F3A68;
    private boolean crafteo = false;

    public Inventario(PlayerEntity jugador) {
        super(jugador.playerScreenHandler, jugador.getInventory(), Text.literal("Inventario"));
        backgroundWidth = 292;
        backgroundHeight = 176;
    }

    @Override
    protected void init() {
        super.init();
        acomodar();
    }

    private void poner(int indice, int sx, int sy) {
        SlotAccessor s = (SlotAccessor) handler.slots.get(indice);
        s.ascendancy$x(sx);
        s.ascendancy$y(sy);
    }

    private void acomodar() {
        // 0 resultado, 1-4 crafteo, 5-8 armadura, 9-35 inventario, 36-44 barra, 45 otra mano.
        for (int i = 0; i < 9; i++) {
            poner(36 + i, 7, 7 + i * 18);
        }
        for (int i = 0; i < 27; i++) {
            poner(9 + i, 105 + (i % 9) * 18, 55 + (i / 9) * 18);
        }
        for (int i = 0; i < 4; i++) {
            poner(5 + i, 105 + i * 20, 18);
        }
        poner(45, 193, 18);
        for (int i = 0; i < 4; i++) {
            poner(1 + i, crafteo ? 196 + (i % 2) * 18 : -9999, crafteo ? 135 + (i / 2) * 18 : -9999);
        }
        poner(0, crafteo ? 252 : -9999, crafteo ? 144 : -9999);
    }

    private void marco(DrawContext d, int x1, int y1, int x2, int y2) {
        d.fill(x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xFF120C08);
        d.fill(x1, y1, x2, y2, ORO);
        d.fill(x1 + 2, y1 + 2, x2 - 2, y2 - 2, PANEL);
    }

    private void tira(DrawContext d, int x1, int y1, ItemStack icono, int color, boolean lateral) {
        int w = 22;
        int h = 22;
        d.fill(x1, y1, x1 + w, y1 + h, 0xFF120C08);
        d.fill(x1 + 1, y1 + 1, x1 + w - 1, y1 + h - 1, color);
        // Punta irregular, como un marcador de libro.
        if (lateral) {
            d.fill(x1 + w - 4, y1 + 8, x1 + w, y1 + 13, 0xFF120C08);
        } else {
            d.fill(x1 + 8, y1 + h - 4, x1 + 13, y1 + h, 0xFF120C08);
        }
        d.drawItem(icono, x1 + 3, y1 + 2);
    }

    @Override
    protected void drawBackground(DrawContext d, float delta, int mouseX, int mouseY) {
        tira(d, x + 109, y + 110, new ItemStack(Blocks.CRAFTING_TABLE), 0xFF6B4424, false);
        tira(d, x + 141, y + 110, new ItemStack(Items.BOOK), 0xFF5A3A86, false);
        tira(d, x + 270, y + 22, new ItemStack(Items.WRITABLE_BOOK), 0xFF3F6B3A, true);

        marco(d, x + 3, y + 3, x + 27, y + 173);
        marco(d, x + 31, y + 3, x + 272, y + 113);
        marco(d, x + 35, y + 7, x + 97, y + 109);

        InventoryScreen.drawEntity(d, x + 37, y + 9, x + 95, y + 70, 27, 0.0625f, mouseX, mouseY, client.player);
        d.drawCenteredTextWithShadow(textRenderer, Personajes.NOMBRES[Estado.activo], x + 66, y + 72, 0xFFFFFF);
        d.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.ascendancy.estado"), x + 66, y + 83, 0x55FF77);
        cara(d, x + 44, y + 94);
        d.drawTextWithShadow(textRenderer, Text.translatable("gui.ascendancy.perfil"), x + 58, y + 96, 0xFFFFFF);

        if (crafteo) {
            marco(d, x + 190, y + 129, x + 274, y + 175);
            d.drawTextWithShadow(textRenderer, ">", x + 238, y + 148, 0xFFFFFF);
        }
        for (Slot s : handler.slots) {
            if (s.x > -100) {
                d.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF4A6DAA);
                d.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF13244A);
            }
        }
    }

    private void cara(DrawContext d, int cx, int cy) {
        d.fill(cx, cy, cx + 11, cy + 11, 0xFFFFD84A);
        d.fill(cx + 2, cy + 3, cx + 4, cy + 5, 0xFF3A2A00);
        d.fill(cx + 7, cy + 3, cx + 9, cy + 5, 0xFF3A2A00);
        d.fill(cx + 2, cy + 7, cx + 3, cy + 8, 0xFF3A2A00);
        d.fill(cx + 3, cy + 8, cx + 8, cy + 9, 0xFF3A2A00);
        d.fill(cx + 8, cy + 7, cx + 9, cy + 8, 0xFF3A2A00);
    }

    private boolean sobre(double mx, double my, int x1, int y1) {
        return mx >= x + x1 && mx < x + x1 + 22 && my >= y + y1 && my < y + y1 + 22;
    }

    @Override
    public void render(DrawContext d, int mouseX, int mouseY, float delta) {
        super.render(d, mouseX, mouseY, delta);
        String clave = sobre(mouseX, mouseY, 109, 114) ? "gui.ascendancy.crafteo"
                : sobre(mouseX, mouseY, 141, 114) ? "gui.ascendancy.guias"
                : sobre(mouseX, mouseY, 270, 22) ? "gui.ascendancy.misiones" : null;
        if (clave != null) {
            d.drawTooltip(textRenderer, Text.translatable(clave), mouseX, mouseY);
        }
        drawMouseoverTooltip(d, mouseX, mouseY);
    }

    @Override
    protected void drawForeground(DrawContext d, int mouseX, int mouseY) {
        // Sin títulos originales.
    }

    @Override
    public boolean mouseClicked(double mx, double my, int boton) {
        if (sobre(mx, my, 109, 114)) {
            crafteo = !crafteo;
            acomodar();
            return true;
        }
        if (sobre(mx, my, 141, 114) || sobre(mx, my, 270, 22)) {
            client.player.sendMessage(Text.translatable("message.ascendancy.pronto"), true);
            close();
            return true;
        }
        return super.mouseClicked(mx, my, boton);
    }
}
