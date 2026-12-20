package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies Tweaks counts a building's empty/total slots by reading block entities from the
 * client level. Far-away containers are not in that level, so the counter becomes 0/0. While the
 * Tweaks counter is ticked, ask our server endpoint for the authoritative counts instead of
 * letting the client-side walk publish placeholder numbers. This target is an optional mod: if
 * Tweaks is absent the mixin simply does not apply.
 */
@Mixin(targets = "steve_gall.minecolonies_tweaks.core.common.building.BuildingEmptySlotCounter", remap = false)
public abstract class BuildingEmptySlotCounterMixin {
    @Shadow
    @Final
    private IBuildingView buildingView;

    @Shadow
    private int emptySlots;

    @Shadow
    private int totalSlots;

    @Unique
    private int coloniestrivia$slotsRequestCooldown;

    @Inject(method = "update", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$useRemoteSlots(CallbackInfoReturnable<Boolean> cir) {
        if (this.coloniestrivia$slotsRequestCooldown > 0) {
            this.coloniestrivia$slotsRequestCooldown--;
        }
        if (this.coloniestrivia$slotsRequestCooldown <= 0) {
            boolean sent = RemoteBuildingData.requestSlots(this.buildingView);
            this.coloniestrivia$slotsRequestCooldown = 20;
            if (!sent) {
                return; // no compatible endpoint: leave the Tweaks local fallback in charge
            }
        }

        RemoteBuildingData.SlotStats stats = RemoteBuildingData.slotStats(this.buildingView.getID());
        if (stats == null) {
            // Do not show 0/0 while the first answer is in flight.
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }
        this.emptySlots = stats.emptySlots();
        this.totalSlots = stats.totalSlots();
        cir.setReturnValue(true);
        cir.cancel();
    }
}
