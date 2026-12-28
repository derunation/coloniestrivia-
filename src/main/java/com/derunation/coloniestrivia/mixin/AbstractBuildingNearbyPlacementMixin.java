package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.employment.NearbyPlacement;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import com.minecolonies.core.colony.buildings.modules.AbstractAssignedCitizenModule;
import java.util.Map;
import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Wraps the building tick that runs all profession modules' automatic hiring. Only professions
 * that appear during this tick are considered for the Nearby Placement research.
 */
@Mixin(value = AbstractBuilding.class, remap = false)
public abstract class AbstractBuildingNearbyPlacementMixin {
    @Unique
    private Map<AbstractAssignedCitizenModule, Set<Integer>> coloniestrivia$beforeAutoHire;

    @Inject(method = "onColonyTick", at = @At("HEAD"), remap = false)
    private void coloniestrivia$captureAutoHires(IColony colony, CallbackInfo ci) {
        this.coloniestrivia$beforeAutoHire = NearbyPlacement.capture(colony, (IBuilding) (Object) this);
    }

    @Inject(method = "onColonyTick", at = @At("RETURN"), remap = false)
    private void coloniestrivia$relocateAutoHires(IColony colony, CallbackInfo ci) {
        Map<AbstractAssignedCitizenModule, Set<Integer>> before = this.coloniestrivia$beforeAutoHire;
        this.coloniestrivia$beforeAutoHire = null;
        NearbyPlacement.afterTick(colony, (IBuilding) (Object) this, before);
    }
}
