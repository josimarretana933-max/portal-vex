package dev.ascendancy;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** La bola de la araña: quieto hasta que forcejees lo suficiente, o te va matando. */
public class Atrapado {
    private static final Identifier MOD = Identifier.of(Ascendancy.ID, "atrapado");

    private static class T {
        float fuerza;
        int rato;
    }

    private static final Map<UUID, T> PRESOS = new HashMap<>();
    private static final Map<UUID, Long> LIBRE_HASTA = new HashMap<>();

    public static void registrar() {
        PayloadTypeRegistry.playS2C().register(Red.Preso.ID, Red.Preso.CODEC);
        PayloadTypeRegistry.playS2C().register(Red.Levanta.ID, Red.Levanta.CODEC);
        PayloadTypeRegistry.playC2S().register(Red.Forcejeo.ID, Red.Forcejeo.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.Forcejeo.ID, (p, contexto) -> {
            ServerPlayerEntity j = contexto.player();
            T t = PRESOS.get(j.getUuid());
            if (t != null) {
                t.fuerza += 0.09f;
                if (t.fuerza >= 1) {
                    soltar(j);
                    LIBRE_HASTA.put(j.getUuid(), j.getWorld().getTime() + 100);
                } else {
                    ServerPlayNetworking.send(j, new Red.Preso(true, t.fuerza));
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((red, servidor) -> PRESOS.remove(red.player.getUuid()));
    }

    public static boolean es(ServerPlayerEntity j) {
        return PRESOS.containsKey(j.getUuid());
    }

    public static void atrapar(ServerPlayerEntity j) {
        if (j.isCreative() || j.isSpectator() || es(j)
                || j.getWorld().getTime() < LIBRE_HASTA.getOrDefault(j.getUuid(), 0L)) {
            return;
        }
        PRESOS.put(j.getUuid(), new T());
        fijar(j, EntityAttributes.GENERIC_MOVEMENT_SPEED, true);
        fijar(j, EntityAttributes.GENERIC_JUMP_STRENGTH, true);
        j.getWorld().playSound(null, j.getBlockPos(), SoundEvents.BLOCK_HONEY_BLOCK_PLACE, SoundCategory.HOSTILE, 1f, 0.7f);
        ServerPlayNetworking.send(j, new Red.Preso(true, 0));
    }

    private static void soltar(ServerPlayerEntity j) {
        PRESOS.remove(j.getUuid());
        fijar(j, EntityAttributes.GENERIC_MOVEMENT_SPEED, false);
        fijar(j, EntityAttributes.GENERIC_JUMP_STRENGTH, false);
        ServerPlayNetworking.send(j, new Red.Preso(false, 0));
    }

    private static void fijar(ServerPlayerEntity j, RegistryEntry<EntityAttribute> atributo, boolean poner) {
        EntityAttributeInstance i = j.getAttributeInstance(atributo);
        if (i == null) {
            return;
        }
        i.removeModifier(MOD);
        if (poner) {
            i.addTemporaryModifier(new EntityAttributeModifier(MOD, -1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    public static void tick(ServerWorld mundo) {
        for (ServerPlayerEntity j : mundo.getPlayers()) {
            T t = PRESOS.get(j.getUuid());
            if (t == null) {
                continue;
            }
            if (!j.isAlive() || j.isCreative() || j.isSpectator()) {
                soltar(j);
                continue;
            }
            t.fuerza = Math.max(0, t.fuerza - 0.007f);
            if (++t.rato > 40 && t.rato % 20 == 0) {
                j.damage(mundo.getDamageSources().magic(), 1);
            }
            if (t.rato % 4 == 0) {
                ServerPlayNetworking.send(j, new Red.Preso(true, t.fuerza));
            }
        }
    }
}
