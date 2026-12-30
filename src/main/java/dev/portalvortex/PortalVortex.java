package dev.portalvortex;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.NetherPortalBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.*;

public class PortalVortex implements ClientModInitializer {
    /** Duracion de la formacion en ticks (20 = 1 segundo). */
    private static final int DURACION = 60;
    /** Ticks en que el remolino se desvanece sobre el portal ya formado. */
    private static final int DESVANECER = 10;
    private static final int DURACION_END = 70;
    private static final Identifier TEXTURA_END = Identifier.of("portalvortex", "textures/effect/end.png");
    private static final Identifier CHISPA = Identifier.of("portalvortex", "textures/effect/spark.png");
    private static final Identifier TEXTURA = Identifier.of("portalvortex", "textures/effect/vortex.png");

    private static final Map<BlockPos, BlockState> PENDIENTES = new LinkedHashMap<>();
    private static final List<Remolino> REMOLINOS = new ArrayList<>();
    private static ClientWorld mundo;

    private static class Remolino {
        final Map<BlockPos, BlockState> bloques = new HashMap<>();
        int edad;
        int minX, minY, minZ, maxX, maxY, maxZ;
        boolean ejeX;
        boolean end;
        final List<BlockPos> marcos = new ArrayList<>();
        int duracion() { return end ? DURACION_END : DURACION; }
    }

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(PortalVortex::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(PortalVortex::dibujar);
    }

    /** Devuelve true si el cambio de bloque debe retrasarse. */
    public static boolean interceptar(ClientWorld world, BlockPos pos, BlockState nuevo) {
        revisarMundo(world);
        BlockPos p = pos.toImmutable();
        if (nuevo.isOf(Blocks.NETHER_PORTAL) || nuevo.isOf(Blocks.END_PORTAL)) {
            if (world.getBlockState(p).isOf(nuevo.getBlock())) return false;
            for (Remolino r : REMOLINOS) {
                if (r.edad < r.duracion() && r.bloques.containsKey(p)) {
                    r.bloques.put(p, nuevo);
                    return true;
                }
            }
            PENDIENTES.put(p, nuevo);
            return true;
        }
        // El portal se rompio antes de terminar la animacion
        PENDIENTES.remove(p);
        for (Remolino r : REMOLINOS) if (r.edad < r.duracion()) r.bloques.remove(p);
        return false;
    }

    private static void revisarMundo(ClientWorld world) {
        if (world != mundo) {
            mundo = world;
            Cinematica.terminar();
            PENDIENTES.clear();
            REMOLINOS.clear();
        }
    }

    private static void tick(MinecraftClient client) {
        if (client.world == null) {
            revisarMundo(null);
            return;
        }
        revisarMundo(client.world);
        if (client.isPaused()) return;
        Cinematica.tick(client);
        agrupar(client.world);

        Iterator<Remolino> it = REMOLINOS.iterator();
        while (it.hasNext()) {
            Remolino r = it.next();
            r.edad++;
            if (r.edad < r.duracion()) {
                if (r.bloques.isEmpty()) it.remove();
                else if (!r.end) particulas(client.world, r);
                else if (r.edad == 48) destello(client.world, r);
            } else if (r.edad == r.duracion()) {
                // 2 = actualizar cliente, 16 = sin avisar a los vecinos
                r.bloques.forEach((p, s) -> client.world.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
            } else if (r.edad > r.duracion() + DESVANECER) {
                it.remove();
            }
        }
    }

    /** Junta los bloques de portal vecinos en un solo remolino. */
    private static void agrupar(ClientWorld world) {
        while (!PENDIENTES.isEmpty()) {
            Remolino r = new Remolino();
            Deque<BlockPos> cola = new ArrayDeque<>();
            cola.add(PENDIENTES.keySet().iterator().next());
            while (!cola.isEmpty()) {
                BlockPos p = cola.poll();
                BlockState s = PENDIENTES.remove(p);
                if (s == null) continue;
                r.bloques.put(p, s);
                for (Direction d : Direction.values()) cola.add(p.offset(d));
            }
            r.minX = r.minY = r.minZ = Integer.MAX_VALUE;
            r.maxX = r.maxY = r.maxZ = Integer.MIN_VALUE;
            for (BlockPos p : r.bloques.keySet()) {
                r.minX = Math.min(r.minX, p.getX()); r.maxX = Math.max(r.maxX, p.getX());
                r.minY = Math.min(r.minY, p.getY()); r.maxY = Math.max(r.maxY, p.getY());
                r.minZ = Math.min(r.minZ, p.getZ()); r.maxZ = Math.max(r.maxZ, p.getZ());
                if (world.getBlockState(p).getBlock() instanceof AbstractFireBlock) {
                    world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
            }
            r.end = r.bloques.values().iterator().next().isOf(Blocks.END_PORTAL);
            if (r.end) {
                for (BlockPos p : BlockPos.iterate(r.minX - 1, r.minY, r.minZ - 1, r.maxX + 1, r.minY, r.maxZ + 1)) {
                    if (world.getBlockState(p).isOf(Blocks.END_PORTAL_FRAME)) r.marcos.add(p.toImmutable());
                }
                // Sin marcos (p. ej. el portal de salida del dragon) no hay animacion
                if (r.marcos.isEmpty()) {
                    r.bloques.forEach((p, s) -> world.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
                    continue;
                }
                REMOLINOS.add(r);
                Cinematica.iniciar(new Vec3d((r.minX + r.maxX + 1) / 2.0, r.minY + 0.75, (r.minZ + r.maxZ + 1) / 2.0),
                        3, true, false, DURACION_END);
                continue; // el juego ya reproduce el sonido del portal del End
            }
            r.ejeX = r.bloques.values().iterator().next().get(NetherPortalBlock.AXIS) == Direction.Axis.X;
            REMOLINOS.add(r);
            Cinematica.iniciar(new Vec3d((r.minX + r.maxX + 1) / 2.0, (r.minY + r.maxY + 1) / 2.0,
                            (r.minZ + r.maxZ + 1) / 2.0),
                    Math.max(r.maxY - r.minY, r.ejeX ? r.maxX - r.minX : r.maxZ - r.minZ) + 1,
                    false, r.ejeX, DURACION);
            world.playSound((r.minX + r.maxX + 1) / 2.0, (r.minY + r.maxY + 1) / 2.0, (r.minZ + r.maxZ + 1) / 2.0,
                    SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, 0.5f, 1.4f, false);
        }
    }

    private static void particulas(ClientWorld world, Remolino r) {
        int cantidad = 1 + r.edad / 12;
        double cx = (r.minX + r.maxX + 1) / 2.0, cy = (r.minY + r.maxY + 1) / 2.0, cz = (r.minZ + r.maxZ + 1) / 2.0;
        for (int i = 0; i < cantidad; i++) {
            world.addParticle(ParticleTypes.PORTAL, cx, cy - 0.5, cz,
                    (world.random.nextDouble() - 0.5) * 2, (world.random.nextDouble() - 0.5) * 3,
                    (world.random.nextDouble() - 0.5) * 2);
        }
    }

    private static void destello(ClientWorld world, Remolino r) {
        double cx = (r.minX + r.maxX + 1) / 2.0, cz = (r.minZ + r.maxZ + 1) / 2.0;
        for (int i = 0; i < 50; i++) {
            world.addParticle(ParticleTypes.END_ROD, cx, r.minY + 0.9, cz,
                    world.random.nextGaussian() * 0.08, world.random.nextDouble() * 0.15,
                    world.random.nextGaussian() * 0.08);
        }
    }

    private static void dibujarEnd(WorldRenderContext ctx, Matrix4f m, Remolino r, float t) {
        float alfa = t <= DURACION_END ? 1f : Math.max(0f, 1f - (t - DURACION_END) / DESVANECER);
        float cx = (r.minX + r.maxX + 1) / 2f, cz = (r.minZ + r.maxZ + 1) / 2f, y = r.minY + 0.76f;

        // El portal se abre girando desde el centro
        float p = Math.max(0f, Math.min(1f, (t - 22f) / (DURACION_END - 22f)));
        if (p > 0f) {
            VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(TEXTURA_END));
            int c = Math.min(63, (int) (p * 63));
            float u0 = (c % 8) / 8f, v0 = (c / 8) / 8f;
            quad(vc, m, alfa, r.minX, y, r.maxZ + 1, r.maxX + 1, y, r.maxZ + 1,
                    r.maxX + 1, y, r.minZ, r.minX, y, r.minZ, u0, v0, u0 + 1 / 8f, v0 + 1 / 8f);
        }

        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(CHISPA));
        Vector3f der = new Vector3f(1, 0, 0).rotate(ctx.camera().getRotation());
        Vector3f arr = new Vector3f(0, 1, 0).rotate(ctx.camera().getRotation());

        // Chorros de chispas en arco desde cada ojo hacia el centro
        float chorro = t < 52f ? 1f : Math.max(0f, 1f - (t - 52f) / 14f);
        float punta = Math.min(1f, t / 24f);
        int n = 28;
        if (chorro > 0f) {
            for (int k = 0; k < r.marcos.size(); k++) {
                BlockPos f = r.marcos.get(k);
                float x0 = f.getX() + 0.5f, y0 = f.getY() + 0.9f, z0 = f.getZ() + 0.5f;
                float x1 = (x0 + cx) / 2f, y1 = y0 + 1.4f, z1 = (z0 + cz) / 2f;
                for (int i = 0; i < n; i++) {
                    float u = ((i / (float) n + t * 0.025f) % 1f) * punta;
                    float a = (1 - u) * (1 - u), b = 2 * (1 - u) * u, d = u * u;
                    float ruido = 0.07f * MathHelper.sin(i * 12.9f + k * 4.1f + t * 0.4f);
                    float tam = 0.05f + 0.06f * Math.abs(MathHelper.sin(i * 7.7f + k));
                    chispa(vc, m, der, arr, a * x0 + b * x1 + d * cx + ruido, a * y0 + b * y1 + d * (y + 0.15f) + ruido,
                            a * z0 + b * z1 + d * cz - ruido, tam, chorro);
                }
                chispa(vc, m, der, arr, x0, y0, z0, 0.28f, chorro);
            }
        }

        // Bola de luz central que crece y estalla
        float brillo = t < 48f ? t / 48f : Math.max(0f, 1f - (t - 48f) / 16f);
        if (brillo > 0f) {
            float tam = t < 48f ? 0.2f + 0.7f * brillo : 0.9f + (t - 48f) * 0.08f;
            chispa(vc, m, der, arr, cx, y + 0.25f, cz, tam, brillo);
        }
    }

    private static void chispa(VertexConsumer vc, Matrix4f m, Vector3f d, Vector3f u,
                               float x, float y, float z, float s, float a) {
        quad(vc, m, a,
                x - (d.x + u.x) * s, y - (d.y + u.y) * s, z - (d.z + u.z) * s,
                x + (d.x - u.x) * s, y + (d.y - u.y) * s, z + (d.z - u.z) * s,
                x + (d.x + u.x) * s, y + (d.y + u.y) * s, z + (d.z + u.z) * s,
                x - (d.x - u.x) * s, y - (d.y - u.y) * s, z - (d.z - u.z) * s,
                0f, 0f, 1f, 1f);
    }

    private static void dibujar(WorldRenderContext ctx) {
        if (REMOLINOS.isEmpty() || ctx.consumers() == null || ctx.matrixStack() == null) return;
        float delta = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        MatrixStack ms = ctx.matrixStack();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        for (Remolino r : REMOLINOS) {
            float t = r.edad + delta;
            if (r.end) {
                dibujarEnd(ctx, m, r, t);
                continue;
            }
            VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(TEXTURA));
            float p = Math.min(1f, t / DURACION);
            float alfa = t <= DURACION ? 1f : Math.max(0f, 1f - (t - DURACION) / DESVANECER);
            int cuadro = Math.min(63, (int) (p * 63));
            float u0 = (cuadro % 8) / 8f, v0 = (cuadro / 8) / 8f, u1 = u0 + 1 / 8f, v1 = v0 + 1 / 8f;
            // Las dos caras del portal, apenas por fuera para que no parpadeen
            for (float cara : new float[]{0.37f, 0.63f}) {
                if (r.ejeX) {
                    float z = r.minZ + cara;
                    quad(vc, m, alfa, r.minX, r.minY, z, r.maxX + 1, r.minY, z,
                            r.maxX + 1, r.maxY + 1, z, r.minX, r.maxY + 1, z, u0, v0, u1, v1);
                } else {
                    float x = r.minX + cara;
                    quad(vc, m, alfa, x, r.minY, r.minZ, x, r.minY, r.maxZ + 1,
                            x, r.maxY + 1, r.maxZ + 1, x, r.maxY + 1, r.minZ, u0, v0, u1, v1);
                }
            }
        }
        ms.pop();
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float a,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float u0, float v0, float u1, float v1) {
        vertice(vc, m, x1, y1, z1, u0, v1, a);
        vertice(vc, m, x2, y2, z2, u1, v1, a);
        vertice(vc, m, x3, y3, z3, u1, v0, a);
        vertice(vc, m, x4, y4, z4, u0, v0, a);
    }

    private static void vertice(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v, float a) {
        vc.vertex(m, x, y, z).color(1f, 1f, 1f, a).texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV).light(0xF000F0).normal(0f, 1f, 0f);
    }
}
