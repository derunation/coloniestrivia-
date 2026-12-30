package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.employment.TrainingStudentHiring;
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
 * Adds the training settings module to the archery range and combat academy after MineColonies
 * has built their normal module lists. Injecting at production time also covers buildings that
 * already exist in an old save.
 */
@Mixin(value = BuildingEntry.class, remap = false)
public abstract class BuildingEntryTrainingSettingsMixin {
    @Inject(method = "produceBuilding", at = @At("HEAD"), remap = false)
    private void coloniestrivia$addTrainingSettings(
        BlockPos position, IColony colony, CallbackInfoReturnable<IBuilding> cir
    ) {
        TrainingStudentHiring.ensureSettingsProducer((BuildingEntry) (Object) this);
    }

    @Inject(method = "produceBuildingView", at = @At("HEAD"), remap = false)
    private void coloniestrivia$addTrainingSettingsView(
        BlockPos position, IColonyView colony, CallbackInfoReturnable<IBuildingView> cir
    ) {
        TrainingStudentHiring.ensureSettingsProducer((BuildingEntry) (Object) this);
    }
}
