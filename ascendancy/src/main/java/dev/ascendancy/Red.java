package dev.ascendancy;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public class Red {
    /** Servidor a cliente: protagonista activo, resistencia y carga. */
    public record Estado(int activo, float resistencia, float carga, boolean agotado, int desmayo) implements CustomPayload {
        public static final Id<Estado> ID = new Id<>(Identifier.of(Ascendancy.ID, "estado"));
        public static final PacketCodec<RegistryByteBuf, Estado> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Estado::activo,
                PacketCodecs.FLOAT, Estado::resistencia,
                PacketCodecs.FLOAT, Estado::carga,
                PacketCodecs.BOOL, Estado::agotado,
                PacketCodecs.VAR_INT, Estado::desmayo,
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

    /** Cliente a servidor: cambiar al protagonista elegido. */
    public record Cambiar(int destino) implements CustomPayload {
        public static final Id<Cambiar> ID = new Id<>(Identifier.of(Ascendancy.ID, "cambiar"));
        public static final PacketCodec<RegistryByteBuf, Cambiar> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Cambiar::destino, Cambiar::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Cliente a servidor: pedir cómo están los tres. */
    public record Pedir() implements CustomPayload {
        public static final Id<Pedir> ID = new Id<>(Identifier.of(Ascendancy.ID, "pedir"));
        public static final PacketCodec<RegistryByteBuf, Pedir> CODEC = PacketCodec.unit(new Pedir());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Servidor a cliente: vida y resistencia (de 0 a 1) de cada uno. */
    public record Lista(float v0, float v1, float v2, float r0, float r1, float r2) implements CustomPayload {
        public static final Id<Lista> ID = new Id<>(Identifier.of(Ascendancy.ID, "lista"));
        public static final PacketCodec<RegistryByteBuf, Lista> CODEC = PacketCodec.tuple(
                PacketCodecs.FLOAT, Lista::v0, PacketCodecs.FLOAT, Lista::v1, PacketCodecs.FLOAT, Lista::v2,
                PacketCodecs.FLOAT, Lista::r0, PacketCodecs.FLOAT, Lista::r1, PacketCodecs.FLOAT, Lista::r2,
                Lista::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Servidor a cliente: segundos que le quedan desmayado a cada uno. */
    public record Desmayos(int a, int b, int c) implements CustomPayload {
        public static final Id<Desmayos> ID = new Id<>(Identifier.of(Ascendancy.ID, "desmayos"));
        public static final PacketCodec<RegistryByteBuf, Desmayos> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Desmayos::a, PacketCodecs.VAR_INT, Desmayos::b,
                PacketCodecs.VAR_INT, Desmayos::c, Desmayos::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Servidor a cliente: segundos con la pierna rota y cordura de 0 a 100. */
    public record Cuerpo(int pierna, int cordura) implements CustomPayload {
        public static final Id<Cuerpo> ID = new Id<>(Identifier.of(Ascendancy.ID, "cuerpo"));
        public static final PacketCodec<RegistryByteBuf, Cuerpo> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Cuerpo::pierna, PacketCodecs.VAR_INT, Cuerpo::cordura, Cuerpo::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Cliente a servidor: dónde despertar después de morir. */
    public record Despertar(boolean ruina) implements CustomPayload {
        public static final Id<Despertar> ID = new Id<>(Identifier.of(Ascendancy.ID, "despertar"));
        public static final PacketCodec<RegistryByteBuf, Despertar> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, Despertar::ruina, Despertar::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    /** Cliente a servidor: clavar el escudo. */
    public record Clavar() implements CustomPayload {
        public static final Id<Clavar> ID = new Id<>(Identifier.of(Ascendancy.ID, "clavar"));
        public static final PacketCodec<RegistryByteBuf, Clavar> CODEC = PacketCodec.unit(new Clavar());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Dialogo(int entidad, boolean golpe) implements CustomPayload {
        public static final Id<Dialogo> ID = new Id<>(Identifier.of(Ascendancy.ID, "dialogo"));
        public static final PacketCodec<RegistryByteBuf, Dialogo> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Dialogo::entidad, PacketCodecs.BOOL, Dialogo::golpe, Dialogo::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record FinDialogo(int entidad) implements CustomPayload {
        public static final Id<FinDialogo> ID = new Id<>(Identifier.of(Ascendancy.ID, "fin_dialogo"));
        public static final PacketCodec<RegistryByteBuf, FinDialogo> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, FinDialogo::entidad, FinDialogo::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Preso(boolean activo, float fuerza) implements CustomPayload {
        public static final Id<Preso> ID = new Id<>(Identifier.of(Ascendancy.ID, "preso"));
        public static final PacketCodec<RegistryByteBuf, Preso> CODEC = PacketCodec.tuple(
                PacketCodecs.BOOL, Preso::activo, PacketCodecs.FLOAT, Preso::fuerza, Preso::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Levanta(int entidad) implements CustomPayload {
        public static final Id<Levanta> ID = new Id<>(Identifier.of(Ascendancy.ID, "levanta"));
        public static final PacketCodec<RegistryByteBuf, Levanta> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, Levanta::entidad, Levanta::new);

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }

    public record Forcejeo() implements CustomPayload {
        public static final Id<Forcejeo> ID = new Id<>(Identifier.of(Ascendancy.ID, "forcejeo"));
        public static final PacketCodec<RegistryByteBuf, Forcejeo> CODEC = PacketCodec.unit(new Forcejeo());

        @Override
        public Id<? extends CustomPayload> getId() {
            return ID;
        }
    }
}
