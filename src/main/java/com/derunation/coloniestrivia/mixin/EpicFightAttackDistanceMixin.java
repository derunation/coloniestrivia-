package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.derunation.coloniestrivia.combat.GuardReach;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.data.conditions.entity.TargetInDistance;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Epic Colonies builds its guard attack series with Epic Fight's TargetInDistance condition, using
 * the global Min/Max Attack Distance config. For MineColonies citizens, align the upper bound of
 * ATTACK conditions (min > 0) with the same effective reach used by the pathing stop distance and
 * Epic Fight's collider/getReach. The vanilla attack condition allows up to 3.0 while the actual
 * stop distance is 2.0, which made long weapons start attacks outside their hitbox and repeatedly
 * whiff. Conditions with min == 0 (guard, dodge and mounted behaviours) are intentionally left
 * untouched so their original distance semantics are preserved.
 */
@Mixin(value = TargetInDistance.class, remap = false)
public abstract class EpicFightAttackDistanceMixin {
    @Shadow(remap = false)
    private double min;

    @Shadow(remap = false)
    private double max;

    @Inject(method = "predicate", at = @At("HEAD"), cancellable = true, remap = false)
    private void coloniestrivia$extendGuardAttackDistance(
        LivingEntityPatch<?> patch, CallbackInfoReturnable<Boolean> cir
    ) {
        if (patch == null) {
            return;
        }
        LivingEntity target = patch.getTarget();
        if (target == null) {
            cir.setReturnValue(false);
            return;
        }
        LivingEntity original = patch.getOriginal();
        if (!(original instanceof AbstractEntityCitizen citizen) || this.min <= 0.0D
            || this.max < 2.0D) {
            return;
        }
        double bonus = GuardReach.attackDistanceBonus(citizen);
        boolean epicFightSpear = "SPEAR".equalsIgnoreCase(
            LogisticsService.epicFightWeaponCategory(citizen.getMainHandItem()));
        boolean cavalryPolearm = GuardReach.isCavalry(citizen)
            && CavalryEquipmentTypes.isEpicFightPolearm(citizen.getMainHandItem());
        if (bonus <= 0.0D && !epicFightSpear && !cavalryPolearm) {
            return;
        }
        // 2.0 + bonus on foot and 2.4 + 1.2 * bonus for cavalry. This matches
        // MeleeCombatAI.getAttackDistance() and EpicFightGuardReachMixin.getReach().
        double extendedMax = GuardReach.guardAttackReach(citizen);
        double distanceSqr = original.distanceToSqr(target);
        cir.setReturnValue(this.min * this.min < distanceSqr
            && distanceSqr < extendedMax * extendedMax);
    }
}
