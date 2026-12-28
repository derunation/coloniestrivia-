package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.equipment.registry.EquipmentTypeEntry;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIBasic;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIFight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * When a guard slot has a logistics rule (EXACT or NONE), MineColonies' generic Tool request for
 * that slot is suppressed; the logistics channel creates a precise item request instead.
 */
@Mixin(value = AbstractEntityAIBasic.class, remap = false)
public abstract class GuardToolRequestSuppressMixin {
    @Inject(method = "checkForToolOrWeapon(Lcom/minecolonies/api/equipment/registry/EquipmentTypeEntry;)Z",
        at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$suppressWeaponRequest(
        EquipmentTypeEntry toolType, CallbackInfoReturnable<Boolean> cir
    ) {
        Object self = this;
        if (self instanceof AbstractEntityAIFight<?, ?> fight
            && LogisticsService.suppressesRequest(fight, toolType)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "checkForToolOrWeaponAsync", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$suppressArmorRequest(
        EquipmentTypeEntry toolType, int minLevel, int maxLevel, CallbackInfo ci
    ) {
        Object self = this;
        if (self instanceof AbstractEntityAIFight<?, ?> fight
            && LogisticsService.suppressesRequest(fight, toolType)) {
            ci.cancel();
        }
    }
}
