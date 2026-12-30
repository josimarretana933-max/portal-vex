package dev.anillosmundo;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.ButtonBlock;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayDeque;
import java.util.Deque;

/** Bloques irrompibles, llave y eventos del santuario. */
public final class Santuario {
    public static final Block MURO = sellado();
    public static final Block MURO_CLARO = sellado();
    public static final Block PUERTA = sellado();
    public static final Item LLAVE = new Item(new Item.Settings().maxCount(1).fireproof());
    public static final Block MAQUINA = sellado();
    public static final EntityType<CaballeroOscuro> CABALLERO = EntityType.Builder
            .<CaballeroOscuro>create(CaballeroOscuro::new, SpawnGroup.MISC).dimensions(0.7f, 2.2f)
            .build("caballero_oscuro");
    private static final int PULSACIONES = 3;

    private static Block sellado() {
        return new Block(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).dropsNothing()
                .pistonBehavior(PistonBehavior.BLOCK).sounds(BlockSoundGroup.STONE));
    }

    private static boolean juntoAMaquina(World world, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (world.getBlockState(pos.offset(d)).isOf(MAQUINA)) return true;
        }
        return false;
    }

    /** Suelta el contenido de un cofre al azar (nuevo en cada pulsacion). */
    static int premiar(ServerWorld w, BlockPos boton) {
        String tabla = Construccion.BOTIN[w.random.nextInt(Construccion.BOTIN.length)];
        LootContextParameterSet datos = new LootContextParameterSet.Builder(w)
                .add(LootContextParameters.ORIGIN, Vec3d.ofCenter(boton)).build(LootContextTypes.CHEST);
        var premios = w.getServer().getReloadableRegistries()
                .getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.ofVanilla(tabla)))
                .generateLoot(datos);
        for (ItemStack s : premios) {
            ItemEntity e = new ItemEntity(w, boton.getX() + 0.5, boton.getY() + 0.8, boton.getZ() + 0.5, s);
            w.spawnEntity(e);
        }
        w.playSound(null, boton, SoundEvents.BLOCK_DISPENSER_DISPENSE, SoundCategory.BLOCKS, 1f, 1f);
        return premios.size();
    }

    static void registrar() {
        Registry.register(Registries.BLOCK, AnillosMundo.id("muro_sellado"), MURO);
        Registry.register(Registries.BLOCK, AnillosMundo.id("muro_claro"), MURO_CLARO);
        Registry.register(Registries.BLOCK, AnillosMundo.id("puerta_sellada"), PUERTA);
        Registry.register(Registries.ITEM, AnillosMundo.id("llave_santuario"), LLAVE);

        Registry.register(Registries.BLOCK, AnillosMundo.id("maquina"), MAQUINA);
        Registry.register(Registries.ENTITY_TYPE, AnillosMundo.id("caballero_oscuro"), CABALLERO);
        FabricDefaultAttributeRegistry.register(CABALLERO, MobEntity.createMobAttributes());
        Red.registrar();
        // el boton de la maquina no se puede romper
        PlayerBlockBreakEvents.BEFORE.register((world, jugador, pos, estado, be) ->
                jugador.isCreative() || !(estado.getBlock() instanceof ButtonBlock && juntoAMaquina(world, pos)));

        ServerTickEvents.END_SERVER_TICK.register(Construccion::tick);
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, quien, muerto) -> {
            if (quien instanceof ServerPlayerEntity j) Misiones.baja(j, muerto.getType());
        });

        UseBlockCallback.EVENT.register((jugador, world, mano, golpe) -> {
            BlockPos pos = golpe.getBlockPos();
            BlockState tocado = world.getBlockState(pos);
            if (tocado.getBlock() instanceof ButtonBlock && juntoAMaquina(world, pos)) {
                if (tocado.get(ButtonBlock.POWERED) || mano != Hand.MAIN_HAND) return ActionResult.PASS;
                if (jugador instanceof ServerPlayerEntity j && !Misiones.gastarPulsacion(j, PULSACIONES)) {
                    j.sendMessage(Text.literal("Ya usaste tus 3 pulsaciones de hoy."), true);
                    return ActionResult.SUCCESS;
                }
                if (world instanceof ServerWorld sw) premiar(sw, pos);
                return ActionResult.PASS; // deja que el boton se hunda
            }
            if (!tocado.isOf(PUERTA)) return ActionResult.PASS;
            if (!jugador.getStackInHand(mano).isOf(LLAVE)) {
                if (!world.isClient && mano == Hand.MAIN_HAND) {
                    jugador.sendMessage(Text.literal("La puerta está sellada. Necesitas la llave del caballero."), true);
                }
                return ActionResult.PASS;
            }
            if (!world.isClient) {
                Deque<BlockPos> cola = new ArrayDeque<>();
                cola.add(pos);
                int n = 0;
                while (!cola.isEmpty() && n < 64) {
                    BlockPos p = cola.poll();
                    if (!world.getBlockState(p).isOf(PUERTA)) continue;
                    world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                    n++;
                    for (Direction d : Direction.values()) cola.add(p.offset(d));
                }
                world.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, 0.6f, 0.8f);
            }
            return ActionResult.SUCCESS;
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, acceso, entorno) -> dispatcher.register(
                CommandManager.literal("santuario").requires(s -> s.hasPermissionLevel(2)).executes(c -> {
                    String t = Construccion.donde(c.getSource().getServer());
                    c.getSource().sendFeedback(() -> Text.literal(t), false);
                    return 1;
                })));
    }
}
