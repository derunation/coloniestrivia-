package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.enchant.EnchanterSettings;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the enchanter settings page and the custom request resolver module to the vanilla
 * MineColonies enchanter building entry before a building or view is produced. This also covers
 * enchanter huts that already exist in an old save.
 */
@Mixin(value = BuildingEntry.class, remap = false)
public abstract class BuildingEntryEnchanterMixin {
    @Inject(method = "produceBuilding", at = @At("HEAD"), remap = false)
    private void coloniestrivia$addEnchanterModules(
        BlockPos position, IColony colony, CallbackInfoReturnable<IBuilding> cir
    ) {
        EnchanterSettings.ensureProducers((BuildingEntry) (Object) this);
    }

    @Inject(method = "produceBuildingView", at = @At("HEAD"), remap = false)
    private void coloniestrivia$addEnchanterModuleViews(
        BlockPos position, IColonyView colony, CallbackInfoReturnable<IBuildingView> cir
    ) {
        EnchanterSettings.ensureProducers((BuildingEntry) (Object) this);
    }
}
