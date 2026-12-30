package dev.anillosmundo;

import com.mojang.serialization.Codec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MushroomBlock;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;

/** Seta gigante tan alta como los pinos. */
public class SetaGigante extends Feature<DefaultFeatureConfig> {
    private final boolean roja;

    public SetaGigante(Codec<DefaultFeatureConfig> codec, boolean roja) {
        super(codec);
        this.roja = roja;
    }

    private static boolean libre(BlockState s) {
        return s.isAir() || s.isIn(BlockTags.LEAVES) || s.isReplaceable() && s.getFluidState().isEmpty();
    }

    @Override
    public boolean generate(FeatureContext<DefaultFeatureConfig> ctx) {
        StructureWorldAccess mundo = ctx.getWorld();
        BlockPos base = ctx.getOrigin();
        Random azar = ctx.getRandom();
        BlockState suelo = mundo.getBlockState(base.down());
        if (!suelo.isIn(BlockTags.DIRT) && !suelo.isOf(Blocks.MYCELIUM)) return false;
        int altura = 8 + azar.nextInt(7);
        int radio = 3 + azar.nextInt(2);
        if (base.getY() + altura + 2 >= mundo.getTopY()) return false;
        for (int y = 0; y < altura; y++) {
            if (!libre(mundo.getBlockState(base.up(y)))) return false;
        }

        BlockState tallo = Blocks.MUSHROOM_STEM.getDefaultState()
                .with(MushroomBlock.UP, false).with(MushroomBlock.DOWN, false);
        for (int y = 0; y < altura; y++) setBlockState(mundo, base.up(y), tallo);

        BlockState copa = (roja ? Blocks.RED_MUSHROOM_BLOCK : Blocks.BROWN_MUSHROOM_BLOCK)
                .getDefaultState().with(MushroomBlock.DOWN, false);
        int capas = roja ? 4 : 1;
        for (int capa = 0; capa < capas; capa++) {
            // roja: cupula hueca; cafe: sombrero plano
            int r = !roja ? radio + 1 : capa == 3 ? radio - 1 : radio;
            int y = roja ? altura - 3 + capa : altura;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > r + 0.4) continue;
                    if (roja && capa < 3 && d < r - 1.0) continue;
                    BlockPos p = base.add(x, y, z);
                    if (libre(mundo.getBlockState(p))) setBlockState(mundo, p, copa);
                }
            }
        }
        return true;
    }
}
