package dev.anillosmundo;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.LanternBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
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
    private static final String[] BOTIN = {"chests/_all","chests/_list","chests/abandoned_mineshaft","chests/ancient_city","chests/ancient_city_ice_box","chests/buried_treasure","chests/desert_pyramid","chests/end_city_treasure","chests/igloo_chest","chests/jungle_temple","chests/jungle_temple_dispenser","chests/pillager_outpost","chests/ruined_portal","chests/shipwreck_map","chests/shipwreck_supply","chests/shipwreck_treasure","chests/simple_dungeon","chests/spawn_bonus_chest","chests/stronghold_corridor","chests/stronghold_crossing","chests/stronghold_library","chests/trial_chambers/_all","chests/trial_chambers/_list","chests/trial_chambers/corridor","chests/trial_chambers/entrance","chests/trial_chambers/intersection","chests/trial_chambers/intersection_barrel","chests/trial_chambers/reward","chests/trial_chambers/reward_common","chests/trial_chambers/reward_ominous","chests/trial_chambers/reward_ominous_common","chests/trial_chambers/reward_ominous_rare","chests/trial_chambers/reward_ominous_unique","chests/trial_chambers/reward_rare","chests/trial_chambers/reward_unique","chests/trial_chambers/supply","chests/underwater_ruin_big","chests/underwater_ruin_small","chests/village/_all","chests/village/_list","chests/village/village_armorer","chests/village/village_butcher","chests/village/village_cartographer","chests/village/village_desert_house","chests/village/village_fisher","chests/village/village_fletcher","chests/village/village_mason","chests/village/village_plains_house","chests/village/village_savanna_house","chests/village/village_shepherd","chests/village/village_snowy_house","chests/village/village_taiga_house","chests/village/village_tannery","chests/village/village_temple","chests/village/village_toolsmith","chests/village/village_weaponsmith","chests/woodland_mansion"};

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
        return s.getOverworld().getPersistentStateManager().getOrCreate(TIPO, "anillos_santuario");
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
            for (int cx = (s.x - 48) >> 4; cx <= (s.x + 48) >> 4; cx++) {
                for (int cz = (s.z - 48) >> 4; cz <= (s.z + 48) >> 4; cz++) porCargar.add(new long[]{cx, cz});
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
    private static int[] buscar(ServerWorld w) {
        ChunkGenerator gen = w.getChunkManager().getChunkGenerator();
        NoiseConfig ruido = w.getChunkManager().getNoiseConfig();
        for (int i = 0; i < 20000 && !Thread.currentThread().isInterrupted(); i++) {
            double ang = i * 2.39996;
            double r = 800 + 6.0 * i;
            int x = (int) (Math.cos(ang) * r), z = (int) (Math.sin(ang) * r);
            // cuanto mas se tarda, menos exigente (asi siempre aparece uno)
            int nivel = i < 1500 ? 0 : i < 3000 ? 1 : 2;
            RegistryEntry<Biome> b = gen.getBiomeSource().getBiome(x >> 2, 30, z >> 2, ruido.getMultiNoiseSampler());
            if (nivel < 2 && !b.isIn(BiomeTags.IS_MOUNTAIN) && !b.isIn(BiomeTags.IS_HILL)) continue;
            int suelo = altura(gen, w, ruido, x, z);
            if (nivel < 2 && (suelo < 66 || suelo > 170)) continue;
            int mejor = -1, subida = nivel == 0 ? 18 : nivel == 1 ? 9 : -999;
            for (int d = 0; d < 4; d++) {
                Direction dir = Direction.fromHorizontal(d), lado = dir.rotateYClockwise();
                int min = 999;
                for (int[] p : new int[][]{{8, 0}, {18, 0}, {28, 0}, {16, 11}, {16, -11}}) {
                    int h = altura(gen, w, ruido, x + dir.getOffsetX() * p[0] + lado.getOffsetX() * p[1],
                            z + dir.getOffsetZ() * p[0] + lado.getOffsetZ() * p[1]);
                    min = Math.min(min, h - suelo);
                }
                int frente = altura(gen, w, ruido, x - dir.getOffsetX() * 10, z - dir.getOffsetZ() * 10) - suelo;
                if (frente <= (nivel == 0 ? 6 : 14) && min >= subida) {
                    subida = min;
                    mejor = d;
                }
            }
            if (mejor >= 0) return new int[]{x, Math.max(64, Math.min(suelo, 200)), z, mejor};
        }
        return null;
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
        return 25 - (Math.abs(a) * Math.abs(a)) / 12;
    }

    private static BlockState bloque(int a, int y, int d) {
        int l = Math.abs(a);
        BlockState muro = Santuario.MURO.getDefaultState(), claro = Santuario.MURO_CLARO.getDefaultState();
        BlockState aire = Blocks.AIR.getDefaultState();
        // puerta y pasillo sellado
        if (d >= 0 && d <= 6 && l <= 2 && y >= 0 && y <= 6) {
            if (l == 2 || y == 0 || y == 6) return claro;
            return d <= 1 ? Santuario.PUERTA.getDefaultState() : aire;
        }
        // sala del tesoro, sellada por los seis lados
        if (d >= 6 && d <= 28 && l <= 11 && y >= 0 && y <= 10) {
            if (d == 6 && l <= 1 && y >= 1 && y <= 5) return aire;
            if (d == 6 || d == 28 || l == 11 || y == 0 || y == 10) {
                if (y == 10 && l % 5 == 0 && d % 5 == 2) return Blocks.SEA_LANTERN.getDefaultState();
                return y == 0 && (a + d) % 2 == 0 ? claro : muro;
            }
            return aire;
        }
        // fachada tallada
        if ((d == 0 || d == 1) && l <= 12 && y >= 0 && y <= arco(a)) {
            if (y >= arco(a) - 1) return muro;
            boolean ventana = d == 0 && y > 8 && y % 6 >= 2 && y % 6 <= 4 && (l == 2 || l == 5);
            return ventana ? muro : claro;
        }
        if (d == -1 && l <= 12) {
            if ((l == 3 || l == 6 || l == 9) && y <= arco(a) - 3) return muro;        // columnas
            if (y == 7 && l <= 3) return muro;                                        // dintel
            if ((y == 13 || y == 19) && l <= 9 && y <= arco(a)) return claro;          // cornisas
        }
        // dos colosos a los lados
        if (l >= 10 && l <= 14 && d >= -5 && d <= 1) {
            if (y >= 0 && y <= 9 && d >= -3) return muro;
            if (y >= 10 && y <= 13 && l >= 11 && l <= 13 && d >= -4) return claro;     // hombros
            if (y >= 14 && y <= 16 && l == 12 && d >= -4 && d <= -2) return muro;      // cabeza
            if (y >= 7 && y <= 8 && l <= 11) return claro;                             // brazos
        }
        // explanada delante de la puerta
        if (d >= -12 && d < 0 && l <= 9) {
            if (y == 0) return (l <= 1 ? Blocks.COBBLESTONE : Blocks.GRASS_BLOCK).getDefaultState();
            if (y > 0 && y <= 14) return aire;
        }
        return null;
    }

    static void construir(ServerWorld w, BlockPos o, Direction dir) {
        for (int a = -14; a <= 14; a++) {
            for (int d = -12; d <= 28; d++) {
                for (int y = 0; y <= 26; y++) {
                    BlockState s = bloque(a, y, d);
                    if (s != null) w.setBlockState(pos(o, dir, a, y, d), s, Block.NOTIFY_LISTENERS);
                }
                // cimientos
                if (Math.abs(a) <= 12 && d <= 1) {
                    for (int y = -1; y > -20; y--) {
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

    private static void cofre(ServerWorld w, BlockPos p, Direction mira, int n) {
        w.setBlockState(p, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, mira), Block.NOTIFY_LISTENERS);
        if (w.getBlockEntity(p) instanceof LootableContainerBlockEntity c) {
            c.setLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.ofVanilla(BOTIN[n % BOTIN.length])),
                    w.random.nextLong());
        }
    }

    private static void decorar(ServerWorld w, BlockPos o, Direction dir) {
        // tesoro: 5 de hierro, 5 de oro y 1 de diamante
        for (int i = 0; i < 5; i++) {
            poner(w, o, dir, -3, 1, 12 + i * 2, Blocks.IRON_BLOCK);
            poner(w, o, dir, 3, 1, 12 + i * 2, Blocks.GOLD_BLOCK);
        }
        poner(w, o, dir, 0, 1, 20, Santuario.MURO_CLARO);
        poner(w, o, dir, 0, 2, 20, Blocks.DIAMOND_BLOCK);
        // un cofre por cada tabla de botin del juego (sin el Nether)
        Direction lado = dir.rotateYClockwise();
        int n = 0;
        for (int y = 1; y <= 5 && n < BOTIN.length; y += 2) {
            for (int d = 8; d <= 26 && n < BOTIN.length; d += 2) {
                cofre(w, pos(o, dir, -10, y, d), lado, n++);
                if (n < BOTIN.length) cofre(w, pos(o, dir, 10, y, d), lado.getOpposite(), n++);
            }
            for (int a = -7; a <= 7 && n < BOTIN.length; a += 2) cofre(w, pos(o, dir, a, y, 27), dir.getOpposite(), n++);
        }
        // faroles y pinos en la explanada
        for (int a : new int[]{-3, 3}) {
            poner(w, o, dir, a, 1, -2, Santuario.MURO);
            w.setBlockState(pos(o, dir, a, 2, -2), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, false),
                    Block.NOTIFY_LISTENERS);
        }
        for (int a : new int[]{-7, 7}) {
            for (int y = 3; y <= 10; y++) {
                int r = y >= 9 ? 0 : (y % 2 == 1 ? 2 : 1);
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        if (Math.abs(x) + Math.abs(z) > r + (r > 1 ? 1 : 0)) continue;
                        w.setBlockState(pos(o, dir, a + x, y, -8 + z),
                                Blocks.SPRUCE_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true),
                                Block.NOTIFY_LISTENERS);
                    }
                }
            }
            for (int y = 1; y <= 8; y++) poner(w, o, dir, a, y, -8, Blocks.SPRUCE_LOG);
        }
        guardian(w, pos(o, dir, 4, 1, -4));
    }

    static void guardian(ServerWorld w, BlockPos p) {
        VillagerEntity v = new VillagerEntity(EntityType.VILLAGER, w);
        v.refreshPositionAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0f, 0f);
        v.setCustomName(Text.literal("El Guardián"));
        v.setCustomNameVisible(true);
        v.setAiDisabled(true);
        v.setInvulnerable(true);
        v.setSilent(true);
        v.setPersistent();
        v.addCommandTag(Santuario.GUARDIAN);
        w.spawnEntity(v);
    }
}
