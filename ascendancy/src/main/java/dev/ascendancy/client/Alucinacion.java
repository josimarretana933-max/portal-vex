package dev.ascendancy.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Enderman que solo existe en la pantalla: no choca, no se puede golpear y el servidor no lo conoce. */
public class Alucinacion extends EndermanEntity {
    private static Alucinacion actual;
    private static int espera = 200;

    private int vida = 0;
    private int mirado = 0;

    private Alucinacion(ClientWorld mundo) {
        super(EntityType.ENDERMAN, mundo);
        noClip = true;
        setNoGravity(true);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canHit() {
        return false;
    }

    @Override
    public void pushAwayFrom(Entity otro) {
    }

    @Override
    protected void pushAway(Entity otro) {
    }

    @Override
    protected void tickCramming() {
    }

    static void actualizar(MinecraftClient mc) {
        if (actual != null && (actual.getWorld() != mc.world || actual.isRemoved())) {
            actual = null;
        }
        if (actual != null) {
            actual.vigilar(mc);
            return;
        }
        if (Estado.cordura >= 55 || --espera > 0) {
            return;
        }
        Random azar = mc.player.getRandom();
        espera = 200 + Estado.cordura * 8 + azar.nextInt(300);
        aparecer(mc, azar);
    }

    static void quitar() {
        if (actual != null) {
            actual.discard();
            actual = null;
        }
    }

    /** Busca suelo delante del jugador, dentro de lo que está mirando. */
    private static void aparecer(MinecraftClient mc, Random azar) {
        for (int intento = 0; intento < 12; intento++) {
            double angulo = Math.toRadians(mc.player.getYaw() + azar.nextInt(71) - 35);
            double lejos = 7 + azar.nextInt(9);
            double x = mc.player.getX() - Math.sin(angulo) * lejos;
            double z = mc.player.getZ() + Math.cos(angulo) * lejos;
            for (int dy = 4; dy >= -6; dy--) {
                BlockPos p = BlockPos.ofFloored(x, mc.player.getY() + dy, z);
                if (!mc.world.getBlockState(p.down()).isSolidBlock(mc.world, p.down())
                        || !mc.world.getBlockState(p).isAir() || !mc.world.getBlockState(p.up()).isAir()
                        || !mc.world.getBlockState(p.up(2)).isAir()) {
                    continue;
                }
                actual = new Alucinacion(mc.world);
                actual.refreshPositionAndAngles(x, p.getY(), z, 0, 0);
                actual.girar(mc);
                mc.world.addEntity(actual);
                return;
            }
        }
    }

    private void girar(MinecraftClient mc) {
        float yaw = (float) Math.toDegrees(Math.atan2(mc.player.getZ() - getZ(), mc.player.getX() - getX())) - 90;
        setYaw(yaw);
        setBodyYaw(yaw);
        setHeadYaw(yaw);
        prevYaw = yaw;
        prevBodyYaw = yaw;
        prevHeadYaw = yaw;
    }

    /** Se queda mirando; se desvanece si te acercas, si lo miras fijo o tras unos segundos. */
    private void vigilar(MinecraftClient mc) {
        girar(mc);
        Vec3d hacia = getEyePos().subtract(mc.player.getEyePos());
        double distancia = hacia.length();
        if (mc.player.getRotationVec(1f).dotProduct(hacia.normalize()) > 0.985) {
            mirado++;
        }
        if (++vida > 160 || mirado > 30 || distancia < 4 || Estado.cordura >= 55) {
            for (int i = 0; i < 24; i++) {
                mc.world.addParticle(ParticleTypes.PORTAL, getParticleX(0.6), getRandomBodyY() - 0.25, getParticleZ(0.6),
                        MathHelper.nextDouble(random, -1, 1), -random.nextDouble(), MathHelper.nextDouble(random, -1, 1));
            }
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_ENDERMAN_TELEPORT, 0.5f, 0.7f));
            discard();
            actual = null;
        }
    }
}
