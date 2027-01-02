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
import net.minecraft.item.Item;
import net.minecraft.text.Text;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.GameRules;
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
    /** Caída con este daño o más: pierna rota durante 3 minutos. */
    private static final float DANO_QUE_ROMPE = 6;
    private static final int PIERNA_ROTA = 3600;
    /** Tres días sin dormir; después la cordura se gasta en un día. */
    private static final int AGUANTE_SIN_DORMIR = 72000;
    private static final int PRECIO_BRONCE = 30;
    private static final Identifier COJO = Identifier.of(Ascendancy.ID, "cojo");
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
        boolean enRuina;
        String cuerpo = "";
        long hora = -1;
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
        PayloadTypeRegistry.playS2C().register(Red.Cuerpo.ID, Red.Cuerpo.CODEC);
        PayloadTypeRegistry.playC2S().register(Red.Despertar.ID, Red.Despertar.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.Despertar.ID, (paquete, contexto) ->
                temporal(contexto.player()).enRuina = paquete.ruina());
        // Al morir, las cosas se guardan para la ruina en vez de caer al suelo.
        ServerLivingEntityEvents.ALLOW_DEATH.register((entidad, fuente, cantidad) -> {
            if (entidad instanceof ServerPlayerEntity j) {
                perderCosas(j);
            }
            return true;
        });
        PayloadTypeRegistry.playC2S().register(Red.Pedir.ID, Red.Pedir.CODEC);
        PayloadTypeRegistry.playS2C().register(Red.Lista.ID, Red.Lista.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.Pedir.ID, (paquete, contexto) -> listar(contexto.player()));
        ServerPlayConnectionEvents.JOIN.register((manejador, envio, servidor) -> {
            temporal(manejador.player).enviado = "";
            temporal(manejador.player).cuerpo = "";
        });
        ServerPlayConnectionEvents.DISCONNECT.register((manejador, servidor) -> TEMPORALES.remove(manejador.player.getUuid()));
        ServerPlayerEvents.AFTER_RESPAWN.register((viejo, nuevo, vivo) -> {
            NbtCompound d = datos(nuevo);
            if (!vivo) {
                d.putFloat("res", 100);
                d.putFloat("carga", 0);
                d.putBoolean("agotado", false);
                d.putInt("desmayo", 0);
                d.putInt("pierna", 0);
                d.putInt("despierto", 0);
                d.putFloat("cordura", 100);
                avisarRuina(nuevo, d);
            }
            temporal(nuevo).enviado = "";
            temporal(nuevo).cuerpo = "";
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
    public static float golpe(ServerPlayerEntity j, float cantidad, boolean deAlguien, boolean caida) {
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
        if (caida && total >= DANO_QUE_ROMPE) {
            d.putInt("pierna", PIERNA_ROTA);
            j.sendMessage(Text.translatable("message.ascendancy.broken_leg"), true);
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

        cuerpo(j, d, t);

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

    private static void modificar(ServerPlayerEntity j, RegistryEntry<EntityAttribute> atributo, double valor, boolean activo) {
        EntityAttributeInstance a = j.getAttributeInstance(atributo);
        if (a == null) {
            return;
        }
        if (activo && !a.hasModifier(COJO)) {
            a.addTemporaryModifier(new EntityAttributeModifier(COJO, valor, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (!activo && a.hasModifier(COJO)) {
            a.removeModifier(COJO);
        }
    }

    /** Pierna rota y cordura. */
    private static void cuerpo(ServerPlayerEntity j, NbtCompound d, Temporal t) {
        boolean libre = j.isCreative() || j.isSpectator();
        int pierna = libre ? 0 : Math.max(0, d.getInt("pierna") - 1);
        d.putInt("pierna", pierna);
        modificar(j, EntityAttributes.GENERIC_MOVEMENT_SPEED, -0.4, pierna > 0);
        modificar(j, EntityAttributes.GENERIC_JUMP_STRENGTH, -0.25, pierna > 0);
        if (pierna > 0 && j.isSprinting()) {
            j.setSprinting(false);
        }

        // Se cuenta con la hora del mundo, así /time add también vale.
        long hora = j.server.getOverworld().getTimeOfDay();
        long avance = t.hora < 0 ? 0 : Math.max(0, hora - t.hora);
        t.hora = hora;
        int despierto = d.getInt("despierto");
        if (libre || j.getSleepTimer() >= 90) {
            despierto = 0;
        } else {
            despierto = (int) Math.min(AGUANTE_SIN_DORMIR + 24000L, despierto + avance);
        }
        float cordura = 100 - Math.max(0, despierto - AGUANTE_SIN_DORMIR) * 100f / 24000;
        float antes = d.contains("cordura") ? d.getFloat("cordura") : 100;
        if (antes >= 90 && cordura < 90) {
            j.sendMessage(Text.translatable("message.ascendancy.no_sleep"), true);
        }
        d.putInt("despierto", despierto);
        d.putFloat("cordura", cordura);

        int segundos = (pierna + 19) / 20;
        String clave = segundos + " " + (int) cordura;
        if (!clave.equals(t.cuerpo) && ServerPlayNetworking.canSend(j, Red.Cuerpo.ID)) {
            ServerPlayNetworking.send(j, new Red.Cuerpo(segundos, (int) cordura));
            t.cuerpo = clave;
        }
    }

    /** Todo se pierde, monedas incluidas: se queda esperando en la ruina. */
    private static void perderCosas(ServerPlayerEntity j) {
        if (j.getWorld().getGameRules().getBoolean(GameRules.KEEP_INVENTORY)) {
            return;
        }
        NbtCompound d = datos(j);
        String clave = "perdido" + d.getInt("activo");
        NbtList guardado = d.getList(clave, NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < j.getInventory().size(); i++) {
            ItemStack s = j.getInventory().getStack(i);
            if (!s.isEmpty()
                    && !EnchantmentHelper.hasAnyEnchantmentsWith(s, EnchantmentEffectComponentTypes.PREVENT_EQUIPMENT_DROP)) {
                guardado.add(s.encode(j.getRegistryManager()));
                j.getInventory().setStack(i, ItemStack.EMPTY);
            }
        }
        d.put(clave, guardado);
    }

    private static BlockPos ponerRuina(ServerPlayerEntity j, NbtCompound d) {
        ServerWorld mundo = j.server.getOverworld();
        if (d.contains("ruina")) {
            BlockPos guardada = BlockPos.fromLong(d.getLong("ruina"));
            if (mundo.getBlockState(guardada).isOf(Contenido.RUINA)) {
                return guardada;
            }
        }
        BlockPos inicio = mundo.getSpawnPos().add(3, 0, 0);
        mundo.getChunk(inicio);
        BlockPos pos = new BlockPos(inicio.getX(),
                mundo.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, inicio.getX(), inicio.getZ()), inicio.getZ());
        mundo.setBlockState(pos, Contenido.RUINA.getDefaultState());
        d.putLong("ruina", pos.asLong());
        return pos;
    }

    private static void avisarRuina(ServerPlayerEntity j, NbtCompound d) {
        Temporal t = temporal(j);
        BlockPos pos = ponerRuina(j, d);
        if (t.enRuina) {
            j.teleport(j.server.getOverworld(), pos.getX() - 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, -90, 0);
            t.enRuina = false;
        }
        if (!d.getList("perdido" + d.getInt("activo"), NbtElement.COMPOUND_TYPE).isEmpty()) {
            j.sendMessage(Text.translatable("message.ascendancy.ruins_at", pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    /** Paga 30 de bronce (o 1 de plata) y devuelve lo perdido. */
    public static void recuperar(ServerPlayerEntity j) {
        NbtCompound d = datos(j);
        String clave = "perdido" + d.getInt("activo");
        NbtList guardado = d.getList(clave, NbtElement.COMPOUND_TYPE);
        if (guardado.isEmpty()) {
            j.sendMessage(Text.translatable("message.ascendancy.nothing_lost"), true);
            return;
        }
        if (!cobrar(j, Contenido.BRONCE, PRECIO_BRONCE) && !cobrar(j, Contenido.PLATA, 1)) {
            j.sendMessage(Text.translatable("message.ascendancy.need_coins"), true);
            return;
        }
        for (int i = 0; i < guardado.size(); i++) {
            ItemStack.fromNbt(j.getRegistryManager(), guardado.getCompound(i))
                    .ifPresent(s -> j.getInventory().offerOrDrop(s));
        }
        d.remove(clave);
        j.sendMessage(Text.translatable("message.ascendancy.recovered"), true);
    }

    private static boolean cobrar(ServerPlayerEntity j, Item moneda, int cantidad) {
        int total = 0;
        for (int i = 0; i < j.getInventory().size(); i++) {
            ItemStack s = j.getInventory().getStack(i);
            total += s.isOf(moneda) ? s.getCount() : 0;
        }
        if (total < cantidad) {
            return false;
        }
        for (int i = 0; i < j.getInventory().size() && cantidad > 0; i++) {
            ItemStack s = j.getInventory().getStack(i);
            if (s.isOf(moneda)) {
                int quita = Math.min(cantidad, s.getCount());
                s.decrement(quita);
                cantidad -= quita;
            }
        }
        return true;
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
        if (Atrapado.es(j)) {
            return;
        }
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
        p.putInt("pierna", d.getInt("pierna"));
        p.putInt("despierto", d.getInt("despierto"));
        p.putFloat("cordura", d.contains("cordura") ? d.getFloat("cordura") : 100);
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
        d.putInt("pierna", (int) Math.max(0, p.getInt("pierna") - (j.server.getOverworld().getTime() - p.getLong("guardado"))));
        d.putInt("despierto", p.getInt("despierto"));
        d.putFloat("cordura", p.contains("cordura") ? p.getFloat("cordura") : 100);
        int desmayo = restante(j, p);
        if (desmayo == 0 && p.getInt("desmayo") > 0) {
            j.getHungerManager().setFoodLevel(COMIDA_AL_DESPERTAR);
        }
        d.putInt("desmayo", desmayo);
        j.playerScreenHandler.syncState();
    }
}
