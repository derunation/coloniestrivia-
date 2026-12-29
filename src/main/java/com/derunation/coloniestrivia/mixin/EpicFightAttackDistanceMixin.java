package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.GuardReach;
import com.derunation.coloniestrivia.combat.CombatReachProbe;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.data.conditions.entity.TargetInDistance;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.item.CapabilityItem;

/**
 * Epic Colonies builds its guard attack series with Epic Fight's TargetInDistance condition, using
 * the global Min/Max Attack Distance config. Extend the condition's upper bound for MineColonies
 * citizens by the main-hand weapon's entity-interaction-range bonus, so long weapons can actually
 * start their Epic Fight attacks at the same reach shown on the item. Conditions with max below
 * 2.0 (short dodge steps) are intentionally left untouched.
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
        CombatReachProbe.active("EpicFightAttackDistanceMixin");
        if (patch == null) {
            return;
        }
        LivingEntity target = patch.getTarget();
        if (target == null) {
            cir.setReturnValue(false);
            return;
        }
        LivingEntity original = patch.getOriginal();
        if (!(original instanceof AbstractEntityCitizen citizen) || this.max < 2.0D) {
            return;
        }
        double bonus = GuardReach.attackDistanceBonus(citizen);
        if (bonus <= 0.0D) {
            return;
        }
        double extendedMax = this.max + bonus;
        double distanceSqr = original.distanceToSqr(target);
        CapabilityItem capability = EpicFightCapabilities
            .getItemCapability(citizen.getMainHandItem()).orElse(null);
        String category = capability == null ? "none"
            : String.valueOf(capability.getWeaponCategory());
        String style = capability == null ? "none"
            : String.valueOf(capability.getStyle(patch));
        CombatReachProbe.condition(citizen, this.min, this.max, extendedMax, distanceSqr,
            Math.sqrt(distanceSqr), category, style);
        cir.setReturnValue(this.min * this.min < distanceSqr
            && distanceSqr < extendedMax * extendedMax);
    }
}
