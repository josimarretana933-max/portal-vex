package dev.ascendancy.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ShieldItem;
import net.minecraft.util.Identifier;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** Cuerpo esculpido en voxeles: sustituye por completo al muñeco del juego. */
public class Voxel<T extends LivingEntity, M extends BipedEntityModel<T>> extends FeatureRenderer<T, M> {
    private static final Identifier BLANCO = Identifier.of("ascendancy", "textures/npc/blanco.png");
    private static final int ESCUDO = 6, ESPADA = 7;
    private static final float[][] NORMALES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final Map<String, Cara[][]> CACHE = new HashMap<>();

    /** Una cara de un voxel: cuatro esquinas (en medios píxeles) con su sombra. */
    private record Cara(int lado, float[] x, float[] y, float[] z, float[] sombra, int r, int g, int b) {
    }

    private final Function<T, String> quien;

    public Voxel(FeatureRendererContext<T, M> contexto, Function<T, String> quien) {
        super(contexto);
        this.quien = quien;
    }

    public static String protagonista() {
        return new String[]{"aventurero", "guerrera", "erudito"}[Estado.activo];
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider buffers, int luz, T e, float a, float b, float delta,
                       float edad, float yaw, float pitch) {
        if (e.isInvisible()) {
            return;
        }
        Cara[][] modelo = modelo(quien.apply(e));
        M m = getContextModel();
        ModelPart[] huesos = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.leftArm, m.rightArm};
        VertexConsumer v = buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(BLANCO));
        int capa = LivingEntityRenderer.getOverlay(e, 0);
        for (int i = 0; i < huesos.length; i++) {
            // El escudo y la espada de adorno se guardan si llevas algo en esa mano.
            if (i == ESCUDO && (!e.getOffHandStack().isEmpty() || e.getMainHandStack().getItem() instanceof ShieldItem)
                    || i == ESPADA && !e.getMainHandStack().isEmpty()) {
                continue;
            }
            matrices.push();
            huesos[i].rotate(matrices);
            dibujar(matrices.peek(), v, modelo[i], luz, capa);
            matrices.pop();
        }
    }

    /** El brazo en primera persona. */
    public static void brazo(MatrixStack matrices, VertexConsumerProvider buffers, int luz, ModelPart brazo, boolean derecho) {
        matrices.push();
        brazo.rotate(matrices);
        VertexConsumer v = buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(BLANCO));
        dibujar(matrices.peek(), v, modelo(protagonista())[derecho ? 2 : 3], luz, net.minecraft.client.render.OverlayTexture.DEFAULT_UV);
        matrices.pop();
    }

    private static void dibujar(MatrixStack.Entry en, VertexConsumer v, Cara[] caras, int luz, int capa) {
        for (Cara c : caras) {
            float[] n = NORMALES[c.lado];
            for (int k = 0; k < 4; k++) {
                float s = c.sombra[k];
                v.vertex(en, c.x[k] / 32, c.y[k] / 32, c.z[k] / 32)
                        .color((int) (c.r * s), (int) (c.g * s), (int) (c.b * s), 255)
                        .texture(0.5f, 0.5f).overlay(capa).light(luz).normal(en, n[0], n[1], n[2]);
            }
        }
    }

    private static Cara[][] modelo(String nombre) {
        return CACHE.computeIfAbsent(nombre, Voxel::cargar);
    }

    private static Cara[][] cargar(String nombre) {
        Cara[][] huesos = new Cara[8][0];
        Identifier id = Identifier.of("ascendancy", "voxel/" + nombre + ".bin");
        try (DataInputStream d = new DataInputStream(MinecraftClient.getInstance().getResourceManager().open(id))) {
            for (int h = 0; h < 8; h++) {
                huesos[h] = new Cara[d.readInt()];
                for (int i = 0; i < huesos[h].length; i++) {
                    int lado = d.readByte();
                    float[] x = new float[4], y = new float[4], z = new float[4], s = new float[4];
                    for (int k = 0; k < 4; k++) {
                        x[k] = d.readByte();
                        y[k] = d.readByte();
                        z[k] = d.readByte();
                        s[k] = d.readUnsignedByte() / 255f;
                    }
                    huesos[h][i] = new Cara(lado, x, y, z, s, d.readUnsignedByte(), d.readUnsignedByte(), d.readUnsignedByte());
                }
            }
        } catch (IOException error) {
            return new Cara[8][0];
        }
        return huesos;
    }
}
