package dev.ascendancy;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.item.Item;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Habitantes con skin propia: hablan, y se acuerdan si les pegas. */
public class Npc extends PathAwareEntity {
    public static final String[] NOMBRES = {"temple_keeper", "king", "witch", "blacksmith", "guard", "merchant", "innkeeper", "farmer"};
    public static final List<EntityType<Npc>> TIPOS = new ArrayList<>();

    private final NbtCompound golpes = new NbtCompound();
    private ServerPlayerEntity hablando;
    private int ultimoGolpe = -100;

    public Npc(EntityType<? extends Npc> tipo, World mundo) {
        super(tipo, mundo);
        setPersistent();
    }

    public static void registrar() {
        int[] colores = {0xe9ddc4, 0xb9303a, 0x6b3f7a, 0x55372a, 0x5d626c, 0x3b6b3f, 0x8c2f2f, 0xc9a227};
        for (int i = 0; i < NOMBRES.length; i++) {
            Identifier id = Identifier.of(Ascendancy.ID, NOMBRES[i]);
            EntityType<Npc> tipo = EntityType.Builder.<Npc>create(Npc::new, SpawnGroup.MISC)
                    .dimensions(0.6f, 1.8f).build(NOMBRES[i]);
            Registry.register(Registries.ENTITY_TYPE, id, tipo);
            FabricDefaultAttributeRegistry.register(tipo, atributos());
            Item huevo = new SpawnEggItem(tipo, colores[i], 0xf0b489, new Item.Settings());
            Contenido.alta(NOMBRES[i] + "_spawn_egg", huevo);
            TIPOS.add(tipo);
        }
        PayloadTypeRegistry.playS2C().register(Red.Dialogo.ID, Red.Dialogo.CODEC);
        PayloadTypeRegistry.playC2S().register(Red.FinDialogo.ID, Red.FinDialogo.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Red.FinDialogo.ID, (p, contexto) -> {
            if (contexto.player().getServerWorld().getEntityById(p.entidad()) instanceof Npc n && n.hablando == contexto.player()) {
                n.hablando = null;
            }
        });
        // Mientras hablas con alguien nada puede hacerte daño.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entidad, fuente, cantidad) ->
                !(entidad instanceof ServerPlayerEntity j && !fuente.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)
                        && !j.getWorld().getEntitiesByClass(Npc.class, j.getBoundingBox().expand(8), n -> n.hablando == j).isEmpty()));
    }

    private static DefaultAttributeContainer.Builder atributos() {
        return MobEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 40)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.3)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 5)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 24);
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new Goal() {
            {
                setControls(EnumSet.of(Control.MOVE, Control.LOOK));
            }

            @Override
            public boolean canStart() {
                return hablando != null;
            }

            @Override
            public void tick() {
                if (hablando != null) {
                    getNavigation().stop();
                    getLookControl().lookAt(hablando, 30, 30);
                }
            }
        });
        goalSelector.add(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.add(3, new WanderAroundFarGoal(this, 0.5, 0.0005f));
        goalSelector.add(4, new LookAtEntityGoal(this, PlayerEntity.class, 8));
        goalSelector.add(5, new LookAroundGoal(this));
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        if (hablando != null && (hablando.isRemoved() || hablando.isDead() || squaredDistanceTo(hablando) > 64)) {
            hablando = null;
        }
        if (getTarget() instanceof PlayerEntity j && (!j.isAlive() || j.isCreative() || j.isSpectator())) {
            setTarget(null);
        }
        if (getTarget() == null && age % 10 == 0) {
            PlayerEntity j = getWorld().getClosestPlayer(getX(), getY(), getZ(), 16,
                    e -> e instanceof PlayerEntity p && !p.isCreative() && !p.isSpectator() && golpes.getInt(p.getUuidAsString()) >= 2);
            setTarget(j);
        }
    }

    @Override
    protected ActionResult interactMob(PlayerEntity jugador, Hand mano) {
        if (mano != Hand.MAIN_HAND || getTarget() != null) {
            return ActionResult.PASS;
        }
        if (jugador instanceof ServerPlayerEntity j) {
            hablar(j, false);
        }
        return ActionResult.success(getWorld().isClient);
    }

    private void hablar(ServerPlayerEntity j, boolean golpeado) {
        hablando = j;
        ServerPlayNetworking.send(j, new Red.Dialogo(getId(), golpeado));
    }

    /** No mueren. El primer golpe puede ser sin querer; el segundo no se perdona. */
    @Override
    public boolean damage(DamageSource fuente, float cantidad) {
        if (fuente.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.damage(fuente, cantidad);
        }
        if (fuente.getAttacker() instanceof ServerPlayerEntity j && !j.isCreative() && age - ultimoGolpe > 20) {
            ultimoGolpe = age;
            int veces = golpes.getInt(j.getUuidAsString()) + 1;
            golpes.putInt(j.getUuidAsString(), veces);
            if (veces == 1) {
                hablar(j, true);
            } else {
                hablando = null;
                setTarget(j);
            }
        }
        return false;
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.put("golpes", golpes.copy());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        golpes.copyFrom(nbt.getCompound("golpes"));
    }
}
