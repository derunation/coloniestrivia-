package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.ai.workers.util.GuardGear;
import com.minecolonies.core.colony.jobs.guard.JobHuscarl;
import com.minecolonies.core.colony.jobs.guard.JobKnight;
import com.minecolonies.core.entity.ai.workers.guard.EntityAIMelee;
import java.util.List;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineColonies adds a shield gear entry to every melee guard even though its own Huscarl
 * description and combat AI forbid shields. Remove that entry for the huscarl so it neither
 * requests nor equips a shield in vanilla AUTO mode either.
 */
@Mixin(value = EntityAIMelee.class, remap = false)
public abstract class EntityAIMeleeHuscarlShieldMixin {
    @Inject(method = "<init>", at = @At("RETURN"), remap = false)
    private void coloniestrivia$removeHuscarlShield(JobKnight job, CallbackInfo ci) {
        if (!(job instanceof JobHuscarl)) {
            return;
        }
        List<List<GuardGear>> lists =
            ((GuardGearListsAccessor) (Object) this).coloniestrivia$getItemsNeeded();
        for (List<GuardGear> gear : lists) {
            gear.removeIf(item -> item.getType() == EquipmentSlot.OFFHAND);
        }
    }
}
