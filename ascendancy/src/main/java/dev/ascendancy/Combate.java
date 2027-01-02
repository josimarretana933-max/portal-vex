package dev.ascendancy;

import dev.ascendancy.mixin.MobAccessor;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.ZombifiedPiglinEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.NoPenaltyTargeting;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.SpiderEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ShieldItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Cooldowns, escudo clavable y la forma nueva de pelear de los enemigos. */
public class Combate {
    public static final EscudoBlock ESCUDO = new EscudoBlock();
    public static final BlockEntityType<EscudoEntity> ESCUDO_ENTIDAD =
            BlockEntityType.Builder.create(EscudoEntity::new, ESCUDO).build();

    /** Telarañas puestas por arañas y cuándo se quitan. */
    private static final Map<BlockPos, Long> REDES = new HashMap<>();
    private static final Map<UUID, Long> ULTIMA_RED = new HashMap<>();
    private static final Map<UUID, Picando> PICANDO = new HashMap<>();
    /** Flechas teledirigidas y telarañas en vuelo, cada una con su objetivo. */
    private static final Map<PersistentProjectileEntity, LivingEntity> FLECHAS = new HashMap<>();
    private static final Map<SnowballEntity, ServerPlayerEntity> BOLAS = new HashMap<>();
    private static final Map<UUID, Long> ULTIMO_DISPARO = new HashMap<>();

    private static class Picando {
        BlockPos pos;
        int rato;
    }

    public static void registrar() {
        Colocados.registrar();
        Registry.register(Registries.BLOCK, Identifier.of(Ascendancy.ID, "planted_shield"), ESCUDO);
        Registry.register(Registries.BLOCK_ENTITY_TYPE, Identifier.of(Ascendancy.ID, "planted_shield"), ESCUDO_ENTIDAD);
        PayloadTypeRegistry.playC2S().register(Red.Clavar.ID, Red.Clavar.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.Clavar.ID, (p, contexto) -> clavar(contexto.player()));

        // Golpear antes de que cargue el arma no hace nada.
        AttackEntityCallback.EVENT.register((jugador, mundo, mano, objetivo, golpe) ->
                objetivo instanceof LivingEntity && !jugador.isCreative() && jugador.getAttackCooldownProgress(0.5f) < 0.85f
                        ? ActionResult.FAIL : ActionResult.PASS);

        // El warden no recibe daño de proyectiles.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entidad, fuente, cantidad) ->
                !(entidad instanceof WardenEntity && fuente.isIn(DamageTypeTags.IS_PROJECTILE)));

        // Junto a un escudo clavado (3x3) no entra ningún ataque.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entidad, fuente, cantidad) ->
                !(entidad instanceof ServerPlayerEntity j && protegido(j.getServerWorld(), j.getBlockPos())
                        && (fuente.getAttacker() != null || fuente.getSource() != null
                        || fuente.isIn(DamageTypeTags.IS_EXPLOSION))));

        ServerEntityEvents.ENTITY_LOAD.register(Combate::preparar);
        ServerTickEvents.END_WORLD_TICK.register(Combate::tick);
    }

    private static void clavar(ServerPlayerEntity j) {
        if (j.isSpectator() || !j.isOnGround()) {
            return;
        }
        ItemStack escudo = j.getOffHandStack().getItem() instanceof ShieldItem ? j.getOffHandStack()
                : j.getMainHandStack().getItem() instanceof ShieldItem ? j.getMainHandStack() : ItemStack.EMPTY;
        if (escudo.isEmpty()) {
            return;
        }
        Direction mira = j.getHorizontalFacing();
        BlockPos pos = j.getBlockPos().offset(mira);
        ServerWorld mundo = j.getServerWorld();
        if (!mundo.getBlockState(pos).isReplaceable() || !mundo.getBlockState(pos.down()).isSideSolidFullSquare(mundo, pos.down(), Direction.UP)) {
            return;
        }
        mundo.setBlockState(pos, ESCUDO.getDefaultState().with(EscudoBlock.MIRA, mira.getOpposite()));
        if (mundo.getBlockEntity(pos) instanceof EscudoEntity e) {
            e.escudo = escudo.copyWithCount(1);
            e.markDirty();
            escudo.decrement(1);
        }
        mundo.playSound(null, pos, SoundEvents.ITEM_SHIELD_BLOCK, SoundCategory.PLAYERS, 1f, 0.8f);
    }

    private static void preparar(Entity e, ServerWorld mundo) {
        if (e instanceof PersistentProjectileEntity flecha && flecha.getOwner() instanceof AbstractSkeletonEntity esqueleto
                && esqueleto.getTarget() != null && flecha.age == 0) {
            FLECHAS.put(flecha, esqueleto.getTarget());
            dirigir(flecha, esqueleto.getTarget());
        } else if (e instanceof ZombieEntity z) {
            ((MobAccessor) z).ascendancy$metas().add(1, new Huir(z));
            // Los zombis llevan pico para abrirse paso (no lo sueltan).
            if ((z.getType() == EntityType.ZOMBIE || z.getType() == EntityType.HUSK) && z.getMainHandStack().isEmpty()) {
                z.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_PICKAXE));
                z.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
            }
        } else if (e instanceof SpiderEntity s && s.getType() == EntityType.SPIDER) {
            EntityAttributeInstance tam = s.getAttributeInstance(EntityAttributes.GENERIC_SCALE);
            if (tam != null) {
                tam.setBaseValue(1.45);
            }
        }
    }

    /** El zombi malherido se aleja de quien persigue. */
    private static class Huir extends Goal {
        private final ZombieEntity z;

        Huir(ZombieEntity z) {
            this.z = z;
            setControls(EnumSet.of(Control.MOVE));
        }

        @Override
        public boolean canStart() {
            return z.getTarget() != null && z.getHealth() < z.getMaxHealth() * 0.35f;
        }

        /** Sigue huyendo hasta estar casi curado. */
        @Override
        public boolean shouldContinue() {
            return z.getTarget() != null && z.getHealth() < z.getMaxHealth() * 0.9f;
        }

        @Override
        public boolean shouldRunEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (z.getTarget() != null && z.getNavigation().isIdle()) {
                Vec3d lejos = NoPenaltyTargeting.findFrom(z, 16, 7, z.getTarget().getPos());
                if (lejos != null) {
                    // Más rápido que un jugador corriendo.
                    double factor = 0.43 / z.getAttributeValue(EntityAttributes.GENERIC_MOVEMENT_SPEED);
                    z.getNavigation().startMovingTo(lejos.x, lejos.y, lejos.z, factor);
                }
            }
        }
    }

    private static void tick(ServerWorld mundo) {
        long ahora = mundo.getTime();
        REDES.entrySet().removeIf(red -> {
            if (ahora < red.getValue()) {
                return false;
            }
            if (mundo.getBlockState(red.getKey()).isOf(Blocks.COBWEB)) {
                mundo.removeBlock(red.getKey(), false);
            }
            return true;
        });
        proyectiles(mundo);
        List<Entity> todas = new ArrayList<>();
        mundo.iterateEntities().forEach(todas::add);
        for (Entity e : todas) {
            if (e instanceof HostileEntity h && h.isAlive() && ahora % 10 == 0) {
                olfatear(mundo, h);
            }
            if (e instanceof ZombieEntity z && z.isAlive()) {
                if (ahora % 10 == 0) {
                    z.heal(1);
                }
                if (z.getTarget() != null) {
                    zombi(mundo, z);
                }
            } else if (e instanceof SpiderEntity s && s.isAlive() && s.getTarget() instanceof ServerPlayerEntity j) {
                arana(mundo, s, j);
                disparar(mundo, s, j);
            } else if (e instanceof WardenEntity w) {
                // Sin rayo sónico: siempre "en espera".
                w.getBrain().remember(MemoryModuleType.SONIC_BOOM_COOLDOWN, Unit.INSTANCE, 100L);
            }
        }
    }

    /** Detectan al jugador a través de los bloques en un área de 9x9 alrededor. */
    private static void olfatear(ServerWorld mundo, HostileEntity h) {
        if (h.getTarget() != null || h instanceof EndermanEntity || h instanceof ZombifiedPiglinEntity) {
            return;
        }
        for (ServerPlayerEntity j : mundo.getPlayers()) {
            if (!j.isCreative() && !j.isSpectator() && j.isAlive()
                    && Math.abs(j.getX() - h.getX()) <= 4.5 && Math.abs(j.getZ() - h.getZ()) <= 4.5
                    && Math.abs(j.getY() - h.getY()) <= 4.5) {
                h.setTarget(j);
                return;
            }
        }
    }

    private static boolean protegido(ServerWorld mundo, BlockPos centro) {
        for (BlockPos p : BlockPos.iterate(centro.add(-1, -1, -1), centro.add(1, 1, 1))) {
            if (mundo.getBlockState(p).isOf(ESCUDO)) {
                return true;
            }
        }
        return false;
    }

    private static void dirigir(ProjectileEntity p, LivingEntity objetivo) {
        double velocidad = p instanceof SnowballEntity ? 1.1 : 1.6;
        Vec3d hacia = objetivo.getBoundingBox().getCenter().subtract(p.getPos()).normalize().multiply(velocidad);
        p.setNoGravity(true);
        p.setVelocity(hacia);
        p.velocityModified = true;
    }

    private static void proyectiles(ServerWorld mundo) {
        // El escudo detiene todo lo que no haya lanzado un jugador.
        List<ProjectileEntity> fuera = new ArrayList<>();
        for (Entity e : mundo.iterateEntities()) {
            if (e instanceof ProjectileEntity p && !(p.getOwner() instanceof PlayerEntity)
                    && (protegido(mundo, p.getBlockPos()) || protegido(mundo, BlockPos.ofFloored(p.getPos().add(p.getVelocity()))))) {
                fuera.add(p);
            }
        }
        fuera.forEach(Entity::discard);

        FLECHAS.entrySet().removeIf(v -> {
            PersistentProjectileEntity f = v.getKey();
            if (f.getWorld() != mundo) {
                return false;
            }
            // Clavada, rebotada o sin objetivo: deja de perseguir.
            if (f.isRemoved() || !v.getValue().isAlive() || f.age > 100 || (f.age > 2 && f.getVelocity().lengthSquared() < 0.5)) {
                return true;
            }
            dirigir(f, v.getValue());
            return false;
        });
        BOLAS.entrySet().removeIf(v -> {
            SnowballEntity bola = v.getKey();
            ServerPlayerEntity j = v.getValue();
            if (bola.getWorld() != mundo) {
                return false;
            }
            if (bola.isRemoved() || !j.isAlive() || bola.age > 60) {
                bola.discard();
                return true;
            }
            if (bola.getBoundingBox().expand(0.6).intersects(j.getBoundingBox())) {
                if (!protegido(mundo, j.getBlockPos())) {
                    enredar(mundo, j);
                }
                bola.discard();
                return true;
            }
            dirigir(bola, j);
            return false;
        });
    }

    /** La araña lanza telaraña a distancia. */
    private static void disparar(ServerWorld mundo, SpiderEntity s, ServerPlayerEntity j) {
        long ahora = mundo.getTime();
        double lejos = s.squaredDistanceTo(j);
        if (lejos < 12 || lejos > 196 || !s.canSee(j) || ahora - ULTIMO_DISPARO.getOrDefault(s.getUuid(), -1000L) < 80) {
            return;
        }
        ULTIMO_DISPARO.put(s.getUuid(), ahora);
        SnowballEntity bola = new SnowballEntity(mundo, s);
        bola.setItem(new ItemStack(Items.COBWEB));
        dirigir(bola, j);
        BOLAS.put(bola, j);
        mundo.spawnEntity(bola);
        mundo.playSound(null, s.getBlockPos(), SoundEvents.ENTITY_SPIDER_HURT, SoundCategory.HOSTILE, 0.7f, 1.6f);
    }

    private static void enredar(ServerWorld mundo, ServerPlayerEntity j) {
        j.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
        BlockPos pies = j.getBlockPos();
        if (mundo.getBlockState(pies).isAir()) {
            mundo.setBlockState(pies, Blocks.COBWEB.getDefaultState());
            REDES.put(pies, mundo.getTime() + 100);
        }
    }

    /** Pica lo que el jugador puso para cubrirse; si no hay nada así, trepa. */
    private static void zombi(ServerWorld mundo, ZombieEntity z) {
        LivingEntity objetivo = z.getTarget();
        if (z.getHealth() < z.getMaxHealth() * 0.35f) {
            return;
        }
        BlockPos pared = z.getMainHandStack().isOf(Items.STONE_PICKAXE)
                && mundo.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING) ? estorbo(mundo, z, objetivo) : null;
        if (pared != null) {
            Picando p = PICANDO.computeIfAbsent(z.getUuid(), u -> new Picando());
            if (!pared.equals(p.pos)) {
                p.pos = pared;
                p.rato = 0;
            }
            if (++p.rato % 6 == 0) {
                z.swingHand(Hand.MAIN_HAND);
            }
            mundo.setBlockBreakingInfo(z.getId(), pared, p.rato * 10 / 30);
            if (p.rato >= 30) {
                mundo.setBlockBreakingInfo(z.getId(), pared, -1);
                mundo.breakBlock(pared, true, z);
                Colocados.olvidar(mundo, pared);
                PICANDO.remove(z.getUuid());
            }
        } else {
            PICANDO.remove(z.getUuid());
            if (z.horizontalCollision) {
                z.setVelocity(z.getVelocity().x, 0.2, z.getVelocity().z);
                z.velocityModified = true;
                z.fallDistance = 0;
            }
        }
        // Aunque no haya camino, se pega a donde estés.
        if (z.getNavigation().isIdle() && z.squaredDistanceTo(objetivo) > 2) {
            z.getMoveControl().moveTo(objetivo.getX(), objetivo.getY(), objetivo.getZ(), 1.0);
        }
    }

    /** Primer bloque puesto por el jugador entre el zombi y su objetivo, al alcance. */
    private static BlockPos estorbo(ServerWorld mundo, ZombieEntity z, LivingEntity objetivo) {
        Vec3d[][] lineas = {
                {z.getEyePos(), objetivo.getEyePos()},
                {z.getPos().add(0, 0.4, 0), objetivo.getPos().add(0, 0.4, 0)},
                {z.getEyePos(), objetivo.getPos().add(0, -0.5, 0)}};
        for (Vec3d[] l : lineas) {
            BlockHitResult golpe = mundo.raycast(new RaycastContext(l[0], l[1], RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, z));
            BlockPos p = golpe.getBlockPos();
            if (golpe.getType() == HitResult.Type.BLOCK && p.getSquaredDistance(z.getEyePos()) < 16
                    && mundo.getBlockState(p).getHardness(mundo, p) >= 0 && Colocados.es(mundo, p)) {
                return p;
            }
        }
        return null;
    }

    /** Atrapa con telaraña temporal y lentitud. */
    private static void arana(ServerWorld mundo, SpiderEntity s, ServerPlayerEntity j) {
        long ahora = mundo.getTime();
        if (s.squaredDistanceTo(j) > 9 || ahora - ULTIMA_RED.getOrDefault(s.getUuid(), -1000L) < 200) {
            return;
        }
        if (protegido(mundo, j.getBlockPos())) {
            return;
        }
        ULTIMA_RED.put(s.getUuid(), ahora);
        enredar(mundo, j);
    }
}
