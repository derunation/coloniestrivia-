package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the research a worker module requires before its automatic hiring may run. */
@Mixin(value = WorkerBuildingModule.class, remap = false)
public interface WorkerBuildingModuleAccessor {
    @Accessor(value = "researchRequirement", remap = false)
    ResourceLocation coloniestrivia$researchRequirement();
}
