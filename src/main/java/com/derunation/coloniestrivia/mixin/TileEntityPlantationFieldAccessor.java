package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.colony.IColony;
import com.minecolonies.core.tileentities.TileEntityPlantationField;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Allows a far-away field placeholder to use the already synced colony view. */
@Mixin(value = TileEntityPlantationField.class, remap = false)
public interface TileEntityPlantationFieldAccessor {
    @Accessor(value = "currentColony", remap = false)
    void coloniestrivia$setCurrentColony(IColony colony);
}
