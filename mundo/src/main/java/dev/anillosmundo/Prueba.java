package dev.anillosmundo;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.feature.util.PlacedFeatureIndexer;

public class Prueba implements FabricGameTest {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void probar(TestContext ctx) {
        var world = ctx.getWorld();
        var reg = world.getRegistryManager();
        var biomas = reg.get(RegistryKeys.BIOME).streamEntries().toList();
        // lanza "Feature order cycle" si el orden es incompatible
        PlacedFeatureIndexer.collectIndexedFeatures(biomas, b -> b.value().getGenerationSettings().getFeatures(), true);
        for (var b : biomas) {
            if (b.registryKey().getValue().getPath().equals("forest")) {
                b.value().getGenerationSettings().getFeatures().forEach(l -> l.forEach(f ->
                        System.out.println("PRUEBA forest " + f.getKey().map(k -> k.getValue().toString()).orElse("?"))));
            }
        }
        if (!reg.get(RegistryKeys.STRUCTURE).containsId(AnillosMundo.id("anillo"))) throw new AssertionError("sin anillo");
        BlockPos c = ctx.getAbsolutePos(BlockPos.ORIGIN).add(200, 0, 200);
        for (int estilo = 0; estilo < 5; estilo++) {
            var pieza = new AnilloPieza(c.add(estilo * 100, 0, 0), estilo, estilo % 2 == 0, true, 1234);
            BlockBox caja = pieza.getBoundingBox();
            pieza.generate(world, world.getStructureAccessor(), world.getChunkManager().getChunkGenerator(),
                    world.random, caja, new ChunkPos(c), c);
        }
        System.out.println("PRUEBA OK");
        ctx.complete();
    }
}
