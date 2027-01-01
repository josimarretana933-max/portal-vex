package dev.ascendancy.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/** Caras, ojos y figuras que flotan en el mundo, siempre de frente. Los bloques las tapan. */
public class Visiones {
    private static class Vision {
        Vec3d pos;
        String textura;
        float ancho;
        float alto;
        int vida;
        int dura;
    }

    private static final List<Vision> LISTA = new ArrayList<>();
    private static int esperaFigura = 200;
    private static int esperaCara = 100;
    private static int esperaOjos = 140;

    static void limpiar() {
        LISTA.clear();
    }

    static void tick(MinecraftClient mc) {
        Random azar = mc.player.getRandom();
        int c = Estado.cordura;
        float f = Cordura.fuerza();
        if (c < 75 && --esperaFigura <= 0) {
            esperaFigura = Cordura.pausa(azar, 420);
            crear(mc, "sombra", 14 + azar.nextInt(10) - f * 6, 1.1f, 2.4f, 1.2f, 90);
        }
        if (c < 60 && --esperaCara <= 0) {
            esperaCara = Cordura.pausa(azar, 200);
            float tam = 0.9f + f * 1.6f;
            crear(mc, "cara" + azar.nextInt(3), 7 - f * 3 + azar.nextInt(5), tam * 0.8f, tam, 1.2f + azar.nextFloat(), 50 + (int) (f * 40));
        }
        if (c < 60 && --esperaOjos <= 0) {
            esperaOjos = Cordura.pausa(azar, 160);
            crear(mc, "ojos", 8 + azar.nextInt(8), 0.8f + f, (0.8f + f) * 0.4f, 0.6f + azar.nextFloat() * 2, 70);
        }
        LISTA.removeIf(v -> {
            v.vida++;
            // Desaparecen si te acercas demasiado.
            return v.vida >= v.dura || v.pos.distanceTo(mc.player.getEyePos()) < 2.5;
        });
    }

    /** Dentro de lo que el jugador está mirando. */
    private static void crear(MinecraftClient mc, String textura, float lejos, float ancho, float alto, float altura, int dura) {
        Random azar = mc.player.getRandom();
        double angulo = Math.toRadians(mc.player.getYaw() + azar.nextInt(81) - 40);
        Vision v = new Vision();
        v.pos = new Vec3d(mc.player.getX() - Math.sin(angulo) * lejos, mc.player.getY() + altura,
                mc.player.getZ() + Math.cos(angulo) * lejos);
        v.textura = textura;
        v.ancho = ancho;
        v.alto = alto;
        v.dura = dura;
        LISTA.add(v);
    }

    static void dibujar(WorldRenderContext contexto) {
        if (LISTA.isEmpty() || contexto.consumers() == null) {
            return;
        }
        MatrixStack m = contexto.matrixStack();
        Vec3d camara = contexto.camera().getPos();
        for (Vision v : LISTA) {
            float alfa = (float) Math.min(1, Math.sin(Math.PI * v.vida / v.dura) * 1.6);
            m.push();
            m.translate(v.pos.x - camara.x, v.pos.y - camara.y, v.pos.z - camara.z);
            m.multiply(contexto.camera().getRotation());
            VertexConsumer b = contexto.consumers().getBuffer(RenderLayer.getEntityTranslucent(
                    Identifier.of("ascendancy", "textures/gui/" + v.textura + ".png")));
            float w = v.ancho / 2;
            float h = v.alto / 2;
            punto(b, m.peek(), w, -h, 1, 1, alfa);
            punto(b, m.peek(), w, h, 1, 0, alfa);
            punto(b, m.peek(), -w, h, 0, 0, alfa);
            punto(b, m.peek(), -w, -h, 0, 1, alfa);
            m.pop();
        }
    }

    private static void punto(VertexConsumer b, MatrixStack.Entry e, float x, float y, float u, float v, float alfa) {
        b.vertex(e.getPositionMatrix(), x, y, 0).color(1f, 1f, 1f, Math.max(0, alfa)).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(e, 0, 1, 0);
    }
}
