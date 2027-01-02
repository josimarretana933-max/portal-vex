package dev.ascendancy.client;

import dev.ascendancy.Contenido;
import dev.ascendancy.VisionEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.List;

/** Caras, ojos y figuras que aparecen en el mundo, donde el jugador está mirando. */
public class Visiones {
    private static final List<VisionEntity> LISTA = new ArrayList<>();
    private static int esperaFigura = 60;
    private static int esperaCara = 20;
    private static int esperaOjos = 70;

    static void limpiar() {
        LISTA.forEach(VisionEntity::discard);
        LISTA.clear();
    }

    static void tick(MinecraftClient mc) {
        Random azar = mc.player.getRandom();
        int c = Estado.cordura;
        float f = Cordura.fuerza();
        LISTA.removeIf(v -> v.isRemoved() || v.getWorld() != mc.world);
        // Desaparecen si te acercas demasiado.
        for (VisionEntity v : LISTA) {
            if (v.getPos().distanceTo(mc.player.getEyePos()) < 1.8) {
                v.discard();
            }
        }
        if (c < 75 && --esperaFigura <= 0) {
            esperaFigura = Cordura.pausa(azar, 420);
            crear(mc, "sombra", 14 + azar.nextInt(10) - f * 6, 1.1f, 2.4f, 90);
        }
        if (c < 60 && --esperaCara <= 0) {
            esperaCara = Cordura.pausa(azar, 160);
            float tam = 1.1f + f * 1.6f;
            crear(mc, "cara" + azar.nextInt(3), 7 - f * 3 + azar.nextInt(4), tam * 0.8f, tam, 60 + (int) (f * 40));
        }
        if (c < 60 && --esperaOjos <= 0) {
            esperaOjos = Cordura.pausa(azar, 160);
            crear(mc, "ojos", 8 + azar.nextInt(8), 0.8f + f, (0.8f + f) * 0.4f, 70);
        }
    }

    private static void crear(MinecraftClient mc, String textura, float lejos, float ancho, float alto, int dura) {
        Random azar = mc.player.getRandom();
        Vec3d ojos = mc.player.getEyePos();
        // Hacia donde mira, un poco a un lado y sin irse al cielo ni al suelo.
        float inclinacion = MathHelper.clamp(mc.player.getPitch(), -30, 25);
        Vec3d hacia = Vec3d.fromPolar(inclinacion, mc.player.getYaw() + azar.nextInt(51) - 25);
        Vec3d destino = ojos.add(hacia.multiply(lejos));
        HitResult choque = mc.world.raycast(new RaycastContext(ojos, destino,
                RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
        if (choque.getType() != HitResult.Type.MISS) {
            // Hay una pared o una loma: aparece delante de ella.
            double libre = choque.getPos().distanceTo(ojos) - 0.7;
            if (libre < 2.2) {
                return;
            }
            destino = ojos.add(hacia.multiply(libre));
        }
        VisionEntity v = new VisionEntity(Contenido.VISION, mc.world);
        v.textura = textura;
        v.ancho = ancho;
        v.alto = alto;
        v.dura = dura;
        v.refreshPositionAndAngles(destino.x, destino.y, destino.z, 0, 0);
        mc.world.addEntity(v);
        LISTA.add(v);
    }
}
