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

import java.util.Random;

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
            new Mision(ITEMS[nivel][a], null, CANTIDADES[nivel][a]),
            new Mision(ITEMS[nivel][b], null, CANTIDADES[nivel][b]),
            new Mision(null, MOBS[r.nextInt(MOBS.length)], 5 + nivel * 4 + r.nextInt(4))
        };
    }

    static void baja(ServerPlayerEntity j, EntityType<?> mob) {
        NbtCompound d = datos(j);
        if (!d.getBoolean("activa")) return;
        Mision m = delDia(j.getUuid().getLeastSignificantBits(), d.getInt("dias"))[2];
        if (m.mob() != mob || d.getInt("p2") >= m.cantidad()) return;
        d.putInt("p2", d.getInt("p2") + 1);
        todo(j).markDirty();
        j.sendMessage(Text.literal("Misión: " + d.getInt("p2") + "/" + m.cantidad()), true);
    }

    private static void decir(ServerPlayerEntity j, String t, Formatting color) {
        j.sendMessage(Text.literal(t).formatted(color), false);
    }

    private static void darLlave(ServerPlayerEntity j) {
        ItemStack llave = new ItemStack(Santuario.LLAVE);
        if (!j.getInventory().insertStack(llave)) j.dropItem(llave, false);
    }

    static void hablar(ServerPlayerEntity j) {
        NbtCompound d = datos(j);
        long hoy = j.getServer().getOverworld().getTimeOfDay() / 24000L;
        int dias = d.getInt("dias");
        todo(j).markDirty();

        if (dias >= DIAS) {
            if (j.getInventory().count(Santuario.LLAVE) == 0) {
                darLlave(j);
                decir(j, "[Guardián] Toma la llave. El santuario es tuyo.", Formatting.GOLD);
            } else {
                decir(j, "[Guardián] Ya tienes la llave. Úsala en la puerta.", Formatting.GOLD);
            }
            return;
        }
        if (hoy < d.getLong("listo")) {
            decir(j, "[Guardián] Por hoy es suficiente. Vuelve mañana. (" + dias + "/" + DIAS + " días)", Formatting.GOLD);
            return;
        }

        boolean nueva = !d.getBoolean("activa");
        d.putBoolean("activa", true);
        Mision[] ms = delDia(j.getUuid().getLeastSignificantBits(), dias);
        boolean todas = true;
        decir(j, "[Guardián] Día " + (dias + 1) + " de " + DIAS + (nueva ? ": estas son tus misiones" : ""), Formatting.GOLD);
        for (int i = 0; i < ms.length; i++) {
            Mision m = ms[i];
            int lleva = d.getInt("p" + i);
            if (m.item() != null) {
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
            j.sendMessage(Text.literal(hecha ? " ✔ " : " ✘ ").append(m.texto())
                    .append(" (" + lleva + "/" + m.cantidad() + ")")
                    .formatted(hecha ? Formatting.GREEN : Formatting.WHITE), false);
        }
        if (!todas) return;

        d.putInt("dias", dias + 1);
        d.putLong("listo", hoy + 1);
        d.putBoolean("activa", false);
        for (int i = 0; i < ms.length; i++) d.putInt("p" + i, 0);
        if (dias + 1 >= DIAS) {
            darLlave(j);
            decir(j, "[Guardián] ¡Lo lograste! Esta es la llave del santuario.", Formatting.LIGHT_PURPLE);
        } else {
            decir(j, "[Guardián] ¡Día completado! Vuelve mañana.", Formatting.GREEN);
        }
    }
}
