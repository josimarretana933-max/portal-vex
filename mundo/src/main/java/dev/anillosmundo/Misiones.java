package dev.anillosmundo;

import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Tres misiones por dia de Minecraft. Al completar el dia 50 se entrega la llave. */
public final class Misiones {
    private static final int DIAS = 50;

    record Mision(Item item, EntityType<?> mob, int cantidad) {
        Text texto() {
            return mob != null ? Text.literal("Derrota " + cantidad + " × ").append(mob.getName())
                    : Text.literal("Entrega " + cantidad + " × ").append(item.getName());
        }
    }

    // tres niveles de dificultad
    private static final Item[][] ITEMS = {
        {Items.OAK_LOG, Items.COBBLESTONE, Items.WHEAT, Items.COAL, Items.DANDELION, Items.BREAD, Items.WHITE_WOOL, Items.SPRUCE_LOG, Items.EGG},
        {Items.IRON_INGOT, Items.ROTTEN_FLESH, Items.BONE, Items.STRING, Items.LEATHER, Items.COOKED_BEEF, Items.COPPER_INGOT, Items.REDSTONE, Items.PUMPKIN},
        {Items.GOLD_INGOT, Items.LAPIS_LAZULI, Items.GUNPOWDER, Items.EMERALD, Items.OBSIDIAN, Items.ENDER_PEARL, Items.AMETHYST_SHARD, Items.GOLDEN_CARROT, Items.DIAMOND}
    };
    private static final int[][] CANTIDADES = {
        {24, 48, 20, 16, 10, 8, 8, 24, 8},
        {10, 20, 16, 12, 8, 12, 20, 24, 8},
        {12, 20, 12, 6, 8, 4, 16, 12, 3}
    };
    private static final EntityType<?>[] MOBS = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER};

    public static class Progreso extends PersistentState {
        final NbtCompound jugadores = new NbtCompound();

        @Override
        public NbtCompound writeNbt(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            n.put("jugadores", jugadores);
            return n;
        }

        static Progreso leer(NbtCompound n, RegistryWrapper.WrapperLookup l) {
            Progreso p = new Progreso();
            NbtCompound j = n.getCompound("jugadores");
            for (String k : j.getKeys()) p.jugadores.put(k, j.getCompound(k));
            return p;
        }
    }

    private static final PersistentState.Type<Progreso> TIPO =
            new PersistentState.Type<>(Progreso::new, Progreso::leer, DataFixTypes.LEVEL);

    private static Progreso todo(ServerPlayerEntity j) {
        return j.getServer().getOverworld().getPersistentStateManager().getOrCreate(TIPO, "anillos_misiones");
    }

    private static NbtCompound datos(ServerPlayerEntity j) {
        NbtCompound t = todo(j).jugadores;
        String id = j.getUuidAsString();
        if (!t.contains(id)) t.put(id, new NbtCompound());
        return t.getCompound(id);
    }

    static Mision[] delDia(long semilla, int dia) {
        Random r = new Random(semilla * 31 + dia);
        int nivel = dia < 15 ? 0 : dia < 35 ? 1 : 2;
        int a = r.nextInt(9), b = (a + 1 + r.nextInt(8)) % 9;
        return new Mision[]{
            new Mision(ITEMS[nivel][a], null, CANTIDADES[nivel][a] * (50 + dia * 2) / 60),
            new Mision(ITEMS[nivel][b], null, CANTIDADES[nivel][b] * (50 + dia * 2) / 60),
            new Mision(null, MOBS[r.nextInt(MOBS.length)], 4 + dia / 2 + r.nextInt(3))
        };
    }

    static void baja(ServerPlayerEntity j, EntityType<?> mob) {
        NbtCompound d = datos(j);
        if (!d.getBoolean("activa")) return;
        Mision m = delDia(j.getUuid().getLeastSignificantBits(), d.getInt("dias"))[2];
        if (m.mob() != mob || d.getInt("p2") >= m.cantidad()) return;
        d.putInt("p2", d.getInt("p2") + 1);
        todo(j).markDirty();
        j.sendMessage(Text.literal("Encargo: " + d.getInt("p2") + "/" + m.cantidad()), true);
    }

    private static final Object[][] PREMIOS = {
        {Items.COOKED_PORKCHOP, 23}, {Items.BREAD, 32}, {Items.IRON_INGOT, 12}, {Items.TORCH, 64}, {Items.GOLDEN_APPLE, 1},
        {Items.ARROW, 48}, {Items.COOKED_BEEF, 24}, {Items.EXPERIENCE_BOTTLE, 16}, {Items.GOLD_INGOT, 10}, {Items.NAME_TAG, 1},
        {Items.EMERALD, 12}, {Items.LAPIS_LAZULI, 24}, {Items.ENDER_PEARL, 6}, {Items.GOLDEN_CARROT, 24}, {Items.SADDLE, 1},
        {Items.DIAMOND, 3}, {Items.OBSIDIAN, 14}, {Items.GOLDEN_APPLE, 3}, {Items.EXPERIENCE_BOTTLE, 32}, {Items.IRON_BLOCK, 4},
        {Items.DIAMOND, 5}, {Items.SHULKER_SHELL, 2}, {Items.EMERALD_BLOCK, 4}, {Items.TOTEM_OF_UNDYING, 1}, {Items.ENCHANTED_GOLDEN_APPLE, 1}
    };

    private static void dar(ServerPlayerEntity j, ItemStack s) {
        if (!j.getInventory().insertStack(s)) j.dropItem(s, false);
    }

    static boolean gastarPulsacion(ServerPlayerEntity j, int maximo) {
        NbtCompound d = datos(j);
        long hoy = j.getServer().getOverworld().getTimeOfDay() / 24000L;
        if (d.getLong("diaBoton") != hoy) {
            d.putLong("diaBoton", hoy);
            d.putInt("boton", 0);
        }
        if (d.getInt("boton") >= maximo) return false;
        d.putInt("boton", d.getInt("boton") + 1);
        todo(j).markDirty();
        return true;
    }

    private static void abrir(ServerPlayerEntity j, List<Text> lineas, boolean pendiente) {
        ServerPlayNetworking.send(j, new Red.Dialogo(lineas, pendiente));
    }

    static void hablar(ServerPlayerEntity j, boolean entregar) {
        NbtCompound d = datos(j);
        long hoy = j.getServer().getOverworld().getTimeOfDay() / 24000L;
        int dias = d.getInt("dias");
        todo(j).markDirty();
        List<Text> t = new ArrayList<>();

        if (dias >= DIAS) {
            if (j.getInventory().count(Santuario.LLAVE) == 0) dar(j, new ItemStack(Santuario.LLAVE));
            t.add(Text.literal("Has demostrado tu valor. La llave es tuya: úsala en la puerta."));
            abrir(j, t, false);
            return;
        }
        if (hoy < d.getLong("listo")) {
            t.add(Text.literal("Por hoy es suficiente, viajero. Vuelve mañana."));
            t.add(Text.literal("Llevas " + dias + " de " + DIAS + " días."));
            abrir(j, t, false);
            return;
        }

        d.putBoolean("activa", true);
        Mision[] ms = delDia(j.getUuid().getLeastSignificantBits(), dias);
        boolean todas = true;
        t.add(Text.literal("Día " + (dias + 1) + " de " + DIAS + ". Cumple mis encargos:").formatted(Formatting.BOLD));
        for (int i = 0; i < ms.length; i++) {
            Mision m = ms[i];
            int lleva = d.getInt("p" + i);
            if (entregar && m.item() != null) {
                for (int s = 0; s < j.getInventory().main.size() && lleva < m.cantidad(); s++) {
                    ItemStack pila = j.getInventory().main.get(s);
                    if (!pila.isOf(m.item())) continue;
                    int n = Math.min(pila.getCount(), m.cantidad() - lleva);
                    pila.decrement(n);
                    lleva += n;
                }
                d.putInt("p" + i, lleva);
            }
            boolean hecha = lleva >= m.cantidad();
            todas &= hecha;
            t.add(Text.literal(hecha ? "✔ " : "• ").append(m.texto())
                    .append(" (" + lleva + "/" + m.cantidad() + ")")
                    .formatted(hecha ? Formatting.DARK_GREEN : Formatting.BLACK));
        }
        Object[] premio = PREMIOS[dias % PREMIOS.length];
        int cuantos = (Integer) premio[1] * (dias >= PREMIOS.length && (Integer) premio[1] > 1 ? 3 : 2) / 2;
        ItemStack regalo = new ItemStack((Item) premio[0], Math.min(64, cuantos));
        Text nombre = Text.literal(regalo.getCount() + " × ").append(((Item) premio[0]).getName());
        if (!todas) {
            t.add(Text.literal("Recompensa: ").append(dias + 1 >= DIAS ? Text.literal("LA LLAVE") : nombre)
                    .formatted(Formatting.DARK_PURPLE));
            abrir(j, t, true);
            return;
        }

        d.putInt("dias", dias + 1);
        d.putLong("listo", hoy + 1);
        d.putBoolean("activa", false);
        for (int i = 0; i < ms.length; i++) d.putInt("p" + i, 0);
        t.clear();
        if (dias + 1 >= DIAS) {
            dar(j, new ItemStack(Santuario.LLAVE));
            t.add(Text.literal("¡Lo lograste! Esta es la llave del santuario."));
        } else {
            dar(j, regalo);
            t.add(Text.literal("Bien hecho. Recibe tu recompensa: ").append(nombre));
            t.add(Text.literal("Vuelve mañana."));
        }
        abrir(j, t, false);
    }
}
