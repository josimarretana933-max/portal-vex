package dev.ascendancy.client;

import dev.ascendancy.Npc;
import dev.ascendancy.Red;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.Perspective;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/** Conversación: la cámara se detiene en la cara del NPC. */
public class DialogoPantalla extends Screen {
    private final Npc npc;
    private final String quien;
    private String linea;
    private int letras;
    private boolean ocultaba;
    private Perspective vistaAntes;
    private boolean preparado;

    public DialogoPantalla(Npc npc, boolean golpe) {
        super(npc.getType().getName());
        this.npc = npc;
        this.quien = EntityType.getId(npc.getType()).getPath();
        this.linea = golpe ? "dialogue.ascendancy.hit" : "dialogue.ascendancy." + quien + ".hello";
    }

    @Override
    protected void init() {
        if (!preparado) {
            preparado = true;
            ocultaba = client.options.hudHidden;
            vistaAntes = client.options.getPerspective();
            client.options.hudHidden = true;
            client.options.setPerspective(Perspective.FIRST_PERSON);
        }
        opciones();
    }

    private void opciones() {
        clearChildren();
        String base = "dialogue.ascendancy." + quien + ".";
        int y = height - 66;
        if (linea.equals("dialogue.ascendancy.hit")) {
            opcion(y, "dialogue.ascendancy.sorry", "dialogue.ascendancy.forgiven");
            opcion(y + 20, "dialogue.ascendancy.bye", null);
        } else if (linea.equals("dialogue.ascendancy.forgiven")) {
            opcion(y + 20, "dialogue.ascendancy.bye", null);
        } else {
            opcion(y, base + "q1", base + "a1");
            opcion(y + 20, base + "q2", base + "a2");
            if (quien.equals("temple_keeper")) {
                opcion(y + 40, "dialogue.ascendancy.temple_keeper.no", "dialogue.ascendancy.temple_keeper.beg");
            } else {
                opcion(y + 40, "dialogue.ascendancy.bye", null);
            }
        }
    }

    private void opcion(int y, String texto, String respuesta) {
        addDrawableChild(ButtonWidget.builder(Text.translatable(texto), b -> {
            if (respuesta == null) {
                close();
            } else {
                linea = respuesta;
                letras = 0;
                opciones();
            }
        }).dimensions(width / 2 - 100, y, 200, 18).build());
    }

    @Override
    public void tick() {
        if (npc.isRemoved() || client.player == null || client.player.squaredDistanceTo(npc) > 64) {
            close();
            return;
        }
        int total = Text.translatable(linea).getString().length();
        if (letras < total) {
            letras += 2;
            if (letras % 4 == 0) {
                client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(), 1.6f, 0.15f));
            }
        }
    }

    private void mirar(float delta) {
        Entity yo = client.player;
        Vec3d d = npc.getEyePos().subtract(yo.getEyePos()).add(0, -0.15, 0);
        float yaw = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        float k = Math.min(1, delta * 0.15f);
        yo.setYaw(yo.getYaw() + MathHelper.wrapDegrees(yaw - yo.getYaw()) * k);
        yo.setPitch(yo.getPitch() + (pitch - yo.getPitch()) * k);
    }

    @Override
    public void renderBackground(DrawContext d, int x, int y, float delta) {
        d.fill(0, 0, width, 24, 0xFF000000);
        d.fill(0, height - 132, width, height, 0xC8000000);
        d.fill(0, height - 132, width, height - 131, 0xFF2ECC71);
    }

    @Override
    public void render(DrawContext d, int x, int y, float delta) {
        if (client.player == null) {
            return;
        }
        mirar(client.getRenderTickCounter().getLastFrameDuration());
        super.render(d, x, y, delta);
        d.drawCenteredTextWithShadow(textRenderer, Hud.suave(title), width / 2, height - 124, 0x2ECC71);
        String todo = Text.translatable(linea).getString();
        List<OrderedText> lineas = textRenderer.wrapLines(
                Hud.suave(Text.literal(todo.substring(0, Math.min(letras, todo.length())))), Math.min(320, width - 20));
        for (int i = 0; i < lineas.size() && i < 4; i++) {
            d.drawCenteredTextWithShadow(textRenderer, lineas.get(i), width / 2, height - 110 + i * 10, 0xFFFFFF);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        client.options.hudHidden = ocultaba;
        client.options.setPerspective(vistaAntes);
        ClientPlayNetworking.send(new Red.FinDialogo(npc.getId()));
    }
}
