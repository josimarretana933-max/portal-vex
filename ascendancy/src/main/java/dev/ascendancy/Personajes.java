package dev.ascendancy;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.TypedActionResult;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Los tres protagonistas y su resistencia. */
public class Personajes {
    /** Momentos del cambio, en ticks: teletransporte, inicio de la bajada y final. */
    public static final int CAMBIO = 24;
    public static final int BAJADA = 36;
    public static final int FIN = 60;
    /** Desmayo por hambre: 2 minutos. Al despertar queda con 3 muslos. */
    private static final int DESMAYO = 2400;
    private static final int COMIDA_AL_DESPERTAR = 6;
    public static final String[] NOMBRES = {"Adventurer", "Warrior", "Scholar"};
    private static final Identifier CANSADO = Identifier.of(Ascendancy.ID, "cansado");
    private static final AttachmentType<NbtCompound> DATOS = AttachmentRegistry.<NbtCompound>builder()
            .persistent(NbtCompound.CODEC)
            .copyOnDeath()
            .buildAndRegister(Identifier.of(Ascendancy.ID, "personajes"));

    private static class Temporal {
        int quieto;
        int ultimoGolpe = -1000;
        int racha;
        /** Tick del cambio en curso, o -1. */
        int cambiando = -1;
        int destino;
        String enviado = "";
    }

    private static final Map<UUID, Temporal> TEMPORALES = new HashMap<>();

    private static Temporal temporal(ServerPlayerEntity j) {
        return TEMPORALES.computeIfAbsent(j.getUuid(), u -> new Temporal());
    }

    private static NbtCompound datos(ServerPlayerEntity j) {
        NbtCompound d = j.getAttachedOrCreate(DATOS, NbtCompound::new);
        if (!d.contains("res")) {
            d.putFloat("res", 100);
        }
        return d;
    }

    public static void registrar() {
        PayloadTypeRegistry.playS2C().register(Red.Estado.ID, Red.Estado.CODEC);
        PayloadTypeRegistry.playS2C().register(Red.Transicion.ID, Red.Transicion.CODEC);
        // Nadie recibe daño mientras la cámara está viajando.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entidad, fuente, cantidad) ->
                !(entidad instanceof ServerPlayerEntity j && (temporal(j).cambiando >= 0
                        || desmayado(j) && !fuente.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY))));
        PayloadTypeRegistry.playS2C().register(Red.Desmayos.ID, Red.Desmayos.CODEC);
        // Desmayado no se puede hacer nada.
        AttackBlockCallback.EVENT.register((jugador, mundo, mano, pos, lado) ->
                jugador instanceof ServerPlayerEntity j && desmayado(j) ? ActionResult.FAIL : ActionResult.PASS);
        UseBlockCallback.EVENT.register((jugador, mundo, mano, golpe) ->
                jugador instanceof ServerPlayerEntity j && desmayado(j) ? ActionResult.FAIL : ActionResult.PASS);
        UseEntityCallback.EVENT.register((jugador, mundo, mano, objetivo, golpe) ->
                jugador instanceof ServerPlayerEntity j && desmayado(j) ? ActionResult.FAIL : ActionResult.PASS);
        UseItemCallback.EVENT.register((jugador, mundo, mano) ->
                jugador instanceof ServerPlayerEntity j && desmayado(j)
                        ? TypedActionResult.fail(j.getStackInHand(mano)) : TypedActionResult.pass(ItemStack.EMPTY));
        PayloadTypeRegistry.playC2S().register(Red.Cambiar.ID, Red.Cambiar.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.Cambiar.ID, (paquete, contexto) ->
                cambiar(contexto.player(), paquete.destino()));
        PayloadTypeRegistry.playC2S().register(Red.Pedir.ID, Red.Pedir.CODEC);
        PayloadTypeRegistry.playS2C().register(Red.Lista.ID, Red.Lista.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.Pedir.ID, (paquete, contexto) -> listar(contexto.player()));
        ServerPlayConnectionEvents.JOIN.register((manejador, envio, servidor) -> temporal(manejador.player).enviado = "");
        ServerPlayConnectionEvents.DISCONNECT.register((manejador, servidor) -> TEMPORALES.remove(manejador.player.getUuid()));
        ServerPlayerEvents.AFTER_RESPAWN.register((viejo, nuevo, vivo) -> {
            NbtCompound d = datos(nuevo);
            if (!vivo) {
                d.putFloat("res", 100);
                d.putFloat("carga", 0);
                d.putBoolean("agotado", false);
                d.putInt("desmayo", 0);
            }
            temporal(nuevo).enviado = "";
        });
        AttackEntityCallback.EVENT.register((jugador, mundo, mano, objetivo, golpe) -> {
            if (jugador instanceof ServerPlayerEntity j && desmayado(j)) {
                return ActionResult.FAIL;
            }
            if (jugador instanceof ServerPlayerEntity j && objetivo instanceof LivingEntity
                    && j.getAttackCooldownProgress(0.5f) > 0.9f) {
                NbtCompound d = datos(j);
                d.putFloat("carga", Math.min(100, d.getFloat("carga") + 8));
            }
            return ActionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(servidor ->
                servidor.getPlayerManager().getPlayerList().forEach(Personajes::tick));
    }

    /** Se llama al recibir daño. Devuelve el daño final. */
    public static float golpe(ServerPlayerEntity j, float cantidad, boolean deAlguien) {
        if (cantidad <= 0 || j.isCreative()) {
            return cantidad;
        }
        NbtCompound d = datos(j);
        float total = d.getBoolean("agotado") ? cantidad * 1.25f : cantidad;
        if (deAlguien) {
            Temporal t = temporal(j);
            t.racha = j.age - t.ultimoGolpe < 100 ? t.racha + 1 : 1;
            t.ultimoGolpe = j.age;
            t.quieto = 0;
            d.putFloat("res", Math.max(0, d.getFloat("res") - (6 + 4 * (t.racha - 1))));
        }
        return total;
    }

    private static void tick(ServerPlayerEntity j) {
        NbtCompound d = datos(j);
        Temporal t = temporal(j);
        float res = d.getFloat("res");
        boolean agotado = d.getBoolean("agotado");

        if (j.isCreative() || j.isSpectator()) {
            res = 100;
        } else if (j.isSprinting() && !j.hasVehicle()) {
            res -= 0.35f;
            t.quieto = 0;
        } else if (j.isSwimming() || (j.isTouchingWater() && !j.isOnGround() && !j.hasVehicle())) {
            res -= 0.2f;
            t.quieto = 0;
        } else if (++t.quieto > 30) {
            res += 0.7f;
        }
        res = Math.max(0, Math.min(100, res));
        if (res <= 0) {
            agotado = true;
        } else if (res >= 20) {
            agotado = false;
        }
        d.putFloat("res", res);
        d.putBoolean("agotado", agotado);

        EntityAttributeInstance velocidad = j.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (velocidad != null) {
            if (agotado && !velocidad.hasModifier(CANSADO)) {
                velocidad.addTemporaryModifier(new EntityAttributeModifier(CANSADO, -0.25,
                        EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else if (!agotado && velocidad.hasModifier(CANSADO)) {
                velocidad.removeModifier(CANSADO);
            }
        }
        if (agotado && j.isSprinting()) {
            j.setSprinting(false);
        }

        if (t.cambiando >= 0) {
            t.cambiando++;
            if (t.cambiando == CAMBIO) {
                if (j.isAlive() && !j.isSpectator()) {
                    relevar(j);
                }
            } else if (t.cambiando >= FIN) {
                t.cambiando = -1;
            }
        }

        int desmayo = d.getInt("desmayo");
        if (j.isCreative() || j.isSpectator()) {
            desmayo = 0;
        } else if (desmayo > 0) {
            if (--desmayo == 0) {
                j.getHungerManager().setFoodLevel(COMIDA_AL_DESPERTAR);
            }
        } else if (j.isAlive() && t.cambiando < 0 && j.getHungerManager().getFoodLevel() <= 0) {
            desmayo = DESMAYO;
            j.stopRiding();
            j.closeHandledScreen();
            j.setSprinting(false);
        }
        d.putInt("desmayo", desmayo);
        int segundos = (desmayo + 19) / 20;

        int activo = d.getInt("activo");
        String clave = activo + " " + (int) res + " " + (int) d.getFloat("carga") + " " + agotado + " " + segundos;
        if (!clave.equals(t.enviado) && ServerPlayNetworking.canSend(j, Red.Estado.ID)) {
            ServerPlayNetworking.send(j, new Red.Estado(activo, res, d.getFloat("carga"), agotado, segundos));
            t.enviado = clave;
        }
    }

    /** Se puede pedir en cualquier momento, también en pleno combate. */
    private static boolean desmayado(ServerPlayerEntity j) {
        return datos(j).getInt("desmayo") > 0;
    }

    private static int restante(ServerPlayerEntity j, NbtCompound p) {
        long pasado = j.server.getOverworld().getTime() - p.getLong("guardado");
        return (int) Math.max(0, p.getInt("desmayo") - pasado);
    }

    private static void listar(ServerPlayerEntity j) {
        NbtCompound d = datos(j);
        float[] vida = {1, 1, 1};
        float[] res = {1, 1, 1};
        for (int i = 0; i < NOMBRES.length; i++) {
            if (i == d.getInt("activo")) {
                vida[i] = j.getHealth() / j.getMaxHealth();
                res[i] = d.getFloat("res") / 100;
            } else if (d.contains("p" + i)) {
                NbtCompound p = d.getCompound("p" + i);
                vida[i] = p.getFloat("salud") / j.getMaxHealth();
                res[i] = p.getFloat("res") / 100;
            }
        }
        int[] seg = new int[3];
        for (int i = 0; i < NOMBRES.length; i++) {
            int ticks = i == d.getInt("activo") ? d.getInt("desmayo") : restante(j, d.getCompound("p" + i));
            seg[i] = (ticks + 19) / 20;
        }
        ServerPlayNetworking.send(j, new Red.Desmayos(seg[0], seg[1], seg[2]));
        ServerPlayNetworking.send(j, new Red.Lista(vida[0], vida[1], vida[2], res[0], res[1], res[2]));
    }

    private static void cambiar(ServerPlayerEntity j, int destino) {
        Temporal t = temporal(j);
        if (!j.isAlive() || j.isSpectator() || j.isSleeping() || t.cambiando >= 0
                || destino < 0 || destino >= NOMBRES.length || destino == datos(j).getInt("activo")
                || !ServerPlayNetworking.canSend(j, Red.Transicion.ID)) {
            return;
        }
        t.cambiando = 0;
        t.destino = destino;
        ServerPlayNetworking.send(j, new Red.Transicion());
    }

    private static void relevar(ServerPlayerEntity j) {
        Temporal t = temporal(j);
        t.racha = 0;
        j.closeHandledScreen();
        NbtCompound d = datos(j);
        int actual = d.getInt("activo");
        int nuevo = t.destino;
        j.stopRiding();
        d.put("p" + actual, guardar(j, d));
        cargar(j, d, d.getCompound("p" + nuevo), d.contains("p" + nuevo));
        d.remove("p" + nuevo);
        d.putInt("activo", nuevo);
        t.enviado = "";
    }

    private static NbtCompound guardar(ServerPlayerEntity j, NbtCompound d) {
        NbtCompound p = new NbtCompound();
        p.put("inv", j.getInventory().writeNbt(new NbtList()));
        p.putInt("sel", j.getInventory().selectedSlot);
        p.putFloat("salud", j.getHealth());
        NbtCompound comida = new NbtCompound();
        j.getHungerManager().writeNbt(comida);
        p.put("comida", comida);
        p.putString("dim", j.getServerWorld().getRegistryKey().getValue().toString());
        p.putDouble("x", j.getX());
        p.putDouble("y", j.getY());
        p.putDouble("z", j.getZ());
        p.putFloat("yaw", j.getYaw());
        p.putFloat("pitch", j.getPitch());
        p.putInt("nivel", j.experienceLevel);
        p.putFloat("progreso", j.experienceProgress);
        p.putInt("xp", j.totalExperience);
        NbtList efectos = new NbtList();
        for (StatusEffectInstance e : j.getStatusEffects()) {
            efectos.add(e.writeNbt());
        }
        p.put("efectos", efectos);
        p.putInt("fuego", j.getFireTicks());
        p.putFloat("caida", j.fallDistance);
        p.putFloat("res", d.getFloat("res"));
        p.putFloat("carga", d.getFloat("carga"));
        // El desmayo sigue contando aunque se juegue con otro.
        p.putInt("desmayo", d.getInt("desmayo"));
        p.putLong("guardado", j.server.getOverworld().getTime());
        return p;
    }

    private static void cargar(ServerPlayerEntity j, NbtCompound d, NbtCompound p, boolean existe) {
        j.clearStatusEffects();
        j.getInventory().readNbt(p.getList("inv", NbtElement.COMPOUND_TYPE));
        int sel = p.getInt("sel");
        j.getInventory().selectedSlot = sel;
        j.networkHandler.sendPacket(new UpdateSelectedSlotS2CPacket(sel));

        NbtCompound comida = p.getCompound("comida");
        if (!existe) {
            comida.putInt("foodLevel", 20);
            comida.putFloat("foodSaturationLevel", 5);
            comida.putFloat("foodExhaustionLevel", 0);
            comida.putInt("foodTickTimer", 0);
        }
        j.getHungerManager().readNbt(comida);

        // Un protagonista que aún no se ha usado empieza en el punto de aparición.
        ServerWorld mundo = j.server.getOverworld();
        double x;
        double y;
        double z;
        float yaw = 0;
        float pitch = 0;
        if (existe) {
            ServerWorld guardado = j.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(p.getString("dim"))));
            if (guardado != null) {
                mundo = guardado;
            }
            x = p.getDouble("x");
            y = p.getDouble("y");
            z = p.getDouble("z");
            yaw = p.getFloat("yaw");
            pitch = p.getFloat("pitch");
        } else {
            BlockPos inicio = mundo.getSpawnPos();
            mundo.getChunk(inicio);
            x = inicio.getX() + 0.5;
            y = mundo.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, inicio.getX(), inicio.getZ());
            z = inicio.getZ() + 0.5;
        }
        j.teleport(mundo, x, y, z, yaw, pitch);
        j.fallDistance = p.getFloat("caida");
        j.setFireTicks(p.getInt("fuego"));
        j.setAir(j.getMaxAir());

        j.experienceProgress = p.getFloat("progreso");
        j.totalExperience = p.getInt("xp");
        j.setExperienceLevel(p.getInt("nivel"));
        NbtList efectos = p.getList("efectos", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < efectos.size(); i++) {
            StatusEffectInstance e = StatusEffectInstance.fromNbt(efectos.getCompound(i));
            if (e != null) {
                j.addStatusEffect(e);
            }
        }
        j.setHealth(existe ? p.getFloat("salud") : j.getMaxHealth());
        d.putFloat("res", existe ? p.getFloat("res") : 100);
        d.putFloat("carga", p.getFloat("carga"));
        d.putBoolean("agotado", false);
        int desmayo = restante(j, p);
        if (desmayo == 0 && p.getInt("desmayo") > 0) {
            j.getHungerManager().setFoodLevel(COMIDA_AL_DESPERTAR);
        }
        d.putInt("desmayo", desmayo);
        j.playerScreenHandler.syncState();
    }
}
