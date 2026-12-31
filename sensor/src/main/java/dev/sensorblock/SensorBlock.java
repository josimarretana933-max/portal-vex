package dev.sensorblock;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.block.BlockState;
import net.minecraft.block.FacingBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Detecta jugadores hasta 2 bloques delante de la cara con el punto rojo. */
public class SensorBlock extends FacingBlock implements BlockEntityProvider {
    public static final MapCodec<SensorBlock> CODEC = createCodec(SensorBlock::new);
    public static final BooleanProperty POWERED = Properties.POWERED;
    private static final int ALCANCE = 2;

    public SensorBlock(Settings ajustes) {
        super(ajustes);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.UP).with(POWERED, false));
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState estado) {
        return new SensorBlockEntity(pos, estado);
    }

    // clic derecho con un bloque completo: se camufla (no gasta el bloque)
    @Override
    protected ItemActionResult onUseWithItem(ItemStack pila, BlockState estado, World mundo, BlockPos pos,
                                             PlayerEntity jugador, Hand mano, BlockHitResult golpe) {
        if (pila.getItem() instanceof BlockItem item && item.getBlock() != this
                && mundo.getBlockEntity(pos) instanceof SensorBlockEntity sensor && sensor.camuflaje() == null) {
            BlockState copia = item.getBlock().getPlacementState(
                    new ItemPlacementContext(jugador, mano, pila, golpe));
            if (copia == null) copia = item.getBlock().getDefaultState();
            if (!(copia.getBlock() instanceof BlockEntityProvider) && copia.isOpaqueFullCube(mundo, pos)) {
                if (!mundo.isClient) sensor.camuflar(copia);
                return ItemActionResult.success(mundo.isClient);
            }
        }
        return ItemActionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    // agachado y con las manos vacias: quitar el camuflaje
    @Override
    protected ActionResult onUse(BlockState estado, World mundo, BlockPos pos, PlayerEntity jugador, BlockHitResult golpe) {
        if (jugador.isSneaking() && jugador.getMainHandStack().isEmpty()
                && mundo.getBlockEntity(pos) instanceof SensorBlockEntity sensor && sensor.camuflaje() != null) {
            if (!mundo.isClient) sensor.camuflar(null);
            return ActionResult.success(mundo.isClient);
        }
        return ActionResult.PASS;
    }

    @Override
    protected MapCodec<? extends FacingBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        // el punto queda mirando hacia quien lo coloca
        return getDefaultState().with(FACING, ctx.getPlayerLookDirection().getOpposite());
    }

    @Override
    protected void onBlockAdded(BlockState estado, World mundo, BlockPos pos, BlockState anterior, boolean mover) {
        if (!mundo.isClient && !anterior.isOf(this)) mundo.scheduleBlockTick(pos, this, 2);
    }

    @Override
    protected void scheduledTick(BlockState estado, ServerWorld mundo, BlockPos pos, Random azar) {
        Direction cara = estado.get(FACING);
        Box zona = new Box(pos.offset(cara)).union(new Box(pos.offset(cara, ALCANCE))).contract(0.01);
        boolean hay = !mundo.getEntitiesByClass(PlayerEntity.class, zona, j -> j.isAlive() && !j.isSpectator()).isEmpty();
        if (hay != estado.get(POWERED)) {
            mundo.setBlockState(pos, estado.with(POWERED, hay), Block.NOTIFY_ALL);
            avisarDetras(mundo, pos, cara);
        }
        mundo.scheduleBlockTick(pos, this, 2);
    }

    private void avisarDetras(World mundo, BlockPos pos, Direction cara) {
        mundo.updateNeighborsAlways(pos.offset(cara.getOpposite()), this);
    }

    @Override
    protected void onStateReplaced(BlockState estado, World mundo, BlockPos pos, BlockState nuevo, boolean mover) {
        if (!estado.isOf(nuevo.getBlock()) && estado.get(POWERED)) {
            mundo.updateNeighborsAlways(pos, this);
            avisarDetras(mundo, pos, estado.get(FACING));
        }
        super.onStateReplaced(estado, mundo, pos, nuevo, mover);
    }

    @Override
    protected boolean emitsRedstonePower(BlockState estado) {
        return true;
    }

    // "lado" va desde el bloque que pregunta hacia el sensor
    @Override
    protected int getWeakRedstonePower(BlockState estado, BlockView mundo, BlockPos pos, Direction lado) {
        return estado.get(POWERED) && lado != estado.get(FACING).getOpposite() ? 15 : 0;
    }

    @Override
    protected int getStrongRedstonePower(BlockState estado, BlockView mundo, BlockPos pos, Direction lado) {
        return estado.get(POWERED) && lado == estado.get(FACING) ? 15 : 0;
    }
}
