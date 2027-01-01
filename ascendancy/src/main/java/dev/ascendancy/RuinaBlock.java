package dev.ascendancy;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Ruina del templo: ahí esperan las cosas perdidas al morir. No se puede romper. */
public class RuinaBlock extends Block {
    public RuinaBlock() {
        super(AbstractBlock.Settings.create().strength(-1.0f, 3600000.0f).luminance(s -> 7).sounds(BlockSoundGroup.STONE));
    }

    @Override
    protected ActionResult onUse(BlockState estado, World mundo, BlockPos pos, PlayerEntity jugador, BlockHitResult golpe) {
        if (jugador instanceof ServerPlayerEntity j) {
            Personajes.recuperar(j);
        }
        return ActionResult.success(mundo.isClient);
    }
}
