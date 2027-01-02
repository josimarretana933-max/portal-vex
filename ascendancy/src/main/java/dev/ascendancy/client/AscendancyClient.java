package dev.ascendancy.client;

import dev.ascendancy.Red;
import dev.ascendancy.Npc;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import dev.ascendancy.Contenido;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AscendancyClient implements ClientModInitializer {
    private static boolean vista = false;

    @Override
    public void onInitializeClient() {
        KeyBinding cambiar = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ascendancy.cambiar", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "itemGroup.ascendancy"));
        KeyBinding clavar = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ascendancy.plant_shield", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "itemGroup.ascendancy"));
        ClientTickEvents.END_CLIENT_TICK.register(cliente -> {
            while (clavar.wasPressed()) {
                if (cliente.player != null && Estado.desmayo <= 0) {
                    ClientPlayNetworking.send(new Red.Clavar());
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Red.Estado.ID, (paquete, contexto) -> {
            Estado.activo = paquete.activo();
            Estado.resistencia = paquete.resistencia();
            Estado.carga = paquete.carga();
            Estado.agotado = paquete.agotado();
            Estado.desmayo = paquete.desmayo();
        });
        ClientPlayNetworking.registerGlobalReceiver(Red.Transicion.ID, (paquete, contexto) -> Transicion.empezar());
        ClientPlayNetworking.registerGlobalReceiver(Red.Lista.ID, (paquete, contexto) -> {
            Estado.vidas = new float[]{paquete.v0(), paquete.v1(), paquete.v2()};
            Estado.resistencias = new float[]{paquete.r0(), paquete.r1(), paquete.r2()};
        });
        ClientPlayNetworking.registerGlobalReceiver(Red.Desmayos.ID, (paquete, contexto) ->
                Estado.desmayos = new int[]{paquete.a(), paquete.b(), paquete.c()});
        ClientTickEvents.START_CLIENT_TICK.register(cliente -> {
            if (cliente.player == null || Estado.desmayo <= 0) {
                return;
            }
            for (KeyBinding k : new KeyBinding[]{cliente.options.attackKey, cliente.options.useKey,
                    cliente.options.dropKey, cliente.options.inventoryKey, cliente.options.swapHandsKey}) {
                while (k.wasPressed()) {
                    // Desmayado: la tecla se descarta.
                }
                k.setPressed(false);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Red.Cuerpo.ID, (paquete, contexto) -> {
            Estado.pierna = paquete.pierna();
            Estado.cordura = paquete.cordura();
        });
        ClientTickEvents.END_CLIENT_TICK.register(cliente -> {
            if (cliente.player == null || cliente.world == null) {
                return;
            }
            if (cliente.currentScreen instanceof DeathScreen && !cliente.world.getLevelProperties().isHardcore()) {
                cliente.setScreen(new Muerte());
            }
            Cordura.tick(cliente);
        });
        EntityRendererRegistry.register(Contenido.VISION, VisionRenderer::new);
        Npc.TIPOS.forEach(tipo -> EntityRendererRegistry.register(tipo, NpcRenderer::new));
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((tipo, renderer, ayuda, contexto) -> {
            if (renderer instanceof PlayerEntityRenderer jugador) {
                ayuda.register(new Voxel<>(jugador, e -> Voxel.protagonista()) {
                    @Override
                    public void render(net.minecraft.client.util.math.MatrixStack m, net.minecraft.client.render.VertexConsumerProvider b,
                                       int luz, net.minecraft.client.network.AbstractClientPlayerEntity e, float a1, float a2, float a3,
                                       float a4, float a5, float a6) {
                        if (e == MinecraftClient.getInstance().player) {
                            super.render(m, b, luz, e, a1, a2, a3, a4, a5, a6);
                        }
                    }
                });
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Red.Dialogo.ID, (paquete, contexto) -> {
            if (contexto.client().world.getEntityById(paquete.entidad()) instanceof Npc n) {
                contexto.client().setScreen(new DialogoPantalla(n, paquete.golpe()));
            }
        });
        Preso.registrar();
        // Golpear una alucinación la borra; el servidor no se entera.
        AttackEntityCallback.EVENT.register((jugador, mundo, mano, objetivo, golpe) -> {
            if (mundo.isClient && objetivo instanceof Falso.Marca) {
                Falso.desvanecer(objetivo);
                return ActionResult.FAIL;
            }
            return ActionResult.PASS;
        });
        HudRenderCallback.EVENT.register((dibujo, tiempo) -> Hud.dibujar(dibujo));
        ClientTickEvents.END_CLIENT_TICK.register(cliente -> {
            Transicion.tick(cliente);
            if (cliente.player == null) {
                return;
            }
            while (cambiar.wasPressed()) {
                if (cliente.currentScreen == null && !Transicion.activa()) {
                    ClientPlayNetworking.send(new Red.Pedir());
                    cliente.setScreen(new Selector(cambiar));
                }
            }
            if ((Estado.agotado || Estado.pierna > 0) && cliente.player.isSprinting()) {
                cliente.player.setSprinting(false);
            }
            // En supervivencia se usa el inventario propio; en creativo queda el original.
            if (cliente.currentScreen instanceof InventoryScreen && !cliente.player.isCreative()) {
                cliente.setScreen(new Inventario(cliente.player));
            }
        });
        ScreenEvents.AFTER_INIT.register((cliente, pantalla, ancho, alto) -> {
            if (!vista && pantalla instanceof TitleScreen && !Intro.terminada()) {
                vista = true;
                cliente.send(() -> cliente.setScreen(new IntroScreen(pantalla)));
            }
        });
    }
}
