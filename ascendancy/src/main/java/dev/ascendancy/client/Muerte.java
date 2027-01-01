package dev.ascendancy.client;

import dev.ascendancy.Red;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/** Cinemática de píxeles al morir: el corazón se parte y cae. Luego se elige dónde despertar. */
public class Muerte extends Screen {
    private static final int ESPERA = 10;
    private static final String[] CORAZON = {
            "..KKKK.....KKKK..", ".KMMMMK...KMMMMK.", "KMLLLMMK.KMMLLMMK", "KLLLMMMMKMMMMLMMK", "KLLMMMMMMMMMMMMDK",
            "KLMMMMMMMMMMMMMDK", "KMMMMMMMMMMMMMDDK", ".KMMMMMMMMMMMDDK.", "..KMMMMMMMMMDDK..", "...KDMMMMMMDDK...",
            "....KDMMMMDDK....", ".....KDMMDDK.....", "......KDDDK......", ".......KDK.......", "........K........"};

    private final long inicio = System.currentTimeMillis();
    private ButtonWidget cama;
    private ButtonWidget ruina;
    private boolean roto = false;
    private boolean elegido = false;

    public Muerte() {
        super(Text.translatable("gui.ascendancy.died"));
    }

    @Override
    protected void init() {
        cama = addDrawableChild(ButtonWidget.builder(Hud.suave(Text.translatable("gui.ascendancy.wake_bed")),
                b -> despertar(false)).dimensions(width / 2 - 154, height - 40, 150, 20).build());
        ruina = addDrawableChild(ButtonWidget.builder(Hud.suave(Text.translatable("gui.ascendancy.wake_ruins")),
                b -> despertar(true)).dimensions(width / 2 + 4, height - 40, 150, 20).build());
        cama.visible = false;
        ruina.visible = false;
    }

    private void despertar(boolean enRuina) {
        if (elegido || client.player == null) {
            return;
        }
        elegido = true;
        ClientPlayNetworking.send(new Red.Despertar(enRuina));
        client.player.requestRespawn();
    }

    private float segundos() {
        return (System.currentTimeMillis() - inicio) / 1000f;
    }

    @Override
    public void tick() {
        if (client.player != null && client.player.isAlive()) {
            client.setScreen(null);
            return;
        }
        if (!roto && segundos() > 2) {
            roto = true;
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_GLASS_BREAK, 0.6f, 1f));
        }
        boolean listo = segundos() >= ESPERA;
        cama.visible = listo;
        ruina.visible = listo;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext d, int mouseX, int mouseY, float delta) {
        float t = segundos();
        int oscuro = (int) (Math.min(1, t / 1.5f) * 255);
        d.fill(0, 0, width, height, oscuro << 24 | 0x0A0208);
        // Cenizas cuadradas que caen.
        for (int i = 0; i < 60; i++) {
            int x = (i * 97 + 13) % Math.max(1, width);
            int y = (int) ((i * 53 + t * (14 + i % 7 * 5)) % (height + 10)) - 5;
            int lado = 1 + i % 3;
            d.fill(x, y, x + lado, y + lado, i % 4 == 0 ? 0x90E0303A : 0x50806870);
        }
    }

    @Override
    public void render(DrawContext d, int mouseX, int mouseY, float delta) {
        super.render(d, mouseX, mouseY, delta);
        float t = segundos();
        int px = 5;
        int x0 = width / 2 - CORAZON[0].length() * px / 2;
        int y0 = height / 2 - 70;
        float caida = Math.max(0, t - 2);
        // Antes de romperse late; después las dos mitades se separan y caen.
        if (t < 2) {
            y0 += (int) (t * 4) % 2 * 2;
        }
        for (int f = 0; f < CORAZON.length; f++) {
            for (int c = 0; c < CORAZON[f].length(); c++) {
                char letra = CORAZON[f].charAt(c);
                if (letra == '.') {
                    continue;
                }
                int color = switch (letra) {
                    case 'K' -> 0xFF16080C;
                    case 'L' -> 0xFFFF5C54;
                    case 'D' -> 0xFF96081A;
                    default -> 0xFFE21A20;
                };
                int lado = c < 8 + (f % 2) ? -1 : 1;
                int x = x0 + c * px + (int) (lado * caida * (14 + (c * 7 + f * 3) % 9));
                int y = y0 + f * px + (int) (caida * caida * (18 + (c * 5 + f * 11) % 23));
                if (y < height) {
                    d.fill(x, y, x + px, y + px, color);
                }
            }
        }
        if (t > 2.5f) {
            d.getMatrices().push();
            d.getMatrices().translate(width / 2f, height / 2f - 10, 0);
            d.getMatrices().scale(3f, 3f, 1f);
            d.drawCenteredTextWithShadow(textRenderer, title, 0, 0, 0xFF5058);
            d.getMatrices().pop();
        }
        if (t > 3 && t < ESPERA) {
            int queda = (int) Math.ceil(ESPERA - t);
            d.drawCenteredTextWithShadow(textRenderer, Hud.suave(Text.literal(Estado.reloj(queda))),
                    width / 2, height / 2 + 30, 0xFFFFFF);
        }
    }
}
