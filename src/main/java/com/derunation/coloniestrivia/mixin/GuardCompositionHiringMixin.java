package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.buildings.modules.GuardBuildingModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Enforces the mod-managed slots of a saved troop composition before MineColonies' normal guard
 * auto-hire runs. Specific deficits are filled with threshold/eligible candidates; AUTO slots let
 * the native module hiring run as before.
 */
@Mixin(value = GuardBuildingModule.class, remap = false)
public abstract class GuardCompositionHiringMixin {
    @Inject(method = "onColonyTick", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$applyGuardComposition(IColony colony, CallbackInfo ci) {
        GuardBuildingModule module = (GuardBuildingModule) (Object) this;
        if (TroopCompositionService.beforeGuardModuleTick(module, colony)) {
            ci.cancel();
        }
    }
}
