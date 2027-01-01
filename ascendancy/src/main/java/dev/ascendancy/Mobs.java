package dev.ascendancy;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Quita los mobs descartados. Se eliminan al final del tick en que aparecen o se cargan. */
public class Mobs {
    private static final Set<EntityType<?>> QUITADOS = Set.of(
            EntityType.CREEPER, EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER,
            EntityType.ILLUSIONER, EntityType.VEX, EntityType.PHANTOM, EntityType.SLIME,
            EntityType.MAGMA_CUBE, EntityType.GHAST, EntityType.HOGLIN, EntityType.ZOGLIN,
            EntityType.STRIDER, EntityType.RAVAGER, EntityType.IRON_GOLEM, EntityType.BREEZE,
            EntityType.ZOMBIE_VILLAGER, EntityType.SHULKER);
    private static final List<Entity> PENDIENTES = new ArrayList<>();

    public static void registrar() {
        ServerEntityEvents.ENTITY_LOAD.register((entidad, mundo) -> {
            if (QUITADOS.contains(entidad.getType())) {
                PENDIENTES.add(entidad);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(servidor -> {
            if (PENDIENTES.isEmpty()) {
                return;
            }
            List<Entity> copia = new ArrayList<>(PENDIENTES);
            PENDIENTES.clear();
            copia.forEach(Entity::discard);
        });
    }
}
