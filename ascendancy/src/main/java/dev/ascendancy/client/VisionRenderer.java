package dev.ascendancy.client;

import dev.ascendancy.VisionEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Dibuja la visión como una imagen que siempre mira a la cámara y brilla en la oscuridad. */
public class VisionRenderer extends EntityRenderer<VisionEntity> {
    public VisionRenderer(EntityRendererFactory.Context contexto) {
        super(contexto);
    }

    @Override
    public Identifier getTexture(VisionEntity v) {
        return Identifier.of("ascendancy", "textures/gui/" + v.textura + ".png");
    }

    @Override
    public void render(VisionEntity v, float yaw, float delta, MatrixStack m, VertexConsumerProvider buffers, int luz) {
        float alfa = Math.max(0, (float) Math.min(1, Math.sin(Math.PI * (v.vida + delta) / v.dura) * 1.8));
        m.push();
        m.multiply(dispatcher.getRotation());
        VertexConsumer b = buffers.getBuffer(RenderLayer.getEntityTranslucent(getTexture(v)));
        float w = v.ancho / 2;
        float h = v.alto / 2;
        punto(b, m.peek(), w, -h, 1, 1, alfa);
        punto(b, m.peek(), w, h, 1, 0, alfa);
        punto(b, m.peek(), -w, h, 0, 0, alfa);
        punto(b, m.peek(), -w, -h, 0, 1, alfa);
        m.pop();
    }

    private static void punto(VertexConsumer b, MatrixStack.Entry e, float x, float y, float u, float v, float alfa) {
        b.vertex(e.getPositionMatrix(), x, y, 0).color(1f, 1f, 1f, alfa).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(e, 0, 1, 0);
    }
}
