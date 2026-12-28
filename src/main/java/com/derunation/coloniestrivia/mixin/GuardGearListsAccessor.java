package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.ai.workers.util.GuardGear;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIFight;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes the guard gear tiers so the huscarl can drop its unused offhand shield entry. */
@Mixin(value = AbstractEntityAIFight.class, remap = false)
public interface GuardGearListsAccessor {
    @Accessor(value = "itemsNeeded", remap = false)
    List<List<GuardGear>> coloniestrivia$getItemsNeeded();
}
