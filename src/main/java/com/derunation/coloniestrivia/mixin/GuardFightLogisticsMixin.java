package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Runs after MineColonies' own guard equipment handling. EXACT rules then equip/request the
 * configured item, while AUTO and NONE slots keep the vanilla behaviour (NONE additionally
 * suppresses vanilla requests via GuardToolRequestSuppressMixin).
 */
@Mixin(value = AbstractEntityAIFight.class, remap = false)
public abstract class GuardFightLogisticsMixin {
    @Inject(method = "prepare", at = @At("RETURN"), remap = false)
    private void coloniestrivia$applyLogisticsOnPrepare(
        CallbackInfoReturnable<IAIState> cir
    ) {
        Object self = this;
        if (self instanceof AbstractEntityAIFight<?, ?> fight) {
            LogisticsService.applyToGuard(fight);
        }
    }

    @Inject(method = "atBuildingActions", at = @At("RETURN"), remap = false)
    private void coloniestrivia$applyLogisticsAtBuilding(CallbackInfo ci) {
        Object self = this;
        if (self instanceof AbstractEntityAIFight<?, ?> fight) {
            LogisticsService.applyToGuard(fight);
        }
    }
}
