package dev.anillosmundo;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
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
    public static final String GUARDIAN = "anillos_guardian";

    private static Block sellado() {
        return new Block(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).dropsNothing()
                .pistonBehavior(PistonBehavior.BLOCK).sounds(BlockSoundGroup.STONE));
    }

    static void registrar() {
        Registry.register(Registries.BLOCK, AnillosMundo.id("muro_sellado"), MURO);
        Registry.register(Registries.BLOCK, AnillosMundo.id("muro_claro"), MURO_CLARO);
        Registry.register(Registries.BLOCK, AnillosMundo.id("puerta_sellada"), PUERTA);
        Registry.register(Registries.ITEM, AnillosMundo.id("llave_santuario"), LLAVE);

        ServerTickEvents.END_SERVER_TICK.register(Construccion::tick);
        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, quien, muerto) -> {
            if (quien instanceof ServerPlayerEntity j) Misiones.baja(j, muerto.getType());
        });

        UseEntityCallback.EVENT.register((jugador, world, mano, entidad, golpe) -> {
            if (!entidad.getCommandTags().contains(GUARDIAN)) return ActionResult.PASS;
            if (mano == Hand.MAIN_HAND && jugador instanceof ServerPlayerEntity j) Misiones.hablar(j);
            return ActionResult.SUCCESS;
        });

        UseBlockCallback.EVENT.register((jugador, world, mano, golpe) -> {
            BlockPos pos = golpe.getBlockPos();
            if (!world.getBlockState(pos).isOf(PUERTA)) return ActionResult.PASS;
            if (!jugador.getStackInHand(mano).isOf(LLAVE)) {
                if (!world.isClient && mano == Hand.MAIN_HAND) {
                    jugador.sendMessage(Text.literal("La puerta está sellada. Necesitas la llave del Guardián."), true);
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
