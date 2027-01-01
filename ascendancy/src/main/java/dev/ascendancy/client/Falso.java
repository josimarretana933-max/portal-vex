package dev.ascendancy.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.SkeletonEntity;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/** Criaturas que solo están en tu cabeza: te persiguen y golpean sin hacer daño; un golpe las borra. */
public class Falso {
    private static final List<HostileEntity> VIVOS = new ArrayList<>();
    private static int espera = 60;

    /** Marca para reconocerlas al golpearlas. */
    public interface Marca {
    }

    private static class Zombi extends ZombieEntity implements Marca {
        Zombi(ClientWorld w) {
            super(EntityType.ZOMBIE, w);
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        protected void pushAway(Entity otro) {
        }

        @Override
        protected void tickCramming() {
        }
    }

    private static class Esqueleto extends SkeletonEntity implements Marca {
        Esqueleto(ClientWorld w) {
            super(EntityType.SKELETON, w);
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        protected void pushAway(Entity otro) {
        }

        @Override
        protected void tickCramming() {
        }
    }

    private static class Arana extends SpiderEntity implements Marca {
        Arana(ClientWorld w) {
            super(EntityType.SPIDER, w);
        }

        @Override
        public boolean isPushable() {
            return false;
        }

        @Override
        protected void pushAway(Entity otro) {
        }

        @Override
        protected void tickCramming() {
        }
    }

    static void quitar() {
        VIVOS.forEach(Entity::discard);
        VIVOS.clear();
    }

    static void desvanecer(Entity e) {
        for (int i = 0; i < 20; i++) {
            e.getWorld().addParticle(ParticleTypes.LARGE_SMOKE, e.getParticleX(0.6), e.getRandomBodyY(), e.getParticleZ(0.6), 0, 0.03, 0);
        }
        e.discard();
        VIVOS.remove(e);
    }

    static void tick(MinecraftClient mc) {
        VIVOS.removeIf(e -> e.isRemoved() || e.getWorld() != mc.world);
        Random azar = mc.player.getRandom();
        // Más criaturas cuanto menos cordura: de 2 a 5.
        int maximo = 2 + (15 - Estado.cordura) / 5;
        if (Estado.cordura >= 15) {
            quitar();
            return;
        }
        if (--espera <= 0 && VIVOS.size() < maximo) {
            espera = 50 + Estado.cordura * 6 + azar.nextInt(60);
            aparecer(mc, azar);
        }
        for (HostileEntity e : List.copyOf(VIVOS)) {
            perseguir(mc, e);
        }
    }

    private static void aparecer(MinecraftClient mc, Random azar) {
        for (int intento = 0; intento < 12; intento++) {
            double angulo = azar.nextDouble() * Math.PI * 2;
            double lejos = 6 + azar.nextInt(6);
            double x = mc.player.getX() + Math.cos(angulo) * lejos;
            double z = mc.player.getZ() + Math.sin(angulo) * lejos;
            for (int dy = 4; dy >= -5; dy--) {
                BlockPos p = BlockPos.ofFloored(x, mc.player.getY() + dy, z);
                if (!solido(mc, p.down()) || solido(mc, p) || solido(mc, p.up())) {
                    continue;
                }
                int tipo = azar.nextInt(3);
                HostileEntity e = tipo == 0 ? new Zombi(mc.world) : tipo == 1 ? new Esqueleto(mc.world) : new Arana(mc.world);
                if (tipo == 1) {
                    e.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                }
                e.refreshPositionAndAngles(x, p.getY(), z, 0, 0);
                e.setAttacking(true);
                mc.world.addEntity(e);
                VIVOS.add(e);
                Cordura.sonar(mc, Cordura.GRUNIDO);
                return;
            }
        }
    }

    private static boolean solido(MinecraftClient mc, BlockPos p) {
        return !mc.world.getBlockState(p).getCollisionShape(mc.world, p).isEmpty();
    }

    private static void perseguir(MinecraftClient mc, HostileEntity e) {
        double dx = mc.player.getX() - e.getX();
        double dz = mc.player.getZ() - e.getZ();
        double lejos = Math.sqrt(dx * dx + dz * dz);
        if (lejos > 30) {
            desvanecer(e);
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
        e.setYaw(yaw);
        e.setBodyYaw(yaw);
        e.setHeadYaw(yaw);
        float paso = 0;
        if (lejos > 1.4) {
            double rapidez = 0.09 + 0.07 * Cordura.fuerza();
            double x = e.getX() + dx / lejos * rapidez;
            double z = e.getZ() + dz / lejos * rapidez;
            double y = e.getY();
            BlockPos p = BlockPos.ofFloored(x, y, z);
            if (solido(mc, p)) {
                y = p.getY() + 1;
            } else if (!solido(mc, BlockPos.ofFloored(x, y - 0.05, z))) {
                y -= 0.25;
            }
            e.setPosition(x, y, z);
            paso = 1;
        } else if (e.age % 25 == 0) {
            e.swingHand(Hand.MAIN_HAND);
            mc.player.animateDamage(yaw - mc.player.getYaw());
            Cordura.sonar(mc, Cordura.GRUNIDO);
        }
        e.limbAnimator.updateLimbs(paso, 0.4f);
    }
}
