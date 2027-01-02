package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.AbstractAISkeleton;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Reads the protected fields declared on AbstractAISkeleton. They cannot be @Shadow-ed from a
 * mixin targeting the EntityAIWorkAlchemist subclass, so subclasses use this accessor instead.
 */
@Mixin(value = AbstractAISkeleton.class, remap = false)
public interface AbstractAISkeletonAccessor {
    @Accessor(value = "job", remap = false)
    IJob<?> coloniestrivia$getJob();

    @Accessor(value = "worker", remap = false)
    AbstractEntityCitizen coloniestrivia$getWorker();

    @Accessor(value = "world", remap = false)
    ServerLevel coloniestrivia$getWorld();
}
