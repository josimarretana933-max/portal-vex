package dev.ascendancy;

import net.fabricmc.api.ModInitializer;

public class Ascendancy implements ModInitializer {
    public static final String ID = "ascendancy";

    @Override
    public void onInitialize() {
        Contenido.registrar();
        Mobs.registrar();
        Mineria.registrar();
        Personajes.registrar();
        Combate.registrar();
        Atrapado.registrar();
        Npc.registrar();
    }
}
