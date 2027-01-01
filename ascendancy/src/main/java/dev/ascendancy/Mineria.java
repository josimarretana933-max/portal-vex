package dev.ascendancy;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.PickaxeItem;
import net.minecraft.item.ToolMaterials;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.text.Text;

/** Reglas de picos: 1 madera/oro, 2 piedra, 3 hierro, 4 diamante, 5 netherita. */
public class Mineria {
    private static int nivel(ItemStack pico) {
        if (!(pico.getItem() instanceof PickaxeItem p)) {
            return 0;
        }
        if (!(p.getMaterial() instanceof ToolMaterials m)) {
            return 3;
        }
        return switch (m) {
            case WOOD, GOLD -> 1;
            case STONE -> 2;
            case IRON -> 3;
            case DIAMOND -> 4;
            case NETHERITE -> 5;
        };
    }

    /** Nivel de pico que pide el bloque; 0 si no tiene regla. */
    private static int requerido(BlockState s) {
        String nombre = Registries.BLOCK.getId(s.getBlock()).getPath();
        if (s.isOf(Blocks.NETHER_QUARTZ_ORE)) return 5;
        if (s.isOf(Blocks.OBSIDIAN) || s.isOf(Blocks.ANCIENT_DEBRIS) || nombre.equals("ruby_ore")
                || s.isIn(BlockTags.REDSTONE_ORES)) return 4;
        if (s.isIn(BlockTags.DIAMOND_ORES) || s.isIn(BlockTags.GOLD_ORES) || s.isIn(BlockTags.LAPIS_ORES)
                || s.isIn(BlockTags.EMERALD_ORES) || nombre.endsWith("silver_ore") || nombre.endsWith("bronze_ore")) return 3;
        if (s.isIn(BlockTags.IRON_ORES) || s.isIn(BlockTags.COPPER_ORES) || s.isIn(BlockTags.COAL_ORES)) return 2;
        return 0;
    }

    public static void registrar() {
        PlayerBlockBreakEvents.BEFORE.register((mundo, jugador, pos, estado, entidad) -> {
            if (mundo.isClient || jugador.isCreative()) {
                return true;
            }
            ItemStack mano = jugador.getMainHandStack();
            int tiene = nivel(mano);

            // Con pico de madera la piedra se parte en fragmentos.
            if (estado.isOf(Blocks.STONE) && tiene == 1) {
                mundo.breakBlock(pos, false, jugador);
                Block.dropStack(mundo, pos, new ItemStack(Contenido.FRAGMENTO));
                mano.damage(1, jugador, EquipmentSlot.MAINHAND);
                return false;
            }

            int pide = requerido(estado);
            if (pide == 0 || tiene >= pide) {
                return true;
            }
            mundo.breakBlock(pos, false, jugador);
            if (tiene > 0) {
                jugador.sendMessage(Text.translatable("message.ascendancy.weak_pick"), true);
                mano.damage(Math.max(1, mano.getMaxDamage() / 2), jugador, EquipmentSlot.MAINHAND);
            }
            return false;
        });
    }
}
