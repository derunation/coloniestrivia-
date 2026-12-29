package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.GuardReach;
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
        if (bonus > 0.0D) {
            cir.setReturnValue(cir.getReturnValue() + (float) bonus);
        }
    }
}
