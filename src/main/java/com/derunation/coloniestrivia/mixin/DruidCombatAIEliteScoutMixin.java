package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.EliteScout;
import com.minecolonies.core.entity.ai.workers.guard.DruidCombatAI;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * DruidCombatAI overrides TargetAI.searchNearbyTarget and uses EntityCitizen.hasLineOfSight
 * directly, so the base TargetAI sight redirect does not cover it.
 */
@Mixin(value = DruidCombatAI.class, remap = false)
public abstract class DruidCombatAIEliteScoutMixin {
    @Redirect(
        method = "searchNearbyTarget",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/core/entity/citizen/EntityCitizen;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$enhancedDruidSightLine(EntityCitizen user, Entity target) {
        if (EliteScout.isEnhancedGuard(user)) {
            int baseSearchRange = ((TargetAIAccessor) this).coloniestrivia$getSearchRange();
            return EliteScout.hasLineOfSight(
                user, target, EliteScout.doorSightRange(baseSearchRange)
            );
        }
        return user.hasLineOfSight(target);
    }
}
