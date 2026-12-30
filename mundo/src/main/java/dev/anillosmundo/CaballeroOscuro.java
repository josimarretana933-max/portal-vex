package dev.anillosmundo;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** El caballero que guarda el santuario. No se mueve ni se puede herir. */
public class CaballeroOscuro extends PathAwareEntity {
    public CaballeroOscuro(EntityType<? extends PathAwareEntity> tipo, World world) {
        super(tipo, world);
        setAiDisabled(true);
        setPersistent();
        equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
    }

    @Override
    protected ActionResult interactMob(PlayerEntity jugador, Hand mano) {
        if (mano == Hand.MAIN_HAND && jugador instanceof ServerPlayerEntity j) Misiones.hablar(j, false);
        return ActionResult.success(getWorld().isClient);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource fuente) {
        return !fuente.isOf(net.minecraft.entity.damage.DamageTypes.GENERIC_KILL);
    }

    @Override
    public boolean isPushable() {
        return false;
    }
}
