package dev.anillosmundo;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;

/**
 * Anillo vertical roto sobre una isla de ruinas. Coordenadas locales:
 * u = a lo ancho del anillo, v = a traves de el (el camino), y = altura.
 */
public class AnilloPieza extends StructurePiece {
    private static final int MAR = 63;
    private final int cx, cz, estilo, semilla;
    private final boolean profundo, ejeX;

    public AnilloPieza(BlockPos c, int estilo, boolean profundo, boolean ejeX, int semilla) {
        super(AnillosMundo.PIEZA, 0, caja(c.getX(), c.getZ(), profundo));
        this.cx = c.getX();
        this.cz = c.getZ();
        this.estilo = estilo;
        this.profundo = profundo;
        this.ejeX = ejeX;
        this.semilla = semilla;
    }

    public AnilloPieza(StructureContext ctx, NbtCompound n) {
        super(AnillosMundo.PIEZA, n);
        cx = n.getInt("cx");
        cz = n.getInt("cz");
        estilo = n.getInt("estilo");
        semilla = n.getInt("semilla");
        profundo = n.getBoolean("profundo");
        ejeX = n.getBoolean("ejeX");
    }

    private static BlockBox caja(int x, int z, boolean profundo) {
        int r = (profundo ? 36 : 30) + 3;
        return new BlockBox(x - r, 20, z - r, x + r, MAR + 2 * r, z + r);
    }

    @Override
    protected void writeNbt(StructureContext ctx, NbtCompound n) {
        n.putInt("cx", cx);
        n.putInt("cz", cz);
        n.putInt("estilo", estilo);
        n.putInt("semilla", semilla);
        n.putBoolean("profundo", profundo);
        n.putBoolean("ejeX", ejeX);
    }

    private int radio() {
        return profundo ? 36 : 30;
    }

    /** Numero 0..1 fijo para cada posicion (igual en todos los chunks). */
    private double azar(int a, int b, int c, int sal) {
        long h = semilla * 31L + a * 341873128712L + b * 132897987541L + c * 42317861L + sal * 7919L;
        h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
        h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return ((h ^ (h >>> 33)) >>> 11) * 0x1.0p-53;
    }

    private int centroY() {
        return MAR + radio() - 7;
    }

    private boolean enAnillo(int u, int y) {
        int r = radio();
        int dy = y - centroY();
        double d = Math.sqrt(u * u + dy * dy);
        if (d > r + 0.3 || d < r - 7.3) return false;
        double ang = Math.toDegrees(Math.atan2(dy, u));
        double borde = azar((int) d / 2, 0, 0, 1) * 9;
        if (ang > 74 + borde && ang < 104 + borde) return false;                 // abertura de arriba
        double lado = (semilla & 1) == 0 ? 165 : 15;
        if (Math.abs(ang - lado) < 9 && d > r - 2 - azar((int) ang / 3, 0, 0, 2) * 4) return false; // mordida
        if (profundo && d > r - 2 && azar(u / 2, y / 2, 0, 3) < 0.18) return false;
        return true;
    }

    private BlockState paleta(int u, int y, int v) {
        double a = azar(u, y, v, 4);
        Block b = switch (estilo) {
            case 1 -> a < 0.55 ? Blocks.SANDSTONE : a < 0.8 ? Blocks.SMOOTH_SANDSTONE : a < 0.93 ? Blocks.CUT_SANDSTONE : Blocks.CHISELED_SANDSTONE;
            case 2 -> a < 0.5 ? Blocks.PRISMARINE_BRICKS : a < 0.8 ? Blocks.PRISMARINE : a < 0.975 ? Blocks.DARK_PRISMARINE : Blocks.SEA_LANTERN;
            case 3 -> a < 0.45 ? Blocks.STONE : a < 0.7 ? Blocks.ANDESITE : a < 0.9 ? Blocks.POLISHED_ANDESITE : Blocks.COBBLESTONE;
            case 4 -> a < 0.65 ? Blocks.PACKED_ICE : a < 0.85 ? Blocks.BLUE_ICE : Blocks.SNOW_BLOCK;
            default -> a < 0.45 ? Blocks.STONE_BRICKS : a < 0.7 ? Blocks.MOSSY_STONE_BRICKS : a < 0.85 ? Blocks.MOSSY_COBBLESTONE : Blocks.CRACKED_STONE_BRICKS;
        };
        // corales vivos solo bajo el agua
        if (estilo == 1 && y < MAR - 1 && a > 0.7) {
            b = a > 0.9 ? Blocks.FIRE_CORAL_BLOCK : a > 0.8 ? Blocks.TUBE_CORAL_BLOCK : Blocks.BRAIN_CORAL_BLOCK;
        }
        return b.getDefaultState();
    }

    private BlockState riel() {
        return (switch (estilo) {
            case 1 -> Blocks.CUT_SANDSTONE;
            case 2 -> Blocks.DARK_PRISMARINE;
            case 3 -> Blocks.DEEPSLATE_BRICKS;
            case 4 -> Blocks.BLUE_ICE;
            default -> Blocks.CHISELED_STONE_BRICKS;
        }).getDefaultState();
    }

    private boolean enIsla(int u, int v) {
        double a = u / 12.0, b = v / (radio() * 0.8);
        return a * a + b * b < 1.0 + (azar(u / 3, 0, v / 3, 5) - 0.5) * 0.35;
    }

    private BlockState flor(double a) {
        Block[] f = {Blocks.DANDELION, Blocks.POPPY, Blocks.BLUE_ORCHID, Blocks.ALLIUM, Blocks.OXEYE_DAISY,
                Blocks.CORNFLOWER, Blocks.PINK_TULIP, Blocks.ORANGE_TULIP};
        return f[(int) (a * f.length) % f.length].getDefaultState();
    }

    /** El bloque que va en una posicion local, o null si no va nada. */
    private BlockState bloque(int u, int y, int v) {
        int av = Math.abs(v);
        int dy = y - centroY();
        double d = Math.sqrt(u * u + dy * dy);
        int r = radio();
        if (av <= 2 && enAnillo(u, y)) {
            if (av == 2 && d > r - 4.2 && d < r - 3.0) return riel();
            return paleta(u, y, v);
        }
        // piedras salientes del borde exterior
        if (av <= 1 && d > r && d < r + 2.2 && enAnillo((int) Math.round(u * (r - 1) / d), centroY() + (int) Math.round(dy * (r - 1) / d))
                && ((int) (Math.toDegrees(Math.atan2(dy, u)) + 360) / 6) % 3 == 0) {
            return paleta(u, y, v);
        }
        // isla: dos capas de suelo en la superficie
        if (enIsla(u, v)) {
            if (y == MAR || y == MAR - 1) return paleta(u, y, v);
            if (y == MAR + 1) {
                if (estilo == 4) return Blocks.SNOW_BLOCK.getDefaultState();
                if (estilo == 3 && azar(u, y, v, 6) < 0.4) return paleta(u, y, v);
                return Blocks.GRASS_BLOCK.getDefaultState();
            }
            if (y == MAR + 2 && av > 2) {
                double a = azar(u, y, v, 7);
                if (estilo == 4) return null;
                if (a < 0.16) return flor(azar(u, y, v, 8));
            }
        }
        // murete de ruinas en los bordes de la isla
        if (y > MAR + 1 && y <= MAR + 6 && Math.abs(u) == 9 && av > r / 3 && enIsla(u, v)
                && y - MAR - 1 <= (int) (azar(u, 0, v / 3, 9) * 6)) {
            return paleta(u, y, v);
        }
        return null;
    }

    private void poner(StructureWorldAccess mundo, BlockBox chunk, BlockPos.Mutable p, BlockState s) {
        if (s != null && chunk.contains(p)) mundo.setBlockState(p, s, Block.NOTIFY_LISTENERS);
    }

    @Override
    public void generate(StructureWorldAccess mundo, StructureAccessor acc, ChunkGenerator gen, Random random,
                         BlockBox chunk, ChunkPos chunkPos, BlockPos pivot) {
        BlockBox c = getBoundingBox();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = Math.max(c.getMinX(), chunk.getMinX()); x <= Math.min(c.getMaxX(), chunk.getMaxX()); x++) {
            for (int z = Math.max(c.getMinZ(), chunk.getMinZ()); z <= Math.min(c.getMaxZ(), chunk.getMaxZ()); z++) {
                int u = ejeX ? x - cx : z - cz;
                int v = ejeX ? z - cz : x - cx;
                for (int y = MAR - 8; y <= c.getMaxY(); y++) {
                    p.set(x, y, z);
                    BlockState s = bloque(u, y, v);
                    if (s != null) {
                        poner(mundo, chunk, p, s);
                    } else if (Math.abs(v) == 3 && enAnillo(u, y) && estilo == 0) {
                        enredadera(mundo, chunk, p, u, y, v);
                    } else if (Math.abs(v) <= 2 && estilo >= 3 && y > MAR + 2 && enAnillo(u, y - 1)) {
                        poner(mundo, chunk, p, Blocks.SNOW.getDefaultState());
                    }
                }
                // pilares hasta el fondo: bajo el anillo y en la isla
                boolean bajoAnillo = Math.abs(v) <= 2 && Math.abs(u) <= 10;
                boolean pilar = Math.abs(Math.abs(u) - 6) <= 1 && Math.abs(Math.abs(v) - radio() / 2) <= 1;
                if (bajoAnillo || pilar) {
                    int inicio = bajoAnillo ? MAR - 9 : MAR - 2;
                    for (int y = inicio; y > 20; y--) {
                        p.set(x, y, z);
                        BlockState aqui = mundo.getBlockState(p);
                        if (!aqui.isAir() && aqui.getFluidState().isEmpty() && !aqui.isReplaceable()) break;
                        poner(mundo, chunk, p, paleta(u, y, v));
                    }
                }
            }
        }
        if (estilo != 4) arbol(mundo, chunk, p, 6, radio() / 2);
        if (estilo != 4) arbol(mundo, chunk, p, -6, -radio() / 2 - 3);
    }

    private void enredadera(StructureWorldAccess mundo, BlockBox chunk, BlockPos.Mutable p, int u, int y, int v) {
        // cuelga de la cara del anillo, hasta 6 bloques por debajo de donde nace
        boolean crece = false;
        for (int i = 0; i < 6 && !crece; i++) {
            if (!enAnillo(u, y + i)) break;
            crece = azar(u, y + i, v, 10) < 0.07;
        }
        if (!crece) return;
        Direction hacia = v > 0 ? (ejeX ? Direction.NORTH : Direction.WEST) : (ejeX ? Direction.SOUTH : Direction.EAST);
        poner(mundo, chunk, p, Blocks.VINE.getDefaultState().with(VineBlock.getFacingProperty(hacia), true));
    }

    /** Arbolito de copa amarilla/rosa, como en la referencia. */
    private void arbol(StructureWorldAccess mundo, BlockBox chunk, BlockPos.Mutable p, int u0, int v0) {
        BlockState hojas = (estilo == 3 ? Blocks.BIRCH_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES)
                .getDefaultState().with(LeavesBlock.PERSISTENT, true);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -2; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (dx * dx + dy * dy * 1.6 + dz * dz > 10) continue;
                    int u = u0 + dx, v = v0 + dz;
                    p.set(cx + (ejeX ? u : v), MAR + 9 + dy, cz + (ejeX ? v : u));
                    poner(mundo, chunk, p, hojas);
                }
            }
        }
        for (int y = MAR + 2; y <= MAR + 9; y++) {
            p.set(cx + (ejeX ? u0 : v0), y, cz + (ejeX ? v0 : u0));
            poner(mundo, chunk, p, Blocks.BIRCH_LOG.getDefaultState());
        }
    }
}
