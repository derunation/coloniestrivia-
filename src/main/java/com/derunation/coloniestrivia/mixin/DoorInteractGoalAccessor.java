package com.derunation.coloniestrivia.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.DoorInteractGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the protected door position and mob of vanilla's door-interaction goal. */
@Mixin(value = DoorInteractGoal.class, remap = false)
public interface DoorInteractGoalAccessor {
    @Accessor(value = "doorPos", remap = false)
    BlockPos coloniestrivia$getDoorPos();

    @Accessor(value = "mob", remap = false)
    Mob coloniestrivia$getMob();
}
