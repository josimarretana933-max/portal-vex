package dev.ascendancy;

import dev.ascendancy.mixin.MobAccessor;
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
    private static final Map<UUID, Integer> ATASCADO = new HashMap<>();

    public static void registrar() {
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
        if (e instanceof ZombieEntity z) {
            ((MobAccessor) z).ascendancy$metas().add(1, new Huir(z));
            // Algunos llevan pico y pueden abrirse paso.
            if (z.age == 0 && z.getMainHandStack().isEmpty() && (z.getUuid().getLeastSignificantBits() & 3) == 0) {
                z.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_PICKAXE));
            }
        } else if (e instanceof SpiderEntity s && s.getType() == net.minecraft.entity.EntityType.SPIDER) {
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

        @Override
        public void tick() {
            if (z.getTarget() != null && z.getNavigation().isIdle()) {
                Vec3d lejos = NoPenaltyTargeting.findFrom(z, 12, 5, z.getTarget().getPos());
                if (lejos != null) {
                    z.getNavigation().startMovingTo(lejos.x, lejos.y, lejos.z, 1.2);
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
        for (Entity e : mundo.iterateEntities()) {
            if (e instanceof ZombieEntity z && z.isAlive() && z.getTarget() != null) {
                zombi(mundo, z);
            } else if (e instanceof SpiderEntity s && s.isAlive() && s.getTarget() instanceof ServerPlayerEntity j) {
                arana(mundo, s, j);
            } else if (e instanceof WardenEntity w) {
                // Sin rayo sónico: siempre "en espera".
                w.getBrain().remember(MemoryModuleType.SONIC_BOOM_COOLDOWN, Unit.INSTANCE, 100L);
            }
        }
    }

    private static void zombi(ServerWorld mundo, ZombieEntity z) {
        if (!z.horizontalCollision) {
            ATASCADO.remove(z.getUuid());
            return;
        }
        int rato = ATASCADO.merge(z.getUuid(), 1, Integer::sum);
        boolean conPico = z.getMainHandStack().isOf(Items.STONE_PICKAXE);
        if (!conPico || rato < 20) {
            // Trepa la pared.
            z.setVelocity(z.getVelocity().x, 0.2, z.getVelocity().z);
            z.velocityModified = true;
            z.fallDistance = 0;
        } else if (rato % 30 == 0 && mundo.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            BlockPos frente = z.getBlockPos().offset(z.getHorizontalFacing());
            for (BlockPos p : new BlockPos[]{frente.up(), frente}) {
                BlockState b = mundo.getBlockState(p);
                float dureza = b.getHardness(mundo, p);
                if (!b.isAir() && dureza >= 0 && dureza <= 2.0f && mundo.getBlockEntity(p) == null) {
                    z.swingHand(net.minecraft.util.Hand.MAIN_HAND);
                    mundo.breakBlock(p, true, z);
                    break;
                }
            }
        }
    }

    /** Atrapa con telaraña temporal y lentitud. */
    private static void arana(ServerWorld mundo, SpiderEntity s, ServerPlayerEntity j) {
        long ahora = mundo.getTime();
        if (s.squaredDistanceTo(j) > 9 || ahora - ULTIMA_RED.getOrDefault(s.getUuid(), -1000L) < 200) {
            return;
        }
        ULTIMA_RED.put(s.getUuid(), ahora);
        j.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
        BlockPos pies = j.getBlockPos();
        if (mundo.getBlockState(pies).isAir()) {
            mundo.setBlockState(pies, Blocks.COBWEB.getDefaultState());
            REDES.put(pies, ahora + 100);
        }
    }
}
