package dev.anillosmundo.cliente;

import dev.anillosmundo.Red;
import dev.anillosmundo.Santuario;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class AnillosCliente implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(Santuario.CABALLERO, CaballeroRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(Red.Dialogo.ID,
                (p, ctx) -> ctx.client().setScreen(new PantallaDialogo(p)));
    }
}
