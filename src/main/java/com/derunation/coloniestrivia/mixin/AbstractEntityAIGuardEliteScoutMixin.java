package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.EliteScout;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Doubles only the base pursuit/task distance. The caller still adds the guard's unchanged attack
 * distance afterwards, so a melee attack's reach, archer range and druid range are not widened.
 */
@Mixin(value = AbstractEntityAIGuard.class, remap = false)
public abstract class AbstractEntityAIGuardEliteScoutMixin {
    @Inject(method = "getPersecutionDistance", at = @At("RETURN"), cancellable = true, remap = false)
    private void coloniestrivia$doubleBaseTaskDistance(CallbackInfoReturnable<Integer> cir) {
        AbstractEntityCitizen worker = ((GuardWorkerAccessor) this).coloniestrivia$getWorker();
        if (EliteScout.isEnhancedGuard(worker)) {
            cir.setReturnValue(cir.getReturnValue() * (int) EliteScout.TASK_DISTANCE_MULTIPLIER);
        }
    }
}
