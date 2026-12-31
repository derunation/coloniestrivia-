package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.entity.mobs.AbstractEntityMinecoloniesRaider;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import com.minecolonies.core.entity.mobs.aitasks.EntityAIBreakDoor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineColonies raiders break gates through their own door-breaking goal rather than a normal
 * block attack. This is the only gate-attacked trigger for Alarm Bell: while the raider's goal is
 * working on a MineColonies gate, temporarily gather that target colony's own nearby guards. The
 * base game's ungated patrol-point summons inside this same tick are replaced by the researched
 * alarm, so Alarm Bell really controls the whole gate-alarm feature.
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
        if (!(mob instanceof AbstractEntityMinecoloniesRaider raider)) {
            return;
        }
        IColony colony = raider.getColony();
        if (colony != null) {
            GuardCommandService.alertGate(server, colony, doorPos);
        }
    }

    /**
     * Suppress MineColonies' own temporary patrol-point assignment from this raid AI. That native
     * path is not gated by Alarm Bell and only affects patrol-task guards; the alarm above handles
     * the researched response consistently for all guard tasks of the attacked colony.
     */
    @Redirect(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/core/entity/ai/workers/guard/AbstractEntityAIGuard;canHelp(Lnet/minecraft/core/BlockPos;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$replaceNativeGateAlert(
        AbstractEntityAIGuard<?, ?> guardAI, BlockPos doorPos
    ) {
        return false;
    }
}
