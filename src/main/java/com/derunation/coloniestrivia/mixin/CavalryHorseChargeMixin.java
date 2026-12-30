package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.other.cavalry.CavalryHorseEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies dismounts a rider as soon as damage pushes the horse's combat cooldown over 66% of
 * its max health. While a charge is active the horse is allowed to remain combat-ready so incoming
 * arrows or melee hits cannot dismount the rider in the middle of the charge. The combat cooldown
 * is still accumulated; the horse may still become unavailable after the charge ends.
 */
@Mixin(value = CavalryHorseEntity.class, remap = false)
public abstract class CavalryHorseChargeMixin {
    @Inject(method = "isReadyForCombat", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$stayReadyDuringCharge(CallbackInfoReturnable<Boolean> cir) {
        CavalryHorseEntity horse = (CavalryHorseEntity) (Object) this;
        if (horse.getControllingPassenger() instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeProtected(citizen)) {
            cir.setReturnValue(true);
        }
    }
}
