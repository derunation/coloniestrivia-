package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the server-side patrol target list for snapshot/cancel support. */
@Mixin(AbstractBuildingGuards.class)
public interface GuardPatrolAccessor {
    @Accessor("patrolTargets")
    List<BlockPos> coloniestrivia$getPatrolTargets();

    @Accessor("guardPos")
    BlockPos coloniestrivia$getGuardPos();
}
