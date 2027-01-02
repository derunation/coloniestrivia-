package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.util.Tuple;
import com.minecolonies.core.colony.buildings.AbstractBuilding;
import com.minecolonies.core.entity.ai.workers.AbstractEntityAIBasic;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Accesses AbstractEntityAIBasic fields inherited by the alchemist AI subclass. */
@Mixin(value = AbstractEntityAIBasic.class, remap = false)
public interface AbstractEntityAIBasicAccessor {
    @Accessor(value = "building", remap = false)
    AbstractBuilding coloniestrivia$getBuildingField();

    @Accessor(value = "needsCurrently", remap = false)
    void coloniestrivia$setNeedsCurrently(Tuple<Predicate<ItemStack>, Integer> value);

    @Invoker(value = "walkToBuilding", remap = false)
    boolean coloniestrivia$walkToBuilding();

    @Invoker(value = "wantInventoryDumped", remap = false)
    boolean coloniestrivia$wantInventoryDumped();

    @Invoker(value = "getPrimarySkillLevel", remap = false)
    int coloniestrivia$getPrimarySkillLevel();

    @Invoker(value = "checkIfRequestForItemExistOrCreateAsync", remap = false)
    boolean coloniestrivia$requestItem(ItemStack stack);
}
