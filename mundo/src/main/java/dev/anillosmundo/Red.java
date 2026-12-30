package dev.anillosmundo;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;

import java.util.ArrayList;
import java.util.List;

public final class Red {
    /** Servidor a cliente: abrir la ventana de dialogo. */
    public record Dialogo(List<Text> lineas, boolean pendiente) implements CustomPayload {
        public static final Id<Dialogo> ID = new Id<>(AnillosMundo.id("dialogo"));
        public static final PacketCodec<RegistryByteBuf, Dialogo> CODEC = PacketCodec.tuple(
                TextCodecs.REGISTRY_PACKET_CODEC.collect(PacketCodecs.toList()), Dialogo::lineas,
                PacketCodecs.BOOL, Dialogo::pendiente,
                (l, p) -> new Dialogo(new ArrayList<>(l), p));

        @Override
        public Id<Dialogo> getId() {
            return ID;
        }
    }

    /** Cliente a servidor: entregar objetos. */
    public record Entregar(boolean si) implements CustomPayload {
        public static final Id<Entregar> ID = new Id<>(AnillosMundo.id("entregar"));
        public static final PacketCodec<RegistryByteBuf, Entregar> CODEC =
                PacketCodec.tuple(PacketCodecs.BOOL, Entregar::si, Entregar::new);

        @Override
        public Id<Entregar> getId() {
            return ID;
        }
    }

    static void registrar() {
        PayloadTypeRegistry.playS2C().register(Dialogo.ID, Dialogo.CODEC);
        PayloadTypeRegistry.playC2S().register(Entregar.ID, Entregar.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Entregar.ID, (p, ctx) -> {
            var j = ctx.player();
            // solo si de verdad esta junto al caballero
            if (!j.getWorld().getEntitiesByClass(CaballeroOscuro.class, j.getBoundingBox().expand(8), e -> true).isEmpty()) {
                Misiones.hablar(j, true);
            }
        });
    }
}
