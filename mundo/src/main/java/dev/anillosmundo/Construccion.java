package dev.anillosmundo;

import net.minecraft.block.Block;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LanternBlock;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.util.math.ChunkPos;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.world.PersistentState;
import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;

import java.util.ArrayList;
import java.util.List;

/** Busca UNA montaña por mundo y talla alli el santuario, una sola vez. */
public final class Construccion {
    static final String[] BOTIN = {"chests/_all","chests/_list","chests/abandoned_mineshaft","chests/ancient_city","chests/ancient_city_ice_box","chests/buried_treasure","chests/desert_pyramid","chests/end_city_treasure","chests/igloo_chest","chests/jungle_temple","chests/jungle_temple_dispenser","chests/pillager_outpost","chests/ruined_portal","chests/shipwreck_map","chests/shipwreck_supply","chests/shipwreck_treasure","chests/simple_dungeon","chests/spawn_bonus_chest","chests/stronghold_corridor","chests/stronghold_crossing","chests/stronghold_library","chests/trial_chambers/_all","chests/trial_chambers/_list","chests/trial_chambers/corridor","chests/trial_chambers/entrance","chests/trial_chambers/intersection","chests/trial_chambers/intersection_barrel","chests/trial_chambers/reward","chests/trial_chambers/reward_common","chests/trial_chambers/reward_ominous","chests/trial_chambers/reward_ominous_common","chests/trial_chambers/reward_ominous_rare","chests/trial_chambers/reward_ominous_unique","chests/trial_chambers/reward_rare","chests/trial_chambers/reward_unique","chests/trial_chambers/supply","chests/underwater_ruin_big","chests/underwater_ruin_small","chests/village/_all","chests/village/_list","chests/village/village_armorer","chests/village/village_butcher","chests/village/village_cartographer","chests/village/village_desert_house","chests/village/village_fisher","chests/village/village_fletcher","chests/village/village_mason","chests/village/village_plains_house","chests/village/village_savanna_house","chests/village/village_shepherd","chests/village/village_snowy_house","chests/village/village_taiga_house","chests/village/village_tannery","chests/village/village_temple","chests/village/village_toolsmith","chests/village/village_weaponsmith","chests/woodland_mansion"};

    public static class Sitio extends PersistentState {
        boolean hallado, construido;
        int x, y, z, dir, intento;

        @Override
        public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            n.putBoolean("hallado", hallado);
            n.putBoolean("construido", construido);
            n.putInt("x", x);
            n.putInt("y", y);
            n.putInt("z", z);
            n.putInt("dir", dir);
            n.putInt("intento", intento);
            return n;
        }

        static Sitio leer(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            Sitio s = new Sitio();
            s.hallado = n.getBoolean("hallado");
            s.construido = n.getBoolean("construido");
            s.x = n.getInt("x");
            s.y = n.getInt("y");
            s.z = n.getInt("z");
            s.dir = n.getInt("dir");
            s.intento = n.getInt("intento");
            return s;
        }
    }

    private static final PersistentState.Type<Sitio> TIPO =
            new PersistentState.Type<>(Sitio::new, Sitio::leer, DataFixTypes.LEVEL);
    private static final List<long[]> porCargar = new ArrayList<>();
    private static int cargados;
    private static int espera;
    private static CompletableFuture<int[]> busqueda;
    /** Hilo aparte y de baja prioridad: la busqueda no frena el juego ni la generacion. */
    private static final ExecutorService HILO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "anillos-busqueda");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static MinecraftServer servidor;

    static Sitio sitio(MinecraftServer s) {
        return s.getOverworld().getPersistentStateManager().getOrCreate(TIPO, "anillos_santuario2");
    }

    static String donde(MinecraftServer s) {
        Sitio t = sitio(s);
        if (!t.hallado) return "Aún se está buscando la montaña, espera un momento.";
        return "Santuario en X=" + t.x + " Y=" + t.y + " Z=" + t.z + (t.construido ? "" : " (construyendo)");
    }

    static void tick(MinecraftServer server) {
        if (servidor != server) {
            servidor = server;
            porCargar.clear();
            if (busqueda != null) busqueda.cancel(true);
            busqueda = null;
            espera = 0;
        }
        Sitio s = sitio(server);
        if (s.construido) return;
        ServerWorld w = server.getOverworld();
        // los mundos planos o de pruebas no tienen montañas
        if (w.isFlat()) return;
        // dar 20 segundos para que cargue el mundo
        if (espera < 400) {
            espera++;
            return;
        }
        if (!s.hallado) {
            if (busqueda == null) {
                busqueda = CompletableFuture.supplyAsync(() -> buscar(w), HILO);
            } else if (busqueda.isDone()) {
                int[] r = busqueda.join();
                busqueda = null;
                if (r != null) {
                    s.hallado = true;
                    s.x = r[0];
                    s.y = r[1];
                    s.z = r[2];
                    s.dir = r[3];
                    s.markDirty();
                }
            }
        } else if (porCargar.isEmpty()) {
            cargados = 0;
            for (int cx = (s.x - 64) >> 4; cx <= (s.x + 64) >> 4; cx++) {
                for (int cz = (s.z - 64) >> 4; cz <= (s.z + 64) >> 4; cz++) porCargar.add(new long[]{cx, cz});
            }
        } else if (cargados < porCargar.size()) {
            // un chunk cada 4 ticks, sin esperar a que se genere (se genera en segundo plano)
            if (server.getTicks() % 4 == 0) {
                long[] c = porCargar.get(cargados++);
                ChunkPos p = new ChunkPos((int) c[0], (int) c[1]);
                w.getChunkManager().addTicket(ChunkTicketType.FORCED, p, 1, p);
            }
        } else {
            for (long[] c : porCargar) {
                if (w.getChunkManager().getWorldChunk((int) c[0], (int) c[1]) == null) return;
            }
            construir(w, new BlockPos(s.x, s.y, s.z), Direction.fromHorizontal(s.dir));
            for (long[] c : porCargar) {
                ChunkPos p = new ChunkPos((int) c[0], (int) c[1]);
                w.getChunkManager().removeTicket(ChunkTicketType.FORCED, p, 1, p);
            }
            porCargar.clear();
            s.construido = true;
            s.markDirty();
            server.getPlayerManager().broadcast(Text.literal("Un santuario antiguo despertó en las montañas..."), false);
        }
    }

    /** Prueba un punto por tick, en espiral desde 800 bloques del origen. */
    /** Montaña alta (cumbre Y>=190) con una ladera empinada donde incrustar la entrada. */
    private static int[] buscar(ServerWorld w) {
        ChunkGenerator gen = w.getChunkManager().getChunkGenerator();
        NoiseConfig ruido = w.getChunkManager().getNoiseConfig();
        for (int i = 0; i < 600000 && !Thread.currentThread().isInterrupted(); i++) {
            double ang = i * 2.39996;
            double r = 600 + 45.0 * Math.sqrt(i);
            int x = (int) (Math.cos(ang) * r), z = (int) (Math.sin(ang) * r);
            RegistryEntry<Biome> b = gen.getBiomeSource().getBiome(x >> 2, 40, z >> 2, ruido.getMultiNoiseSampler());
            if (!b.isIn(BiomeTags.IS_MOUNTAIN) && !b.isIn(BiomeTags.IS_HILL)) continue;
            int suelo = altura(gen, w, ruido, x, z);
            if (suelo < 70 || suelo > 165) continue;
            // cuanto mas se tarda, menos exigente con la pendiente (la cumbre no cambia)
            int pared = i < 40000 ? 24 : i < 120000 ? 18 : 12;
            for (int d = 0; d < 4; d++) {
                Direction dir = Direction.fromHorizontal(d), lado = dir.rotateYClockwise();
                if (h(gen, w, ruido, x, z, dir, lado, 7, 0) < suelo + pared) continue;
                if (h(gen, w, ruido, x, z, dir, lado, -10, 0) > suelo + 6) continue;
                boolean cubierto = true;
                for (int[] p : new int[][]{{6, 17}, {6, -17}, {30, 0}, {30, 16}, {30, -16}, {52, 0}}) {
                    cubierto &= h(gen, w, ruido, x, z, dir, lado, p[0], p[1]) >= suelo + Math.min(pared, 19);
                }
                if (!cubierto) continue;
                int cumbre = 0;
                for (int f = 20; f <= 100; f += 16) {
                    for (int l = -32; l <= 32; l += 32) cumbre = Math.max(cumbre, h(gen, w, ruido, x, z, dir, lado, f, l));
                }
                if (cumbre >= 190) return new int[]{x, suelo, z, d};
            }
        }
        return null;
    }

    private static int h(ChunkGenerator gen, ServerWorld w, NoiseConfig ruido, int x, int z,
                         Direction dir, Direction lado, int fondo, int ancho) {
        return altura(gen, w, ruido, x + dir.getOffsetX() * fondo + lado.getOffsetX() * ancho,
                z + dir.getOffsetZ() * fondo + lado.getOffsetZ() * ancho);
    }

    private static int altura(ChunkGenerator gen, ServerWorld w, NoiseConfig ruido, int x, int z) {
        return gen.getHeight(x, z, Heightmap.Type.OCEAN_FLOOR_WG, w, ruido);
    }

    // ---- diseño. a = lateral, y = altura sobre el suelo, d = hacia dentro de la montaña ----

    private static BlockPos pos(BlockPos o, Direction dir, int a, int y, int d) {
        Direction lado = dir.rotateYClockwise();
        return o.add(dir.getOffsetX() * d + lado.getOffsetX() * a, y, dir.getOffsetZ() * d + lado.getOffsetZ() * a);
    }

    private static int arco(int a) {
        return 30 - (a * a) / 14;
    }

    private static BlockState bloque(int a, int y, int d) {
        int l = Math.abs(a);
        BlockState muro = Santuario.MURO.getDefaultState(), claro = Santuario.MURO_CLARO.getDefaultState();
        BlockState aire = Blocks.AIR.getDefaultState();
        // puerta y pasillo sellado
        if (d >= 0 && d < 10 && l <= 3 && y >= 0 && y <= 8) {
            if (l == 3 || y == 0 || y == 8) return claro;
            if (d <= 1) return Santuario.PUERTA.getDefaultState();
            return d % 3 == 0 && l == 2 ? muro : aire;
        }
        // gran sala, sellada por los seis lados
        if (d >= 10 && d <= 52 && l <= 17 && y >= 0 && y <= 18) {
            if (d == 10 && l <= 2 && y >= 1 && y <= 7) return aire;
            if (d == 10 || d == 52 || l == 17 || y == 0 || y == 18) {
                if (y == 0) return l <= 2 ? claro : (l + d) % 4 == 0 ? claro : muro;
                if (y == 1 || y == 12) return claro;
                return muro;
            }
            // columnas con base y capitel, y arcos en el techo
            boolean fila = (d - 10) % 7 == 4;
            if (l == 11 && fila) return y <= 2 || y >= 15 ? muro : claro;
            if ((l == 10 || l == 12) && fila && (y == 1 || y == 16)) return claro;
            if (fila && y >= 17 - Math.max(0, l - 8) && y >= 15) return claro;
            // contrafuertes en las paredes
            if (l == 16 && fila) return claro;
            return aire;
        }
        // fachada hundida en la ladera
        if (d >= -1 && d <= 1 && l <= 14 && y >= 0 && y <= arco(a)) {
            if (y >= arco(a) - 1) return muro;
            if (d == -1) return l % 4 == 3 || y == 10 || y == 20 ? muro : aire;   // columnas y cornisas
            boolean ventana = d == 0 && y > 11 && y % 7 >= 2 && y % 7 <= 5 && (l == 5 || l == 9 || l == 1);
            return ventana ? muro : claro;
        }
        // dos colosos tallados
        if (l >= 11 && l <= 16 && d >= -5 && d <= 1) {
            if (y >= 0 && y <= 11 && d >= -3) return muro;
            if (y >= 12 && y <= 16 && l >= 12 && l <= 15 && d >= -4) return claro;
            if (y >= 17 && y <= 20 && l >= 13 && l <= 14 && d >= -4 && d <= -2) return muro;
        }
        // hueco excavado delante de la puerta
        if (d >= -14 && d < 0 && l <= 10) {
            if (y == 0) return (l <= 1 ? Blocks.COBBLESTONE : Blocks.GRASS_BLOCK).getDefaultState();
            if (y > 0 && y <= 22 - (-d)) return aire;
        }
        return null;
    }

    static void construir(ServerWorld w, BlockPos o, Direction dir) {
        for (int a = -19; a <= 19; a++) {
            for (int d = -14; d <= 52; d++) {
                for (int y = 0; y <= 32; y++) {
                    BlockState s = bloque(a, y, d);
                    BlockPos p = pos(o, dir, a, y, d);
                    if (s != null) {
                        w.setBlockState(p, s, Block.NOTIFY_LISTENERS);
                    } else if (d >= 0 && d <= 9 && y <= arco(Math.max(0, Math.abs(a) - 5)) && w.getBlockState(p).isAir()) {
                        // roca alrededor de la fachada para que quede incrustada
                        w.setBlockState(p, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
                if (Math.abs(a) <= 16 && d <= 1) {
                    for (int y = -1; y > -30; y--) {
                        BlockPos p = pos(o, dir, a, y, d);
                        BlockState aqui = w.getBlockState(p);
                        if (!aqui.isAir() && aqui.getFluidState().isEmpty() && !aqui.isReplaceable()) break;
                        w.setBlockState(p, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                }
            }
        }
        decorar(w, o, dir);
    }

    private static void poner(ServerWorld w, BlockPos o, Direction dir, int a, int y, int d, Block b) {
        w.setBlockState(pos(o, dir, a, y, d), b.getDefaultState(), Block.NOTIFY_LISTENERS);
    }

    private static void farol(ServerWorld w, BlockPos o, Direction dir, int a, int y, int d, boolean colgado) {
        w.setBlockState(pos(o, dir, a, y, d), Blocks.SOUL_LANTERN.getDefaultState().with(LanternBlock.HANGING, colgado),
                Block.NOTIFY_LISTENERS);
    }

    /** Donde esta el boton de premios, relativo al origen. */
    static BlockPos boton(BlockPos o, Direction dir) {
        return pos(o, dir, 0, 3, 31);
    }

    private static void decorar(ServerWorld w, BlockPos o, Direction dir) {
        // alfombra hasta el centro
        for (int d = 11; d <= 27; d++) {
            for (int a = -1; a <= 1; a++) poner(w, o, dir, a, 1, d, Blocks.RED_CARPET);
        }
        // tarima central con la maquina de premios
        for (int a = -4; a <= 4; a++) {
            for (int d = 28; d <= 36; d++) poner(w, o, dir, a, 1, d, Santuario.MURO_CLARO);
        }
        poner(w, o, dir, 0, 2, 32, Santuario.MAQUINA);
        poner(w, o, dir, 0, 3, 32, Santuario.MAQUINA);
        w.setBlockState(boton(o, dir), Blocks.STONE_BUTTON.getDefaultState()
                .with(ButtonBlock.FACE, BlockFace.WALL).with(ButtonBlock.FACING, dir.getOpposite()), Block.NOTIFY_LISTENERS);
        for (int a : new int[]{-4, 4}) {
            for (int d : new int[]{28, 36}) farol(w, o, dir, a, 2, d, false);
        }
        // tesoro: 5 de hierro, 5 de oro y 1 de diamante
        for (int i = 0; i < 5; i++) {
            int d = 22 + i * 5;
            poner(w, o, dir, -7, 1, d, Santuario.MURO_CLARO);
            poner(w, o, dir, -7, 2, d, Blocks.IRON_BLOCK);
            poner(w, o, dir, 7, 1, d, Santuario.MURO_CLARO);
            poner(w, o, dir, 7, 2, d, Blocks.GOLD_BLOCK);
        }
        for (int a = -5; a <= 5; a++) {
            for (int d = 45; d <= 51; d++) poner(w, o, dir, a, 1, d, Santuario.MURO);
        }
        for (int y = 2; y <= 3; y++) poner(w, o, dir, 0, y, 48, Santuario.MURO_CLARO);
        poner(w, o, dir, 0, 4, 48, Blocks.DIAMOND_BLOCK);
        for (int a : new int[]{-4, 4}) farol(w, o, dir, a, 2, 46, false);
        // lamparas colgantes y luces en los muros
        for (int d = 14; d <= 49; d += 7) {
            for (int a : new int[]{-6, 0, 6}) {
                for (int y = 17; y >= 14; y--) poner(w, o, dir, a, y, d, Blocks.CHAIN);
                farol(w, o, dir, a, 13, d, true);
            }
            poner(w, o, dir, -17, 6, d, Blocks.SEA_LANTERN);
            poner(w, o, dir, 17, 6, d, Blocks.SEA_LANTERN);
            poner(w, o, dir, -14, 1, d, Blocks.CHISELED_DEEPSLATE);
            poner(w, o, dir, 14, 1, d, Blocks.CHISELED_DEEPSLATE);
            farol(w, o, dir, -14, 2, d, false);
            farol(w, o, dir, 14, 2, d, false);
        }
        // faroles en la entrada
        for (int a : new int[]{-4, 4}) {
            poner(w, o, dir, a, 1, -3, Santuario.MURO);
            farol(w, o, dir, a, 2, -3, false);
        }
        caballero(w, pos(o, dir, 4, 1, -6), dir.getOpposite());
    }

    static void caballero(ServerWorld w, BlockPos p, Direction mira) {
        CaballeroOscuro c = new CaballeroOscuro(Santuario.CABALLERO, w);
        float yaw = mira.asRotation();
        c.refreshPositionAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0f);
        c.setHeadYaw(yaw);
        c.setBodyYaw(yaw);
        w.spawnEntity(c);
    }
}
