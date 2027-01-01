package dev.ascendancy;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public class Red {
    /** Servidor a cliente: protagonista activo, resistencia y carga. */
    public record Estado(int activo, float resistencia, float carga, boolean agotado) implements CustomPayload {
        public static final Id<Estado> ID = new Id<>(Identifier.of(Ascendancy.ID, "estado"));
        public static final PacketCodec<RegistryByteBuf, Estado> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Estado::activo,
                PacketCodecs.FLOAT, Estado::resistencia,
                PacketCodecs.FLOAT, Estado::carga,
                PacketCodecs.BOOL, Estado::agotado,
                Estado::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Servidor a cliente: empieza la animación de cambio. */
    public record Transicion() implements CustomPayload {
        public static final Id<Transicion> ID = new Id<>(Identifier.of(Ascendancy.ID, "transicion"));
        public static final PacketCodec<RegistryByteBuf, Transicion> CODEC = PacketCodec.unit(new Transicion());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Cliente a servidor: cambiar de protagonista. */
    public record Cambiar() implements CustomPayload {
        public static final Id<Cambiar> ID = new Id<>(Identifier.of(Ascendancy.ID, "cambiar"));
        public static final PacketCodec<RegistryByteBuf, Cambiar> CODEC = PacketCodec.unit(new Cambiar());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
