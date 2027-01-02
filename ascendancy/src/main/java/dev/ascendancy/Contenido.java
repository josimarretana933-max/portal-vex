package dev.ascendancy;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.GenerationStep;

import java.util.ArrayList;
import java.util.List;

public class Contenido {
    public static final Block RUINA = new RuinaBlock();
    public static final EntityType<VisionEntity> VISION = EntityType.Builder
            .<VisionEntity>create(VisionEntity::new, SpawnGroup.MISC)
            .dimensions(0.5f, 0.5f).disableSaving().disableSummon().build("vision");
    public static final Item TELA = new Item(new Item.Settings());
    private static final List<Item> TODOS = new ArrayList<>();
    public static Item FRAGMENTO;
    public static Item ORO;
    public static Item PLATA;
    public static Item BRONCE;
    private static Item icono;

    static Identifier id(String nombre) {
        return Identifier.of(Ascendancy.ID, nombre);
    }

    static Item alta(String nombre, Item item) {
        Registry.register(Registries.ITEM, id(nombre), item);
        TODOS.add(item);
        return item;
    }

    private static Item objeto(String nombre) {
        return alta(nombre, new Item(new Item.Settings()));
    }

    private static Item moneda(String nombre, boolean conNota) {
        return alta(nombre, new Item(new Item.Settings()) {
            @Override
            public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type) {
                if (conNota) {
                    tooltip.add(Text.translatable("tooltip.ascendancy." + nombre).formatted(Formatting.GRAY));
                }
            }
        });
    }

    private static void bloque(String nombre, Block base) {
        Block b = Registry.register(Registries.BLOCK, id(nombre), new Block(AbstractBlock.Settings.copy(base)));
        alta(nombre, new BlockItem(b, new Item.Settings()));
    }

    private static void mena(String nombre, boolean nether) {
        BiomeModifications.addFeature(
                nether ? BiomeSelectors.foundInTheNether() : BiomeSelectors.foundInOverworld(),
                GenerationStep.Feature.UNDERGROUND_ORES,
                RegistryKey.of(RegistryKeys.PLACED_FEATURE, id(nombre)));
    }

    public static void registrar() {
        Registry.register(Registries.ENTITY_TYPE, id("vision"), VISION);
        Registry.register(Registries.BLOCK, id("temple_ruin"), RUINA);
        Registry.register(Registries.ITEM, id("temple_ruin"), new BlockItem(RUINA, new Item.Settings()));
        ORO = moneda("gold_coin", false);
        icono = ORO;
        PLATA = moneda("silver_coin", true);
        BRONCE = moneda("bronze_coin", true);
        bloque("silver_ore", Blocks.IRON_ORE);
        bloque("deepslate_silver_ore", Blocks.DEEPSLATE_IRON_ORE);
        bloque("bronze_ore", Blocks.IRON_ORE);
        bloque("deepslate_bronze_ore", Blocks.DEEPSLATE_IRON_ORE);
        bloque("ruby_ore", Blocks.NETHER_QUARTZ_ORE);
        objeto("raw_silver");
        objeto("raw_bronze");
        objeto("silver_ingot");
        objeto("bronze_ingot");
        objeto("ruby");
        FRAGMENTO = objeto("stone_fragment");
        Registry.register(Registries.ITEM, id("web_ball"), TELA);

        mena("silver_ore", false);
        mena("bronze_ore", false);
        mena("ruby_ore", true);

        Registry.register(Registries.ITEM_GROUP, id("ascendancy"), FabricItemGroup.builder()
                .displayName(Text.translatable("itemGroup.ascendancy"))
                .icon(() -> new ItemStack(icono))
                .entries((contexto, entradas) -> TODOS.forEach(entradas::add))
                .build());
    }
}
