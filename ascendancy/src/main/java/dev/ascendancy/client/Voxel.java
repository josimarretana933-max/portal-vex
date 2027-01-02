package dev.ascendancy.client;

import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ShieldItem;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

/** Relieve voxel (barba, pelo, pieles, ropa, escudo) en cubitos de medio píxel. */
public class Voxel<T extends LivingEntity, M extends BipedEntityModel<T>> extends FeatureRenderer<T, M> {
    private static final Identifier PALETA = Identifier.of("ascendancy", "textures/npc/voxels.png");
    private static final int CABEZA = 0, TORSO = 1, BRAZO_D = 2, BRAZO_I = 3, PIERNA_D = 4, PIERNA_I = 5, ESCUDO = 6;
    private static final int BARBA = 0, CAFE = 1, OSCURO = 2, CREMA = 5, HUESO = 6, CELESTE = 7, AZUL = 8, METAL = 9,
            ACERO = 10, ORO = 11, VERDE = 12, MORADO = 13, ROJO = 14, BLANCO = 15, NEGRO = 16, CUERO = 17, NARANJA = 18,
            MARINO = 19, TRIGO = 20, MADERA = 21, MUSGO = 23, CARMIN = 25, BOSQUE = 26, TIERRA = 27;
    private static final Map<String, ModelPart[]> CACHE = new HashMap<>();

    private final Function<T, String> quien;

    public Voxel(FeatureRendererContext<T, M> contexto, Function<T, String> quien) {
        super(contexto);
        this.quien = quien;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider buffers, int luz, T e, float a, float b, float delta,
                       float edad, float yaw, float pitch) {
        if (e.isInvisible()) {
            return;
        }
        ModelPart[] partes = CACHE.computeIfAbsent(quien.apply(e), Voxel::crear);
        M m = getContextModel();
        ModelPart[] huesos = {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.leftArm};
        VertexConsumer v = buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(PALETA));
        for (int i = 0; i < huesos.length; i++) {
            if (partes[i] == null || i == ESCUDO && (e.getOffHandStack().getItem() instanceof ShieldItem)) {
                continue;
            }
            matrices.push();
            huesos[i].rotate(matrices);
            matrices.scale(0.5f, 0.5f, 0.5f);
            partes[i].render(matrices, v, luz, OverlayTexture.DEFAULT_UV);
            matrices.pop();
        }
    }

    /** Junta cubos por hueso; las medidas van en medios píxeles. */
    private static class Obra {
        final ModelPartBuilder[] huesos = new ModelPartBuilder[7];
        final Random azar;

        Obra(long semilla) {
            azar = new Random(semilla);
        }

        void cubo(int hueso, float x, float y, float z, int w, int h, int d, int color) {
            if (huesos[hueso] == null) {
                huesos[hueso] = ModelPartBuilder.create();
            }
            huesos[hueso].uv(color % 8 * 64, color / 8 * 64).cuboid(x, y, z, w, h, d, Dilation.NONE);
        }

        /** Rellena una zona con cubitos de fondo desigual. */
        void pelusa(int hueso, int x, int y, int z, int w, int h, int d, int color) {
            for (int i = x; i < x + w; i += 2) {
                for (int j = y; j < y + h; j += 2) {
                    for (int k = z; k < z + d; k += 2) {
                        float s = azar.nextFloat() * 0.9f;
                        cubo(hueso, i - s / 2, j + (azar.nextFloat() - 0.5f), k - s / 2, 2, 2 + azar.nextInt(2), 2, color);
                    }
                }
            }
        }
    }

    private static ModelPart[] crear(String quien) {
        Obra o = new Obra(quien.hashCode());
        switch (quien) {
            case "aventurero" -> {
                pelo(o, CAFE, false);
                barba(o, BARBA);
                pieles(o, CREMA);
                tunica(o, CELESTE, CUERO);
                botas(o, CAFE);
                brazales(o, OSCURO);
                escudo(o);
            }
            case "guerrera" -> {
                pelo(o, NARANJA, true);
                hombreras(o, METAL);
                pieles(o, HUESO);
                tunica(o, ROJO, MADERA);
                botas(o, ACERO);
                brazales(o, METAL);
            }
            case "erudito" -> {
                pelo(o, NEGRO, false);
                lentes(o);
                tunica(o, MARINO, ORO);
                o.cubo(TORSO, -9, 0, 4, 18, 30, 2, MARINO);
                o.cubo(TORSO, 7, 16, -6, 4, 8, 4, CUERO);
                botas(o, NEGRO);
            }
            case "temple_keeper" -> {
                pelo(o, BLANCO, true);
                barba(o, BLANCO);
                o.pelusa(CABEZA, -6, 2, -11, 12, 6, 2, BLANCO);
                tunica(o, CREMA, ORO);
                capucha(o, HUESO);
            }
            case "king" -> {
                pelo(o, CUERO, false);
                barba(o, CUERO);
                corona(o);
                pieles(o, BLANCO);
                tunica(o, CARMIN, ORO);
                o.cubo(TORSO, -10, 1, 4, 20, 34, 2, CARMIN);
                botas(o, NEGRO);
            }
            case "witch" -> {
                pelo(o, NEGRO, true);
                sombrero(o, MORADO);
                tunica(o, MUSGO, ROJO);
                o.cubo(TORSO, -9, 1, 4, 18, 32, 2, BOSQUE);
            }
            case "blacksmith" -> {
                barba(o, NEGRO);
                o.cubo(TORSO, -6, 8, -6, 12, 24, 2, OSCURO);
                brazales(o, MADERA);
                botas(o, NEGRO);
            }
            case "guard" -> {
                yelmo(o);
                hombreras(o, ACERO);
                tunica(o, MARINO, NEGRO);
                botas(o, ACERO);
                brazales(o, METAL);
                escudo(o);
            }
            case "merchant" -> {
                barba(o, MADERA);
                sombrero(o, VERDE);
                tunica(o, TRIGO, ORO);
                o.cubo(TORSO, -7, 2, 4, 14, 16, 8, CUERO);
                botas(o, MADERA);
            }
            case "innkeeper" -> {
                pelo(o, CUERO, true);
                tunica(o, ROJO, CAFE);
                o.cubo(TORSO, -6, 14, -7, 12, 18, 2, CREMA);
            }
            default -> {
                pelo(o, ORO, false);
                o.cubo(CABEZA, -13, -17, -13, 26, 2, 4, TRIGO);
                o.cubo(CABEZA, -13, -17, 9, 26, 2, 4, TRIGO);
                o.cubo(CABEZA, -13, -17, -9, 4, 2, 18, TRIGO);
                o.cubo(CABEZA, 9, -17, -9, 4, 2, 18, TRIGO);
                o.cubo(CABEZA, -9, -21, -9, 18, 5, 14, TRIGO);
                tunica(o, VERDE, MADERA);
                botas(o, TIERRA);
            }
        }
        ModelData datos = new ModelData();
        ModelPart[] partes = new ModelPart[7];
        for (int i = 0; i < 7; i++) {
            if (o.huesos[i] != null) {
                datos.getRoot().addChild("h" + i, o.huesos[i], ModelTransform.NONE);
            }
        }
        ModelPart raiz = TexturedModelData.of(datos, 512, 512).createModel();
        for (int i = 0; i < 7; i++) {
            if (o.huesos[i] != null) {
                partes[i] = raiz.getChild("h" + i);
            }
        }
        return partes;
    }

    private static void pelo(Obra o, int c, boolean largo) {
        o.pelusa(CABEZA, -8, -18, -9, 16, 3, 18, c);
        o.pelusa(CABEZA, -9, -16, -2, 2, largo ? 18 : 10, 10, c);
        o.pelusa(CABEZA, 7, -16, -2, 2, largo ? 18 : 10, 10, c);
        o.pelusa(CABEZA, -8, -16, 7, 16, largo ? 22 : 12, 2, c);
    }

    private static void barba(Obra o, int c) {
        o.pelusa(CABEZA, -8, -5, -10, 16, 6, 2, c);
        o.pelusa(CABEZA, -6, 1, -10, 12, 2, 2, c);
        o.pelusa(CABEZA, -9, -8, -8, 2, 8, 4, c);
        o.pelusa(CABEZA, 7, -8, -8, 2, 8, 4, c);
        o.cubo(CABEZA, -4, -5, -11, 8, 2, 2, c);
        o.cubo(CABEZA, -1, -7, -10, 2, 2, 2, 4);
    }

    private static void pieles(Obra o, int c) {
        o.pelusa(TORSO, -10, -1, -6, 20, 5, 2, c);
        o.pelusa(TORSO, -10, -1, 4, 20, 7, 2, c);
        o.pelusa(BRAZO_D, -8, -6, -5, 10, 6, 10, c);
        o.pelusa(BRAZO_I, -2, -6, -5, 10, 6, 10, c);
    }

    private static void tunica(Obra o, int c, int cinto) {
        o.cubo(TORSO, -9, 16, -5, 18, 3, 10, cinto);
        o.cubo(TORSO, -2, 16, -6, 4, 3, 1, ORO);
        // Faldón en tiras desiguales.
        for (int x = -9; x < 9; x += 3) {
            o.cubo(TORSO, x, 19, -5, 3, 9 + o.azar.nextInt(6), 1, c);
            o.cubo(TORSO, x, 19, 4, 3, 9 + o.azar.nextInt(6), 1, c);
        }
        for (int i = 0; i < 16; i++) {
            o.cubo(TORSO, -7 + i * 0.75f, 2 + i, -5, 3, 2, 1, cinto);
        }
    }

    private static void botas(Obra o, int c) {
        for (int h : new int[]{PIERNA_D, PIERNA_I}) {
            o.cubo(h, -5, 16, -5, 10, 8, 10, c);
            o.cubo(h, -5, 22, -7, 10, 2, 2, c);
            o.cubo(h, -5, 15, -5, 10, 2, 10, CUERO);
        }
    }

    private static void brazales(Obra o, int c) {
        o.cubo(BRAZO_D, -7, 10, -5, 10, 7, 10, c);
        o.cubo(BRAZO_I, -3, 10, -5, 10, 7, 10, c);
    }

    private static void hombreras(Obra o, int c) {
        o.cubo(BRAZO_D, -8, -6, -5, 11, 6, 10, c);
        o.cubo(BRAZO_I, -3, -6, -5, 11, 6, 10, c);
        o.cubo(TORSO, -7, 3, -5, 14, 10, 1, c);
    }

    private static void escudo(Obra o) {
        int[] anchos = {8, 12, 16, 18, 18, 18, 18, 16, 12, 8};
        for (int i = 0; i < anchos.length; i++) {
            int z = -anchos[i] / 2;
            o.cubo(ESCUDO, 7, -4 + i * 3, z, 2, 3, anchos[i], MADERA);
            o.cubo(ESCUDO, 7.5f, -4 + i * 3, z - 1, 2, 3, 2, ACERO);
            o.cubo(ESCUDO, 7.5f, -4 + i * 3, z + anchos[i] - 1, 2, 3, 2, ACERO);
        }
        o.pelusa(ESCUDO, 9, 2, -5, 1, 16, 10, CUERO);
        o.cubo(ESCUDO, 10, 7, -2, 2, 5, 5, METAL);
    }

    private static void corona(Obra o) {
        o.cubo(CABEZA, -9, -21, -9, 18, 3, 2, ORO);
        o.cubo(CABEZA, -9, -21, 7, 18, 3, 2, ORO);
        o.cubo(CABEZA, -9, -21, -7, 2, 3, 14, ORO);
        o.cubo(CABEZA, 7, -21, -7, 2, 3, 14, ORO);
        for (int x = -9; x < 9; x += 4) {
            o.cubo(CABEZA, x, -25, -9, 2, 4, 2, ORO);
        }
        o.cubo(CABEZA, -1, -21, -10, 2, 2, 1, ROJO);
    }

    private static void sombrero(Obra o, int c) {
        o.cubo(CABEZA, -12, -18, -12, 24, 2, 7, c);
        o.cubo(CABEZA, -12, -18, 5, 24, 2, 7, c);
        o.cubo(CABEZA, -12, -18, -5, 7, 2, 10, c);
        o.cubo(CABEZA, 5, -18, -5, 7, 2, 10, c);
        for (int i = 0; i < 5; i++) {
            int lado = 14 - i * 3;
            o.cubo(CABEZA, -lado / 2f + i * 0.6f, -22 - i * 4, -lado / 2f + i, lado, 4, lado, c);
        }
    }

    private static void capucha(Obra o, int c) {
        o.cubo(CABEZA, -10, -19, -8, 20, 2, 18, c);
        o.cubo(CABEZA, -11, -17, -6, 2, 18, 16, c);
        o.cubo(CABEZA, 9, -17, -6, 2, 18, 16, c);
        o.cubo(CABEZA, -9, -17, 9, 18, 18, 2, c);
    }

    private static void yelmo(Obra o) {
        o.cubo(CABEZA, -9, -19, -9, 18, 7, 18, METAL);
        o.cubo(CABEZA, -1, -12, -10, 2, 7, 1, METAL);
        o.cubo(CABEZA, -9, -12, -5, 1, 11, 14, ACERO);
        o.cubo(CABEZA, 8, -12, -5, 1, 11, 14, ACERO);
        o.pelusa(CABEZA, -1, -24, -6, 2, 5, 12, ROJO);
    }

    private static void lentes(Obra o) {
        for (int x : new int[]{-7, 1}) {
            o.cubo(CABEZA, x, -10, -9, 6, 1, 1, ORO);
            o.cubo(CABEZA, x, -5, -9, 6, 1, 1, ORO);
            o.cubo(CABEZA, x, -9, -9, 1, 4, 1, ORO);
            o.cubo(CABEZA, x + 5, -9, -9, 1, 4, 1, ORO);
        }
        o.cubo(CABEZA, -1, -8, -9, 2, 1, 1, ORO);
    }
}
