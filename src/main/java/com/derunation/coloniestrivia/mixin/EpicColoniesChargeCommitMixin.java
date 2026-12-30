package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.kenji.epic_colonies.gameasset.patch.CitizenEntityPatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Once the horse is in the straight charge, a damage-driven switch to GUARD_FLEE or GUARD_REGEN
 * must not suppress the single charge attack. The citizen still takes damage normally; only the
 * Epic Colonies "suppress combat goals" gate is ignored for this short committed window.
 */
@Mixin(value = CitizenEntityPatch.class, remap = false)
public abstract class EpicColoniesChargeCommitMixin {
    @Inject(method = "shouldSuppressCombatGoals", at = @At("HEAD"),
        cancellable = true, remap = false)
    private void coloniestrivia$allowCommittedChargeAttack(
        CallbackInfoReturnable<Boolean> cir
    ) {
        CitizenEntityPatch<?> self = (CitizenEntityPatch<?>) (Object) this;
        if (self.getOriginal() instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeCommitted(citizen)) {
            cir.setReturnValue(false);
        }
    }
}
