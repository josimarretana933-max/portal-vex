package dev.anillosmundo;

import com.mojang.serialization.MapCodec;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Optional;

public class AnilloEstructura extends Structure {
    public static final MapCodec<AnilloEstructura> CODEC = createCodec(AnilloEstructura::new);

    public AnilloEstructura(Structure.Config config) {
        super(config);
    }

    @Override
    protected Optional<StructurePosition> getStructurePosition(Context ctx) {
        int x = ctx.chunkPos().getCenterX(), z = ctx.chunkPos().getCenterZ();
        RegistryEntry<Biome> b = ctx.biomeSource().getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(63),
                BiomeCoords.fromBlock(z), ctx.noiseConfig().getMultiNoiseSampler());
        int estilo;
        if (b.matchesKey(BiomeKeys.WARM_OCEAN)) estilo = 1;
        else if (b.matchesKey(BiomeKeys.LUKEWARM_OCEAN) || b.matchesKey(BiomeKeys.DEEP_LUKEWARM_OCEAN)) estilo = 2;
        else if (b.matchesKey(BiomeKeys.COLD_OCEAN) || b.matchesKey(BiomeKeys.DEEP_COLD_OCEAN)) estilo = 3;
        else if (b.matchesKey(BiomeKeys.FROZEN_OCEAN) || b.matchesKey(BiomeKeys.DEEP_FROZEN_OCEAN)) estilo = 4;
        else estilo = 0;
        boolean profundo = b.matchesKey(BiomeKeys.DEEP_OCEAN) || b.matchesKey(BiomeKeys.DEEP_LUKEWARM_OCEAN)
                || b.matchesKey(BiomeKeys.DEEP_COLD_OCEAN) || b.matchesKey(BiomeKeys.DEEP_FROZEN_OCEAN);
        boolean ejeX = ctx.random().nextBoolean();
        int semilla = ctx.random().nextInt();
        BlockPos centro = new BlockPos(x, 63, z);
        return Optional.of(new StructurePosition(centro,
                col -> col.addPiece(new AnilloPieza(centro, estilo, profundo, ejeX, semilla))));
    }

    @Override
    public StructureType<?> getType() {
        return AnillosMundo.TIPO;
    }
}
