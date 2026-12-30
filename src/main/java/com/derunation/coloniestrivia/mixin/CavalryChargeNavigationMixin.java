package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.AbstractAdvancedPathNavigate;
import com.minecolonies.core.entity.pathfinding.navigation.MinecoloniesAdvancedPathNavigate;
import com.minecolonies.core.entity.pathfinding.pathjobs.AbstractPathJob;
import com.minecolonies.core.entity.pathfinding.pathresults.PathResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The charge drives the horse directly from the goal, so the rider's MineColonies navigation must
 * stay out of the way for the committed charge. Blocking setPathJob prevents a damage-driven flee
 * or regen goal from creating a new path during the charge.
 */
@Mixin(value = MinecoloniesAdvancedPathNavigate.class, remap = false)
public abstract class CavalryChargeNavigationMixin {
    @Inject(method = "setPathJob", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$blockNavigationDuringDirectCharge(
        AbstractPathJob job, BlockPos destination, double speedFactor, boolean safeDestination,
        CallbackInfoReturnable<PathResult<?>> cir
    ) {
        Mob entity = ((AbstractAdvancedPathNavigate) (Object) this).getOurEntity();
        if (entity instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeCommitted(citizen)) {
            cir.setReturnValue(null);
        }
    }
}
