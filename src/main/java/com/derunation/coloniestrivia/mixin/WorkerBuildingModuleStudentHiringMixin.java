package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.employment.TrainingStudentHiring;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Student-first automatic hiring for training buildings. The injection is on the generic worker
 * module so it also covers WorkAtHomeBuildingModule, which archery ranges and combat academies use
 * for their trainee jobs. Buildings without the training settings module are left untouched.
 */
@Mixin(value = WorkerBuildingModule.class, remap = false)
public abstract class WorkerBuildingModuleStudentHiringMixin {
    @Inject(method = "onColonyTick", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$hireStudentFirst(IColony colony, CallbackInfo ci) {
        WorkerBuildingModule module = (WorkerBuildingModule) (Object) this;
        if (TrainingStudentHiring.tryHireStudent(module.getBuilding(), module, colony)) {
            ci.cancel();
        }
    }
}
