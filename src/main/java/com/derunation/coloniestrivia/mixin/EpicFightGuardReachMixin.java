package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.derunation.coloniestrivia.combat.GuardReach;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Epic Fight's Collider only adds the entity's {@code ENTITY_INTERACTION_RANGE} attribute to the
 * attack collider for players. MineColonies guards are non-player entities, so Epic Knights weapons
 * with a "+X entity interaction range" modifier would not gain that reach in their attack
 * animations. Add the same main-hand item bonus for citizens.
 */
@Mixin(value = LivingEntityPatch.class, remap = false)
public abstract class EpicFightGuardReachMixin {
    @Inject(method = "getReach", at = @At("RETURN"), cancellable = true, remap = false)
    private void coloniestrivia$addGuardWeaponReach(
        InteractionHand hand, CallbackInfoReturnable<Float> cir
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return;
        }
        LivingEntity original = ((LivingEntityPatch<?>) (Object) this).getOriginal();
        if (!(original instanceof AbstractEntityCitizen citizen)) {
            return;
        }
        double bonus = GuardReach.weaponReachBonus(citizen);
        boolean epicFightSpear = "SPEAR".equalsIgnoreCase(
            LogisticsService.epicFightWeaponCategory(citizen.getMainHandItem()));
        boolean cavalryPolearm = GuardReach.isCavalry(citizen)
            && CavalryEquipmentTypes.isEpicFightPolearm(citizen.getMainHandItem());
        // Epic Fight's own spear capability has no entity-interaction-range modifier. Its
        // category still needs the same collider alignment as reached modded spears, otherwise
        // pathing stops at 2.0/2.4 while the spear collider remains at 1.0.
        if (bonus > 0.0D || epicFightSpear || cavalryPolearm) {
            float base = cir.getReturnValue();
            // Match the guard collider to the weapon reach instead of only adding the bonus to
            // the capability's small base reach. Mounted cavalry starts attacks at a conservative
            // distance (see GuardReach.mountedCavalryAttackReach), but the collider keeps the
            // full reach so the attack still connects.
            float result = (float) Math.max(base, GuardReach.guardAttackReach(citizen));
            cir.setReturnValue(result);
        }
    }
}
