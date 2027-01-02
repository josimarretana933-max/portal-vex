package dev.ascendancy;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Escudo clavado en el suelo: frena criaturas y flechas. Clic derecho o romperlo lo devuelve. */
public class EscudoBlock extends Block implements BlockEntityProvider {
    public static final DirectionProperty MIRA = HorizontalFacingBlock.FACING;
    // Mide 1,5 de alto para que no lo salten.
    private static final VoxelShape NORTE_SUR = Block.createCuboidShape(1, 0, 6, 15, 24, 10);
    private static final VoxelShape ESTE_OESTE = Block.createCuboidShape(6, 0, 1, 10, 24, 15);

    public EscudoBlock() {
        super(AbstractBlock.Settings.create().strength(1.5f, 6.0f).nonOpaque().sounds(BlockSoundGroup.WOOD).dropsNothing());
        setDefaultState(getStateManager().getDefaultState().with(MIRA, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> b) {
        b.add(MIRA);
    }

    @Override
    protected VoxelShape getOutlineShape(BlockState estado, BlockView mundo, BlockPos pos, ShapeContext contexto) {
        return estado.get(MIRA).getAxis() == Direction.Axis.Z ? NORTE_SUR : ESTE_OESTE;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState estado) {
        return new EscudoEntity(pos, estado);
    }

    @Override
    protected ActionResult onUse(BlockState estado, World mundo, BlockPos pos, PlayerEntity jugador, BlockHitResult golpe) {
        if (!mundo.isClient) {
            mundo.removeBlock(pos, false);
        }
        return ActionResult.success(mundo.isClient);
    }

    @Override
    protected void onStateReplaced(BlockState estado, World mundo, BlockPos pos, BlockState nuevo, boolean movido) {
        if (!estado.isOf(nuevo.getBlock()) && mundo.getBlockEntity(pos) instanceof EscudoEntity e && !e.escudo.isEmpty()) {
            mundo.spawnEntity(new ItemEntity(mundo, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, e.escudo.copy()));
        }
        super.onStateReplaced(estado, mundo, pos, nuevo, movido);
    }
}
