package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import com.minecolonies.core.entity.ai.workers.guard.DruidCombatAI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies' DruidCombatAI considers every threat-table owner with a current target (including
 * allied citizens/druids) and every player hurt by any mob in the last 600 ticks to be attackable.
 * Its support-effect marker also disappears immediately for instant HEAL. Restore the colony's
 * normal friendly-fire rule here: same-colony citizens are never targets, and players are only
 * valid if MineColonies' own guard targeting accepts them (hostile rank / valid colony attacker).
 */
@Mixin(value = DruidCombatAI.class, remap = false)
public abstract class DruidCombatAIMixin {
    @Shadow(remap = false)
    protected Mob user;

    @Inject(method = "isAttackableTarget", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$rejectFriendlyDrugTargets(
        LivingEntity entity, CallbackInfoReturnable<Boolean> cir
    ) {
        if (!(this.user instanceof AbstractEntityCitizen citizen) || entity == null || entity == citizen) {
            return;
        }
        if (entity instanceof Player player) {
            if (!AbstractEntityAIGuard.isAttackableTarget(citizen, player)) {
                cir.setReturnValue(false);
            }
            return;
        }
        if (entity instanceof AbstractEntityCitizen other
            && citizen.getCitizenColonyHandler() != null
            && other.getCitizenColonyHandler() != null
            && citizen.getCitizenColonyHandler().getColonyId() != 0
            && citizen.getCitizenColonyHandler().getColonyId()
                == other.getCitizenColonyHandler().getColonyId()) {
            // Druids/guards/citizens of the same colony are allies, even while one has a target.
            cir.setReturnValue(false);
        }
    }
}
