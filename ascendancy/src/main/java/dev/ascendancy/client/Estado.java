package dev.ascendancy.client;

import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;

/** Copia en el cliente de lo que manda el servidor. */
public class Estado {
    public static int activo = 0;
    public static float resistencia = 100;
    public static float carga = 0;
    public static boolean agotado = false;

    private static final String[] SKINS = {"aventurero", "guerrera", "erudito"};

    public static SkinTextures skin() {
        Identifier textura = Identifier.of("ascendancy", "textures/skin/" + SKINS[activo] + ".png");
        return new SkinTextures(textura, null, null, null, SkinTextures.Model.WIDE, true);
    }
}
