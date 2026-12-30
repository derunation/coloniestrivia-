package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.EliteScout;
import com.minecolonies.core.entity.ai.workers.guard.DruidCombatAI;
import com.minecolonies.core.entity.ai.workers.guard.MeleeCombatAI;
import com.minecolonies.core.entity.ai.workers.guard.RangeCombatAI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Besides the normal NO_TARGET scan, each guard combat AI registers an 80-tick busy-group target
 * scan (while needing an item or while its inventory is full). Use the same 40-tick interval
 * there for an enhanced guard, leaving the 5-tick threat-table checks alone.
 */
@Mixin(value = {MeleeCombatAI.class, RangeCombatAI.class, DruidCombatAI.class}, remap = false)
public abstract class GuardBusySearchEliteScoutMixin {
    @ModifyConstant(
        method = "<init>",
        constant = @Constant(intValue = 80),
        remap = false
    )
    private int coloniestrivia$enhanceBusySearchInterval(int original) {
        return EliteScout.isEnhancedGuard(((TargetAIAccessor) this).coloniestrivia$getUser())
            ? EliteScout.ENHANCED_SEARCH_INTERVAL_TICKS : original;
    }
}
