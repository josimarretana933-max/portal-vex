package dev.sensorblock;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.model.ForwardingBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;

import java.util.function.Supplier;

public class SensorCliente implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlock(SensorMod.SENSOR, RenderLayer.getCutoutMipped());
        // pasto y similares conservan su color de bioma
        ColorProviderRegistry.BLOCK.register((estado, vista, pos, tinte) -> {
            if (vista != null && pos != null && vista.getBlockEntityRenderData(pos) instanceof BlockState copia) {
                return MinecraftClient.getInstance().getBlockColors().getColor(copia, vista, pos, tinte);
            }
            return -1;
        }, SensorMod.SENSOR);
        Identifier id = Identifier.of("sensorblock", "sensor_block");
        ModelLoadingPlugin.register(plugin -> plugin.modifyModelAfterBake().register((modelo, ctx) ->
                modelo != null && ctx.topLevelId() != null && ctx.topLevelId().id().equals(id)
                        ? new Camuflado(modelo) : modelo));
    }

    private static class Camuflado extends ForwardingBakedModel {
        Camuflado(BakedModel base) {
            wrapped = base;
        }

        @Override
        public boolean isVanillaAdapter() {
            return false;
        }

        @Override
        public void emitBlockQuads(BlockRenderView vista, BlockState estado, BlockPos pos,
                                   Supplier<Random> azar, RenderContext contexto) {
            if (vista.getBlockEntityRenderData(pos) instanceof BlockState copia) {
                BakedModel otro = MinecraftClient.getInstance().getBlockRenderManager().getModel(copia);
                ((FabricBakedModel) otro).emitBlockQuads(vista, copia, pos, azar, contexto);
            } else {
                super.emitBlockQuads(vista, estado, pos, azar, contexto);
            }
        }
    }
}
