package dev.ascendancy.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.TitleScreen;

public class AscendancyClient implements ClientModInitializer {
    private static boolean vista = false;

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((cliente, pantalla, ancho, alto) -> {
            if (!vista && pantalla instanceof TitleScreen) {
                vista = true;
                cliente.send(() -> cliente.setScreen(new IntroScreen(pantalla)));
            }
        });
    }
}
