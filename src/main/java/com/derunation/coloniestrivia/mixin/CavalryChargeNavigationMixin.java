package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.pathfinding.navigation.AbstractAdvancedPathNavigate;
import com.minecolonies.core.entity.pathfinding.navigation.MinecoloniesAdvancedPathNavigate;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Epic Fight's AttackAnimation calls the rider's navigation.stop() while it turns toward a target
 * during the attack wind-up. Vanilla Mob.getMoveControl() redirects the rider's movement control
 * to the horse, so that stop call would halt the charge exactly before the hit. Suppress only
 * that stop while the single charge-triggered attack animation is active.
 */
@Mixin(value = MinecoloniesAdvancedPathNavigate.class, remap = false)
public abstract class CavalryChargeNavigationMixin {
    @Inject(method = "stop", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$keepChargeNavigation(CallbackInfo ci) {
        Mob entity = ((AbstractAdvancedPathNavigate) (Object) this).getOurEntity();
        if (entity instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeInProgress(citizen)
            && CavalryChargeGoal.isChargeAttackActive(citizen)) {
            ci.cancel();
        }
    }
}
