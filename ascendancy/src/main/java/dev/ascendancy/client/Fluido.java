package dev.ascendancy.client;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

import java.util.Map;
import java.util.WeakHashMap;

/** Pasa de una pose a otra poco a poco en vez de saltar. */
public class Fluido {
    private static class E {
        float correr, agua;
        long antes = System.nanoTime();
    }

    private static final Map<LivingEntity, E> DATOS = new WeakHashMap<>();

    private static E de(LivingEntity e, float vel) {
        E d = DATOS.computeIfAbsent(e, x -> new E());
        long ahora = System.nanoTime();
        float k = 1 - (float) Math.exp(-(ahora - d.antes) / 1.6e8);
        d.antes = ahora;
        float correr = suave(MathHelper.clamp((vel - 0.45f) * 2, 0, 1));
        float agua = e.isTouchingWater() && !e.isOnGround() ? 1 : 0;
        d.correr += (correr - d.correr) * k;
        d.agua += (agua - d.agua) * k;
        return d;
    }

    public static float correr(LivingEntity e, float vel) {
        return de(e, vel).correr;
    }

    public static float agua(LivingEntity e, float vel) {
        return de(e, vel).agua;
    }

    public static float suave(float x) {
        x = MathHelper.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }
}
