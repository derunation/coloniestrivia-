package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.entity.ai.combat.TargetAI;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reads TargetAI's user field; it is inherited by guard combat AIs and cannot be @Shadow-ed there. */
@Mixin(value = TargetAI.class, remap = false)
public interface TargetAIAccessor {
    @Accessor(value = "user", remap = false)
    Mob coloniestrivia$getUser();

    @Invoker(value = "getSearchRange", remap = false)
    int coloniestrivia$getSearchRange();
}
