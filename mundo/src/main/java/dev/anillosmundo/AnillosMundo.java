package dev.anillosmundo;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.biome.v1.ModificationPhase;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.PlacedFeature;
import net.minecraft.world.gen.structure.StructureType;

import java.util.LinkedHashMap;
import java.util.Map;

public class AnillosMundo implements ModInitializer {
    public static StructureType<AnilloEstructura> TIPO;
    public static StructurePieceType PIEZA;
    /** bioma vanilla -> {arboles que se quitan, cosas que se agregan (en orden fijo)} */
    private static final Map<String, String[]> CAMBIOS = new LinkedHashMap<>();

    static {
        CAMBIOS.put("plains", new String[]{"trees_plains","a_llanura","f_calidas","f_claras","f_frias","s_rara_r"});
        CAMBIOS.put("sunflower_plains", new String[]{"trees_plains","a_llanura","f_calidas","f_claras","f_frias","s_rara_c"});
        CAMBIOS.put("forest", new String[]{"trees_birch_and_oak","a_bosque_abedul","a_bosque_roble","f_calidas","f_claras","f_frias","s_bosque_c","s_bosque_r"});
        CAMBIOS.put("flower_forest", new String[]{"trees_flower_forest","a_florido_abedul","a_florido_roble","f_calidas","f_claras","f_frias","s_bosque_r"});
        CAMBIOS.put("birch_forest", new String[]{"trees_birch","a_abedul","f_calidas","f_claras","f_frias","s_bosque_c"});
        CAMBIOS.put("old_growth_birch_forest", new String[]{"birch_tall","a_abedul_viejo","f_calidas","f_claras","f_frias","s_bosque_r"});
        CAMBIOS.put("dark_forest", new String[]{"dark_forest_vegetation","a_oscuro","f_calidas","f_claras","f_frias","s_oscuro_c","s_oscuro_r"});
        CAMBIOS.put("jungle", new String[]{"trees_jungle","a_jungla","f_calidas","f_claras","f_frias","s_humeda_c","s_humeda_r"});
        CAMBIOS.put("sparse_jungle", new String[]{"trees_sparse_jungle","a_jungla_rala","f_calidas","f_claras","f_frias","s_humeda_c"});
        CAMBIOS.put("bamboo_jungle", new String[]{"bamboo_vegetation","a_bambu","s_humeda_r"});
        CAMBIOS.put("savanna", new String[]{"trees_savanna","a_sabana","f_calidas","f_claras","f_frias"});
        CAMBIOS.put("savanna_plateau", new String[]{"trees_savanna","a_sabana"});
        CAMBIOS.put("windswept_savanna", new String[]{"trees_windswept_savanna","a_sabana_viento"});
        CAMBIOS.put("swamp", new String[]{"trees_swamp","a_pantano","f_calidas","f_claras","f_frias","s_humeda_c"});
        CAMBIOS.put("mangrove_swamp", new String[]{"trees_mangrove","a_manglar","s_humeda_r"});
        CAMBIOS.put("meadow", new String[]{"trees_meadow","a_pradera","f_calidas","f_claras","f_frias"});
        CAMBIOS.put("windswept_hills", new String[]{"trees_windswept_hills","a_colina"});
        CAMBIOS.put("windswept_gravelly_hills", new String[]{"trees_windswept_hills","a_colina"});
        CAMBIOS.put("windswept_forest", new String[]{"trees_windswept_forest","a_colina_bosque","f_calidas","f_claras","f_frias"});
        CAMBIOS.put("wooded_badlands", new String[]{"trees_badlands","a_paramo"});
        CAMBIOS.put("cherry_grove", new String[]{"trees_cherry","a_cerezo","f_calidas","f_claras","f_frias"});
        CAMBIOS.put("river", new String[]{"trees_water","a_orilla","f_calidas","f_claras","f_frias"});
        CAMBIOS.put("frozen_river", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("deep_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("cold_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("deep_cold_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("frozen_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("deep_frozen_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("lukewarm_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("deep_lukewarm_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("warm_ocean", new String[]{"trees_water","a_orilla"});
        CAMBIOS.put("taiga", new String[]{"","f_calidas","f_claras","f_frias","s_bosque_c","s_bosque_r"});
        CAMBIOS.put("old_growth_pine_taiga", new String[]{"","f_calidas","f_claras","f_frias","s_bosque_c","s_bosque_r"});
        CAMBIOS.put("old_growth_spruce_taiga", new String[]{"","s_bosque_c","s_bosque_r"});
    }

    public static Identifier id(String nombre) {
        return Identifier.of("anillosmundo", nombre);
    }

    private static RegistryKey<PlacedFeature> clave(Identifier id) {
        return RegistryKey.of(RegistryKeys.PLACED_FEATURE, id);
    }

    @Override
    public void onInitialize() {
        Santuario.registrar();
        Registry.register(Registries.FEATURE, id("seta_roja"), new SetaGigante(DefaultFeatureConfig.CODEC, true));
        Registry.register(Registries.FEATURE, id("seta_cafe"), new SetaGigante(DefaultFeatureConfig.CODEC, false));
        TIPO = Registry.register(Registries.STRUCTURE_TYPE, id("anillo"), () -> AnilloEstructura.CODEC);
        PIEZA = Registry.register(Registries.STRUCTURE_PIECE, id("anillo"),
                (StructurePieceType) AnilloPieza::new);

        // Solo biomas "minecraft:", los de Biomes O' Plenty no se tocan
        BiomeModifications.create(id("quitar")).add(ModificationPhase.REMOVALS,
                BiomeSelectors.all(), (sel, ctx) -> {
                    String[] c = cambios(sel.getBiomeKey().getValue());
                    if (c != null && !c[0].isEmpty()) {
                        ctx.getGenerationSettings().removeFeature(clave(Identifier.ofVanilla(c[0])));
                    }
                });
        BiomeModifications.create(id("agregar")).add(ModificationPhase.ADDITIONS,
                BiomeSelectors.all(), (sel, ctx) -> {
                    String[] c = cambios(sel.getBiomeKey().getValue());
                    if (c == null) return;
                    for (int i = 1; i < c.length; i++) {
                        ctx.getGenerationSettings().addFeature(GenerationStep.Feature.VEGETAL_DECORATION, clave(id(c[i])));
                    }
                });
    }

    private static String[] cambios(Identifier bioma) {
        return bioma.getNamespace().equals("minecraft") ? CAMBIOS.get(bioma.getPath()) : null;
    }
}
