package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import com.minecolonies.core.entity.pathfinding.navigation.EntityNavigationUtils;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Temporary RTS override. While an order exists for this guard, decide() walks toward the
 * per-guard formation slot instead of the guard/patrol/follow reference point. Combat states in
 * AbstractEntityAIFight are untouched; when the order expires (MOVE: after all guards arrive plus
 * 10s; HOLD: until replaced) the original decide() runs again.
 */
@Mixin(value = AbstractEntityAIGuard.class, remap = false)
public abstract class GuardCommandMixin {
    @Inject(method = "decide", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$applyGuardCommand(CallbackInfoReturnable<IAIState> cir) {
        AbstractEntityCitizen worker = ((GuardWorkerAccessor) (Object) this).coloniestrivia$getWorker();
        if (worker == null) {
            return;
        }
        BlockPos target = GuardCommandService.targetFor(worker);
        if (target == null) {
            return;
        }
        EntityNavigationUtils.walkToPos(worker, target, 2, false);
        cir.setReturnValue(null);
    }
}
