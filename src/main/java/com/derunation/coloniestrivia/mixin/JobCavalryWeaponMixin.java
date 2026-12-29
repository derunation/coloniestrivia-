package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.minecolonies.api.equipment.registry.EquipmentTypeEntry;
import com.minecolonies.core.colony.jobs.guard.JobCavalry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both EntityAICavalry (toolsNeeded) and CavalryCombatAI (canAttack) obtain their weapon type
 * through this static method. Pointing it at our combined equipment type makes the AI both check
 * for and request MineColonies' spear or any Epic Fight SPEAR-category spear.
 */
@Mixin(value = JobCavalry.class, remap = false)
public abstract class JobCavalryWeaponMixin {
    @Inject(method = "getWeaponType", at = @At("HEAD"), cancellable = true, remap = false)
    private static void coloniestrivia$cavalrySpearType(
        CallbackInfoReturnable<EquipmentTypeEntry> cir
    ) {
        cir.setReturnValue(CavalryEquipmentTypes.get());
    }
}
