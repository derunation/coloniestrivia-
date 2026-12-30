package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.ai.statemachine.states.IState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.combat.AttackMoveAI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies' combat state machine re-runs AttackMoveAI.move every 10 ticks. Its pathing would
 * overwrite the charge navigation (or stop the horse at the normal attack distance), so it is
 * skipped while a charge is active. Epic Colonies already cancels the vanilla tryAttack path when
 * its Epic Fight patch is present; the charge goal also blocks the Epic Fight chase goal.
 */
@Mixin(value = AttackMoveAI.class, remap = false)
public abstract class CavalryChargeAttackMoveMixin {
    @Inject(method = "move", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$skipMoveDuringCharge(
        CallbackInfoReturnable<IState> cir
    ) {
        if (((TargetAIAccessor) this).coloniestrivia$getUser()
                instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeInProgress(citizen)) {
            cir.setReturnValue(null);
        }
    }
}
