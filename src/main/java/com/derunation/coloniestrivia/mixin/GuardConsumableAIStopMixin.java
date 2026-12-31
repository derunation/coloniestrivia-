package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.logistics.GuardConsumableService;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.AbstractAISkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pauses the guard's whole worker AI while a mod-managed potion is being drunk. Otherwise the
 * guard/combat state machine would call stopUsingItem (shield, bow, etc.) and interrupt the drink.
 */
@Mixin(value = AbstractAISkeleton.class, remap = false)
public abstract class GuardConsumableAIStopMixin {
    @Shadow
    protected AbstractEntityCitizen worker;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$pauseWhileDrinking(CallbackInfo ci) {
        if (GuardConsumableService.isDrinking(this.worker)) {
            ci.cancel();
        }
    }
}
