package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.GuardReach;
import com.derunation.coloniestrivia.combat.CombatReachProbe;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import com.minecolonies.core.entity.ai.workers.guard.MeleeCombatAI;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * MineColonies' melee AI only arms itself with the job's vanilla equipment type (sword for the
 * knight, axe for the huscarl). With an EXACT logistics weapon, e.g. a two-handed Epic Knights
 * sword for the huscarl, canAttack() would reject it forever. Equip the configured item instead.
 */
@Mixin(value = MeleeCombatAI.class, remap = false)
public abstract class MeleeCombatLogisticsMixin {
    @Shadow(remap = false)
    @Final
    private AbstractEntityAIGuard<?, ?> parentAI;

    @Inject(method = "canAttack", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$logisticsExactWeapon(CallbackInfoReturnable<Boolean> cir) {
        if (!(((TargetAIAccessor) this).coloniestrivia$getUser()
            instanceof AbstractEntityCitizen citizen)) {
            return;
        }
        Item exact = LogisticsService.exactMainhand(this.parentAI);
        if (exact == null) {
            // AUTO cavalry may use an Epic Fight SPEAR already present in the inventory. The
            // vanilla canAttack() below only accepts MineColonies' ItemSpear, so without this
            // fallback the extra spear types would never be chosen automatically.
            if (LogisticsService.autoMainhand(this.parentAI) && GuardReach.isCavalry(citizen)) {
                int spearSlot = LogisticsService.findEpicFightSpearSlot(citizen);
                if (spearSlot >= 0) {
                    CitizenItemUtils.setHeldItem(citizen, InteractionHand.MAIN_HAND, spearSlot);
                    cir.setReturnValue(true);
                }
            }
            return;
        }
        int slot = InventoryUtils.findFirstSlotInItemHandlerNotEmptyWith(
            citizen.getInventoryCitizen(), stack -> stack.getItem() == exact);
        if (slot < 0) {
            cir.setReturnValue(false);
            return;
        }
        CitizenItemUtils.setHeldItem(citizen, InteractionHand.MAIN_HAND, slot);
        cir.setReturnValue(true);
    }

    @Inject(method = "getAttackDistance", at = @At("RETURN"), cancellable = true, remap = false)
    private void coloniestrivia$weaponReachPathing(CallbackInfoReturnable<Double> cir) {
        CombatReachProbe.active("MeleeCombatLogisticsMixin");
        if (!(((TargetAIAccessor) this).coloniestrivia$getUser()
            instanceof AbstractEntityCitizen citizen)) {
            return;
        }
        double bonus = GuardReach.weaponReachBonus(citizen);
        if (bonus > 0.0D) {
            double base = cir.getReturnValue();
            double result = base + bonus;
            cir.setReturnValue(result);
            CombatReachProbe.pathing(citizen, bonus, base, result);
        }
    }
}
