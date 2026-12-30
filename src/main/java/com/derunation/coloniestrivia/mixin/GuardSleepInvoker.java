package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Wakes a sleeping formation guard before Shared Enmity sends it into combat. */
@Mixin(value = AbstractEntityAIGuard.class, remap = false)
public interface GuardSleepInvoker {
    @Invoker(value = "stopSleeping", remap = false)
    void coloniestrivia$stopSleeping();
}
