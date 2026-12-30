package dev.portalvortex;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Camara de pelicula mientras se forma un portal. Se salta con Shift. */
public final class Cinematica {
    /** Ticks que sigue la camara despues de formado el portal. */
    private static final int EXTRA = 40;
    private static final float DISTANCIA_MAXIMA = 16f;

    private static boolean activa;
    private static boolean end;
    private static boolean ejeX;
    private static int edad;
    private static int duracion;
    private static Vec3d centro;
    private static double escala;
    private static double lado;
    private static double anguloInicial;
    private static Perspective anterior;

    public static boolean activa() {
        return activa;
    }

    static void iniciar(Vec3d c, double tam, boolean esEnd, boolean portalEjeX, int ticksPortal) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity j = mc.player;
        // age < 100: recien llegado a otra dimension, no interrumpir
        if (activa || j == null || j.age < 100 || mc.currentScreen != null
                || j.getPos().distanceTo(c) > DISTANCIA_MAXIMA) return;
        activa = true;
        centro = c;
        end = esEnd;
        ejeX = portalEjeX;
        edad = 0;
        duracion = ticksPortal + EXTRA;
        escala = Math.max(1.0, tam / 3.0);
        lado = (ejeX ? j.getZ() - c.z : j.getX() - c.x) >= 0 ? 1 : -1;
        anguloInicial = Math.atan2(j.getZ() - c.z, j.getX() - c.x);
        anterior = mc.options.getPerspective();
        mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
    }

    static void tick(MinecraftClient mc) {
        if (!activa) return;
        ClientPlayerEntity j = mc.player;
        if (j == null || ++edad >= duracion || mc.currentScreen != null
                || j.hurtTime > 0 || mc.options.sneakKey.isPressed()) terminar();
    }

    static void terminar() {
        if (!activa) return;
        activa = false;
        MinecraftClient.getInstance().options.setPerspective(anterior);
    }

    /** Punto de la curva de Catmull-Rom que pasa por los valores dados. */
    private static double curva(double[] v, double t) {
        int n = v.length - 1;
        int i = Math.min(n - 1, (int) (t * n));
        double u = t * n - i;
        double a = v[Math.max(0, i - 1)], b = v[i], c = v[i + 1], d = v[Math.min(n, i + 2)];
        return 0.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u
                + (3 * b - a - 3 * c + d) * u * u * u);
    }

    /** Devuelve {posicion de la camara, punto al que mira}. */
    public static Vec3d[] camara(float delta) {
        double t = MathHelper.clamp((edad + delta) / duracion, 0f, 1f);
        t = t * t * (3 - 2 * t);
        Vec3d pos, mira, origen;
        if (end) {
            double a = anguloInicial + Math.toRadians(220) * t;
            double dist = curva(new double[]{4.5, 3.5, 3.8, 5.0}, t);
            double alto = curva(new double[]{1.4, 2.0, 2.8, 3.6}, t);
            pos = centro.add(Math.cos(a) * dist, alto, Math.sin(a) * dist);
            mira = centro.add(0, 0.2, 0);
            origen = centro.add(0, 1.5, 0);
        } else {
            double a = Math.toRadians(curva(new double[]{-55, -25, 30, 0}, t));
            double dist = curva(new double[]{3.5, 4.2, 5.5, 8.0}, t) * escala;
            double alto = curva(new double[]{-1.0, -0.4, 0.6, 1.2}, t) * escala;
            double frente = Math.cos(a) * dist * lado, costado = Math.sin(a) * dist;
            pos = ejeX ? centro.add(costado, alto, frente) : centro.add(frente, alto, costado);
            mira = centro;
            origen = ejeX ? centro.add(0, 0, 0.7 * lado) : centro.add(0.7 * lado, 0, 0);
        }
        // Que la camara no atraviese paredes
        MinecraftClient mc = MinecraftClient.getInstance();
        HitResult golpe = mc.world.raycast(new RaycastContext(origen, pos,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (golpe.getType() != HitResult.Type.MISS) {
            pos = golpe.getPos().add(origen.subtract(golpe.getPos()).normalize().multiply(0.3));
        }
        return new Vec3d[]{pos, mira};
    }

    /** Barras negras y titulo. */
    public static void dibujar(DrawContext ctx, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float t = edad + delta;
        int ancho = ctx.getScaledWindowWidth(), alto = ctx.getScaledWindowHeight();
        float entra = MathHelper.clamp(Math.min(t / 10f, (duracion - t) / 10f), 0f, 1f);
        int barra = (int) (alto * 0.12f * entra);
        ctx.fill(0, 0, ancho, barra, 0xFF000000);
        ctx.fill(0, alto - barra, ancho, alto, 0xFF000000);

        float alfa = MathHelper.clamp(Math.min((t - (duracion - EXTRA - 10)) / 12f, (duracion - t) / 10f), 0f, 1f);
        int a = (int) (alfa * 255);
        if (a > 8) {
            Text titulo = Text.literal(end ? "EL END" : "EL NETHER");
            int color = (a << 24) | (end ? 0x9CFFD0 : 0xE9A8FF);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(ancho / 2f, alto * 0.72f, 0);
            ctx.getMatrices().scale(2.5f, 2.5f, 1f);
            ctx.drawCenteredTextWithShadow(mc.textRenderer, titulo, 0, 0, color);
            ctx.getMatrices().pop();
        }
    }
}
