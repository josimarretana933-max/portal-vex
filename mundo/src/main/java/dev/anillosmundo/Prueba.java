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
        BlockPos o = ctx.getAbsolutePos(BlockPos.ORIGIN).add(0, 10, 300);
        for (int dx = -48; dx <= 48; dx += 16) for (int dz = -48; dz <= 48; dz += 16) world.getChunk((o.getX() + dx) >> 4, (o.getZ() + dz) >> 4);
        var dir = net.minecraft.util.math.Direction.SOUTH;
        Construccion.construir(world, o, dir);
        int cofres = 0, sellados = 0;
        for (BlockPos p : BlockPos.iterate(o.add(-14, 0, -12), o.add(14, 26, 28))) {
            var st = world.getBlockState(p);
            if (st.isOf(net.minecraft.block.Blocks.CHEST)) {
                cofres++;
                var cofre = (net.minecraft.block.entity.LootableContainerBlockEntity) world.getBlockEntity(p);
                cofre.getStack(0); // genera el botin
            }
            if (st.isOf(Santuario.PUERTA)) sellados++;
        }
        System.out.println("PRUEBA santuario cofres=" + cofres + " puerta=" + sellados + " llave=" + new net.minecraft.item.ItemStack(Santuario.LLAVE));
        for (int dia = 0; dia < 50; dia++) Misiones.delDia(99L, dia);
        System.out.println("PRUEBA OK");
        ctx.complete();
    }
}
