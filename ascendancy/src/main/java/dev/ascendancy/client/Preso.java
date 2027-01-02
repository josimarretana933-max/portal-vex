package dev.ascendancy.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.ascendancy.Red;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Lo que ve quien queda atrapado: la vista se cierra y aparece la barra espaciadora. */
public class Preso {
    public static boolean activo;
    private static float fuerza;
    private static int rato;
    private static int hundida;
    private static final Map<Integer, Long> LEVANTADAS = new HashMap<>();

    public static void registrar() {
        ClientPlayNetworking.registerGlobalReceiver(Red.Preso.ID, (p, contexto) -> {
            if (p.activo() && !activo) {
                rato = 0;
            }
            activo = p.activo();
            fuerza = p.fuerza();
        });
        ClientPlayNetworking.registerGlobalReceiver(Red.Levanta.ID, (p, contexto) -> {
            if (contexto.player().getWorld() != null) {
                LEVANTADAS.put(p.entidad(), contexto.player().getWorld().getTime());
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((red, cliente) -> {
            activo = false;
            LEVANTADAS.clear();
        });
        ClientTickEvents.START_CLIENT_TICK.register(cliente -> {
            hundida = Math.max(0, hundida - 1);
            rato = activo ? rato + 1 : 0;
            if (cliente.player == null) {
                return;
            }
            // Cada toque cuenta, aunque sea más rápido que un tick.
            while (cliente.options.jumpKey.wasPressed()) {
                if (activo && cliente.currentScreen == null) {
                    hundida = 3;
                    ClientPlayNetworking.send(new Red.Forcejeo());
                }
            }
        });
        HudRenderCallback.EVENT.register((d, t) -> dibujar(d));
    }

    /** De 0 a 1: cuánto tiene levantada la parte trasera esta araña. */
    public static float levantada(Entity araña, float delta) {
        Long desde = LEVANTADAS.get(araña.getId());
        if (desde == null) {
            return 0;
        }
        float t = araña.getWorld().getTime() - desde + delta;
        if (t > 35) {
            LEVANTADAS.remove(araña.getId());
            return 0;
        }
        return t < 18 ? t / 18 : t < 27 ? 1 : (35 - t) / 8;
    }

    private static void dibujar(DrawContext d) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!activo || mc.player == null || mc.player.isDead()) {
            return;
        }
        int w = d.getScaledWindowWidth();
        int h = d.getScaledWindowHeight();
        float cierre = Math.min(1, rato / 32f) * (1 - fuerza * 0.5f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        d.setShaderColor(1, 1, 1, cierre);
        d.drawTexture(Identifier.of("ascendancy", "textures/gui/web_vignette.png"), 0, 0, w, h, 0, 0, 256, 256, 256, 256);
        d.setShaderColor(1, 1, 1, 1);
        int latido = hundida == 0 && (rato / 5) % 2 == 0 ? 1 : 0;
        String tecla = hundida > 0 ? "key_down" : "key_up";
        int x = w / 2 - 80 + (hundida > 0 ? (rato % 2) * 4 - 2 : 0);
        Hud.imagen(d, tecla, x, h - 100 + latido, 160, 32);
        d.fill(w / 2 - 80, h - 62, w / 2 + 80, h - 57, 0xFF222222);
        d.fill(w / 2 - 79, h - 61, w / 2 - 79 + (int) (158 * Math.min(1, fuerza)), h - 58, 0xFF3DDC84);
        RenderSystem.disableBlend();
    }
}
