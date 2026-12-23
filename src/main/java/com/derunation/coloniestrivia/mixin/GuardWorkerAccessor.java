package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.AbstractAISkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the worker field inherited by MineColonies guard AI classes. */
@Mixin(AbstractAISkeleton.class)
public interface GuardWorkerAccessor {
    @Accessor("worker")
    AbstractEntityCitizen coloniestrivia$getWorker();
}
