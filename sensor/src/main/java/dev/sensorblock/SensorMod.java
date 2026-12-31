package dev.sensorblock;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class SensorMod implements ModInitializer {
    public static final Block SENSOR = new SensorBlock(AbstractBlock.Settings.create()
            .mapColor(MapColor.STONE_GRAY).strength(3f).requiresTool()
            .solidBlock((estado, mundo, pos) -> false));

    public static BlockEntityType<SensorBlockEntity> ENTIDAD;

    @Override
    public void onInitialize() {
        Identifier id = Identifier.of("sensorblock", "sensor_block");
        Registry.register(Registries.BLOCK, id, SENSOR);
        Item item = Registry.register(Registries.ITEM, id, new BlockItem(SENSOR, new Item.Settings()));
        ENTIDAD = Registry.register(Registries.BLOCK_ENTITY_TYPE, id,
                BlockEntityType.Builder.create(SensorBlockEntity::new, SENSOR).build(null));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.REDSTONE).register(g -> g.add(item));
    }
}
