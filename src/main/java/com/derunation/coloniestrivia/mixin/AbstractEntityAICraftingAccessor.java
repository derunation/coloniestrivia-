package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.requestable.crafting.PublicCrafting;
import com.minecolonies.api.crafting.IRecipeStorage;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.core.entity.ai.workers.crafting.AbstractEntityAICrafting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Accesses AbstractEntityAICrafting's recipe/request fields from the alchemist subclass. */
@Mixin(value = AbstractEntityAICrafting.class, remap = false)
public interface AbstractEntityAICraftingAccessor {
    @Accessor(value = "currentRecipeStorage", remap = false)
    IRecipeStorage coloniestrivia$getCurrentRecipeStorage();

    @Accessor(value = "currentRecipeStorage", remap = false)
    void coloniestrivia$setCurrentRecipeStorage(IRecipeStorage value);

    @Accessor(value = "currentRequest", remap = false)
    IRequest<? extends PublicCrafting> coloniestrivia$getCurrentRequest();

    @Accessor(value = "currentRequest", remap = false)
    void coloniestrivia$setCurrentRequest(IRequest<? extends PublicCrafting> value);

    @Invoker(value = "getNextCraftingState", remap = false)
    IAIState coloniestrivia$getNextCraftingState();
}
