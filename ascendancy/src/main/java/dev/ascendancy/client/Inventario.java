package dev.ascendancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ascendancy.mixin.SlotAccessor;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.CraftingRecipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeMatcher;
import net.minecraft.recipe.RecipeType;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** Inventario propio con dos vistas: mochila y fabricación 2x2 con lista de recetas. */
public class Inventario extends HandledScreen<PlayerScreenHandler> {
    private static final int FILAS_RECETAS = 6;

    private record Receta(RecipeEntry<CraftingRecipe> entrada, ItemStack resultado, boolean posible) {
    }

    private boolean crafteo = false;
    private final List<Receta> recetas = new ArrayList<>();
    private int desde = 0;
    private int elegida = -1;

    public Inventario(PlayerEntity jugador) {
        super(jugador.playerScreenHandler, jugador.getInventory(), Text.literal("Inventory"));
    }

    @Override
    protected void init() {
        acomodar();
        buscarRecetas();
    }

    private void poner(int indice, int sx, int sy) {
        SlotAccessor s = (SlotAccessor) handler.slots.get(indice);
        s.ascendancy$x(sx);
        s.ascendancy$y(sy);
    }

    private int arribaBarra() {
        return height / 2 - 94;
    }

    private void acomodar() {
        backgroundWidth = crafteo ? 304 : 298;
        backgroundHeight = crafteo ? 170 : 116;
        x = Math.max(28, (width - backgroundWidth) / 2);
        y = (height - backgroundHeight) / 2;

        // 0 resultado, 1-4 crafteo, 5-8 armadura, 9-35 inventario, 36-44 barra, 45 otra mano.
        for (int i = 0; i < 46; i++) {
            poner(i, -9999, -9999);
        }
        // La barra de 9 queda justo donde está en el HUD.
        for (int i = 0; i < 9; i++) {
            poner(36 + i, 6 - x, arribaBarra() + i * 21 + 3 - y);
        }
        if (crafteo) {
            for (int i = 0; i < 27; i++) {
                poner(9 + i, 36 + (i % 9) * 20, 95 + (i / 9) * 22);
            }
            for (int i = 0; i < 4; i++) {
                poner(1 + i, 63 + (i % 2) * 22, 33 + (i / 2) * 22);
            }
            poner(0, 164, 44);
        } else {
            for (int i = 0; i < 27; i++) {
                poner(9 + i, 83 + (i % 9) * 20, 14 + (i / 9) * 22);
            }
            for (int i = 0; i < 4; i++) {
                poner(5 + i, 4, 8 + i * 20);
            }
            poner(45, 4, 88);
        }
    }

    private void buscarRecetas() {
        recetas.clear();
        RecipeMatcher buscador = new RecipeMatcher();
        client.player.getInventory().populateRecipeFinder(buscador);
        handler.populateRecipeFinder(buscador);
        for (RecipeEntry<CraftingRecipe> e : client.world.getRecipeManager().listAllOfType(RecipeType.CRAFTING)) {
            if (!e.value().isIgnoredInRecipeBook() && e.value().fits(2, 2) && client.player.getRecipeBook().contains(e)) {
                recetas.add(new Receta(e, e.value().getResult(client.world.getRegistryManager()),
                        buscador.match(e.value(), null)));
            }
        }
        // Primero las que se pueden hacer ahora.
        recetas.sort((a, b) -> a.posible() != b.posible() ? (a.posible() ? -1 : 1)
                : a.entrada().id().compareTo(b.entrada().id()));
        desde = Math.max(0, Math.min(desde, recetas.size() - FILAS_RECETAS));
    }

    @Override
    protected void handledScreenTick() {
        if (crafteo) {
            buscarRecetas();
        }
    }

    private void fondo(DrawContext d, String nombre, int w, int h) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        d.drawTexture(Identifier.of("ascendancy", "textures/gui/" + nombre + ".png"), x, y, 0f, 0f, w, h, w, h);
        RenderSystem.disableBlend();
    }

    private void centrado(DrawContext d, Text t, int cx, int cy, int color) {
        d.drawCenteredTextWithShadow(textRenderer, t, x + cx, y + cy, color);
    }

    @Override
    protected void drawBackground(DrawContext d, float delta, int mouseX, int mouseY) {
        for (int i = 0; i < 9; i++) {
            boolean marcada = i == client.player.getInventory().selectedSlot;
            Hud.imagen(d, marcada ? "elegida" : "casilla", 3, arribaBarra() + i * 21, 22, 22);
        }
        if (crafteo) {
            dibujarFabrica(d);
        } else {
            dibujarMochila(d, mouseX, mouseY);
        }
    }

    private void dibujarMochila(DrawContext d, int mouseX, int mouseY) {
        fondo(d, "inv_principal", 298, 116);
        d.drawItem(new ItemStack(Blocks.CRAFTING_TABLE), x + 121, y + 87);
        d.drawItem(new ItemStack(Items.BOOK), x + 161, y + 87);
        d.drawItem(new ItemStack(Items.FILLED_MAP), x + 201, y + 87);
        d.drawItem(new ItemStack(Items.KNOWLEDGE_BOOK), x + 273, y + 22);

        InventoryScreen.drawEntity(d, x + 29, y + 5, x + 74, y + 56, 24, 0.0625f, mouseX, mouseY, client.player);
        centrado(d, Text.translatable("gui.ascendancy.status"), 51, 61, 0xFFFFFF);
        centrado(d, Text.translatable("gui.ascendancy.estado"), 51, 70, 0x55FF77);
        for (int lado : new int[]{33, 69}) {
            d.fill(x + lado - 1, y + 73, x + lado + 2, y + 74, 0xFF9CFF7A);
            d.fill(x + lado, y + 72, x + lado + 1, y + 75, 0xFF9CFF7A);
        }
        PlayerSkinDrawer.draw(d, Estado.textura(Estado.activo), x + 42, y + 84, 18);
        centrado(d, Text.translatable("gui.ascendancy.perfil"), 51, 102, 0xFFFFFF);
    }

    private void dibujarFabrica(DrawContext d) {
        fondo(d, "inv_fabrica", 304, 170);
        d.drawItem(new ItemStack(Blocks.CRAFTING_TABLE), x + 9, y + 29);
        d.drawTextWithShadow(textRenderer, Text.translatable("gui.ascendancy.crafting"), x + 38, y + 13, 0xFFFFFF);
        d.drawTextWithShadow(textRenderer, Text.translatable("gui.ascendancy.inventory"), x + 36, y + 81, 0xFFFFFF);
        d.drawItem(new ItemStack(Items.BOOK), x + 227, y + 9);
        d.drawTextWithShadow(textRenderer, Text.translatable("gui.ascendancy.recipes"), x + 246, y + 13, 0xFFFFFF);
        d.drawTextWithShadow(textRenderer, "x", x + 292, y + 10, 0xFFF2E0B0);

        for (int i = 0; i < FILAS_RECETAS && desde + i < recetas.size(); i++) {
            Receta r = recetas.get(desde + i);
            int ry = y + 32 + i * 21;
            if (desde + i == elegida) {
                d.fill(x + 228, ry - 2, x + 248, ry + 18, 0xFFFAD67A);
                d.fill(x + 229, ry - 1, x + 247, ry + 17, 0xFF22305A);
            }
            d.drawItem(r.resultado(), x + 230, ry);
            if (!r.posible()) {
                // Apagada: faltan materiales.
                d.getMatrices().push();
                d.getMatrices().translate(0, 0, 200);
                d.fill(x + 230, ry, x + 246, ry + 16, 0xA0222C50);
                d.getMatrices().pop();
            }
        }
        if (recetas.size() > FILAS_RECETAS) {
            int largo = 124;
            int alto = Math.max(10, largo * FILAS_RECETAS / recetas.size());
            int pos = (largo - alto) * desde / (recetas.size() - FILAS_RECETAS);
            d.fill(x + 291, y + 32 + pos, x + 294, y + 32 + pos + alto, 0xFFB8C0DC);
        }
    }

    private boolean en(double mx, double my, int x1, int y1, int w, int h) {
        return mx >= x + x1 && mx < x + x1 + w && my >= y + y1 && my < y + y1 + h;
    }

    private int recetaEn(double mx, double my) {
        for (int i = 0; i < FILAS_RECETAS && desde + i < recetas.size(); i++) {
            if (en(mx, my, 229, 31 + i * 21, 18, 18)) {
                return desde + i;
            }
        }
        return -1;
    }

    @Override
    public void render(DrawContext d, int mouseX, int mouseY, float delta) {
        super.render(d, mouseX, mouseY, delta);
        Text ayuda = null;
        if (crafteo) {
            int r = recetaEn(mouseX, mouseY);
            if (r >= 0) {
                ayuda = recetas.get(r).resultado().getName();
            }
        } else if (en(mouseX, mouseY, 114, 84, 30, 26)) {
            ayuda = Text.translatable("gui.ascendancy.crafteo");
        } else if (en(mouseX, mouseY, 154, 84, 30, 26)) {
            ayuda = Text.translatable("gui.ascendancy.guias");
        } else if (en(mouseX, mouseY, 194, 84, 30, 26)) {
            ayuda = Text.translatable("gui.ascendancy.misiones");
        } else if (en(mouseX, mouseY, 268, 14, 30, 34)) {
            ayuda = Text.translatable("gui.ascendancy.recipes");
        }
        if (ayuda != null) {
            d.drawTooltip(textRenderer, ayuda, mouseX, mouseY);
        }
        drawMouseoverTooltip(d, mouseX, mouseY);
    }

    @Override
    protected void drawForeground(DrawContext d, int mouseX, int mouseY) {
        // Sin títulos originales.
    }

    private void vista(boolean fabricar) {
        crafteo = fabricar;
        elegida = -1;
        acomodar();
        buscarRecetas();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int boton) {
        if (crafteo) {
            if (en(mx, my, 0, 20, 28, 34) || en(mx, my, 287, 7, 14, 14)) {
                vista(false);
                return true;
            }
            int r = recetaEn(mx, my);
            if (r >= 0) {
                elegida = r;
                client.interactionManager.clickRecipe(handler.syncId, recetas.get(r).entrada(), hasShiftDown());
                return true;
            }
        } else {
            if (en(mx, my, 114, 84, 30, 26) || en(mx, my, 268, 14, 30, 34)) {
                vista(true);
                return true;
            }
            if (en(mx, my, 154, 84, 30, 26) || en(mx, my, 194, 84, 30, 26)) {
                client.player.sendMessage(Text.translatable("message.ascendancy.pronto"), true);
                close();
                return true;
            }
        }
        return super.mouseClicked(mx, my, boton);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (crafteo && en(mx, my, 221, 6, 83, 162)) {
            desde = Math.max(0, Math.min(recetas.size() - FILAS_RECETAS, desde - (int) Math.signum(vertical)));
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    /** La barra de la izquierda queda fuera del panel: no cuenta como tirar el objeto. */
    @Override
    protected boolean isClickOutsideBounds(double mx, double my, int izquierda, int arriba, int boton) {
        for (Slot s : handler.slots) {
            if (isPointWithinBounds(s.x, s.y, 16, 16, mx, my)) {
                return false;
            }
        }
        return mx < izquierda || my < arriba || mx >= izquierda + backgroundWidth || my >= arriba + backgroundHeight;
    }
}
