package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import com.minecolonies.core.entity.mobs.aitasks.EntityAIBreakDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineColonies raiders break gates through their own door-breaking goal rather than a normal
 * block attack. While that goal is working on a MineColonies gate, give nearby guards the same
 * temporary defense response as player or arrow attacks.
 */
@Mixin(value = EntityAIBreakDoor.class, remap = false)
public abstract class RaiderBreakGateAidMixin {
    @Inject(method = "tick", at = @At("HEAD"), remap = false)
    private void coloniestrivia$alertGuardsWhileRaiderBreaksGate(CallbackInfo ci) {
        DoorInteractGoalAccessor access = (DoorInteractGoalAccessor) (Object) this;
        Mob mob = access.coloniestrivia$getMob();
        BlockPos doorPos = access.coloniestrivia$getDoorPos();
        if (mob == null || doorPos == null || !(mob.level() instanceof ServerLevel server)
            || !(server.getBlockState(doorPos).getBlock() instanceof AbstractBlockGate)) {
            return;
        }
        GuardCommandService.alertGate(server, doorPos);
    }
}
