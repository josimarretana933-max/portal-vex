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
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.*;

public class PortalVortex implements ClientModInitializer {
    /** Duracion de la formacion en ticks (20 = 1 segundo). */
    private static final int DURACION = 60;
    /** Ticks en que el remolino se desvanece sobre el portal ya formado. */
    private static final int DESVANECER = 10;
    private static final Identifier TEXTURA = Identifier.of("portalvortex", "textures/effect/vortex.png");

    private static final Map<BlockPos, BlockState> PENDIENTES = new LinkedHashMap<>();
    private static final List<Remolino> REMOLINOS = new ArrayList<>();
    private static ClientWorld mundo;

    private static class Remolino {
        final Map<BlockPos, BlockState> bloques = new HashMap<>();
        int edad;
        int minX, minY, minZ, maxX, maxY, maxZ;
        boolean ejeX;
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
        if (nuevo.isOf(Blocks.NETHER_PORTAL)) {
            if (world.getBlockState(p).isOf(Blocks.NETHER_PORTAL)) return false;
            for (Remolino r : REMOLINOS) {
                if (r.edad < DURACION && r.bloques.containsKey(p)) {
                    r.bloques.put(p, nuevo);
                    return true;
                }
            }
            PENDIENTES.put(p, nuevo);
            return true;
        }
        // El portal se rompio antes de terminar la animacion
        PENDIENTES.remove(p);
        for (Remolino r : REMOLINOS) if (r.edad < DURACION) r.bloques.remove(p);
        return false;
    }

    private static void revisarMundo(ClientWorld world) {
        if (world != mundo) {
            mundo = world;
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
        agrupar(client.world);

        Iterator<Remolino> it = REMOLINOS.iterator();
        while (it.hasNext()) {
            Remolino r = it.next();
            r.edad++;
            if (r.edad < DURACION) {
                if (r.bloques.isEmpty()) it.remove();
                else particulas(client.world, r);
            } else if (r.edad == DURACION) {
                // 2 = actualizar cliente, 16 = sin avisar a los vecinos
                r.bloques.forEach((p, s) -> client.world.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
            } else if (r.edad > DURACION + DESVANECER) {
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
            r.ejeX = r.bloques.values().iterator().next().get(NetherPortalBlock.AXIS) == Direction.Axis.X;
            REMOLINOS.add(r);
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

    private static void dibujar(WorldRenderContext ctx) {
        if (REMOLINOS.isEmpty() || ctx.consumers() == null || ctx.matrixStack() == null) return;
        float delta = ctx.tickCounter().getTickDelta(false);
        Vec3d cam = ctx.camera().getPos();
        VertexConsumer vc = ctx.consumers().getBuffer(RenderLayer.getEntityTranslucentEmissive(TEXTURA));
        MatrixStack ms = ctx.matrixStack();
        ms.push();
        ms.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = ms.peek().getPositionMatrix();
        for (Remolino r : REMOLINOS) {
            float t = r.edad + delta;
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
