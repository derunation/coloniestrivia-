package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.damagesource.StunType;

/**
 * Charge super-armor. Damage still applies normally, but a charging citizen cannot be put into
 * Epic Fight's hit/stun animation until the charge goal finishes. The horse is driven straight by
 * the charge goal, so this hit reaction is what would otherwise interrupt the charge before its
 * single attack lands.
 */
@Mixin(value = LivingEntityPatch.class, remap = false)
public abstract class EpicFightChargeStunMixin {
    @Inject(method = "applyStun", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$ignoreStunDuringCharge(
        StunType stunType, float stunTime, CallbackInfoReturnable<Boolean> cir
    ) {
        LivingEntityPatch<?> self = (LivingEntityPatch<?>) (Object) this;
        if (self.getOriginal() instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeProtected(citizen)) {
            CavalryChargeGoal.onStunBlocked(citizen, stunType);
            cir.setReturnValue(false);
        }
    }
}
