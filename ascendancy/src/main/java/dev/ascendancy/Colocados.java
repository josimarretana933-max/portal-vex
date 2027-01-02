package dev.ascendancy;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/** Recuerda los bloques que ha puesto el jugador, guardados en cada chunk. */
public class Colocados {
    private static final AttachmentType<List<Long>> BLOQUES = AttachmentRegistry.<List<Long>>builder()
            .persistent(Codec.LONG.listOf())
            .buildAndRegister(Identifier.of(Ascendancy.ID, "colocados"));

    public static void registrar() {
        // Cargar la clase basta para registrar el dato.
    }

    public static void anotar(ServerWorld mundo, BlockPos pos) {
        WorldChunk chunk = mundo.getWorldChunk(pos);
        List<Long> lista = new ArrayList<>(chunk.getAttachedOrElse(BLOQUES, List.of()));
        if (!lista.contains(pos.asLong())) {
            lista.add(pos.asLong());
            chunk.setAttached(BLOQUES, lista);
        }
    }

    public static boolean es(ServerWorld mundo, BlockPos pos) {
        return mundo.getWorldChunk(pos).getAttachedOrElse(BLOQUES, List.of()).contains(pos.asLong());
    }

    public static void olvidar(ServerWorld mundo, BlockPos pos) {
        WorldChunk chunk = mundo.getWorldChunk(pos);
        List<Long> lista = new ArrayList<>(chunk.getAttachedOrElse(BLOQUES, List.of()));
        if (lista.remove(pos.asLong())) {
            chunk.setAttached(BLOQUES, lista);
        }
    }
}
