package dev.ascendancy.client;

import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;

/** Copia en el cliente de lo que manda el servidor. */
public class Estado {
    public static int activo = 0;
    public static float resistencia = 100;
    public static float carga = 0;
    public static boolean agotado = false;

    public static float[] vidas = {1, 1, 1};
    public static float[] resistencias = {1, 1, 1};

    private static final String[] SKINS = {"aventurero", "guerrera", "erudito"};

    public static Identifier textura(int i) {
        return Identifier.of("ascendancy", "textures/skin/" + SKINS[i] + ".png");
    }

    public static SkinTextures skin() {
        return new SkinTextures(textura(activo), null, null, null, SkinTextures.Model.WIDE, true);
    }
}
