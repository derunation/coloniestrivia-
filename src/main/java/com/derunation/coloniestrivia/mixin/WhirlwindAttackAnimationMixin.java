package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.WhirlwindCombat;
import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.animation.types.DynamicAnimation;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Connects Whirlwind's one-shot max-strike bonus to Epic Fight attack animations. The attack
 * animation object itself is used as the identity of the buff, so only the attack that triggered
 * the bonus receives the doubled cap.
 */
@Mixin(value = AttackAnimation.class, remap = false)
public abstract class WhirlwindAttackAnimationMixin {
    @Inject(method = "begin", at = @At("HEAD"), remap = false)
    private void coloniestrivia$whirlwindBegin(
        LivingEntityPatch<?> entitypatch, CallbackInfo ci
    ) {
        if (entitypatch != null
            && entitypatch.getOriginal() instanceof AbstractEntityCitizen citizen) {
            WhirlwindCombat.onAttackBegin(citizen,
                ((AttackAnimation) (Object) this).getAccessor());
        }
    }

    @Inject(method = "end", at = @At("HEAD"), remap = false)
    private void coloniestrivia$whirlwindEnd(
        LivingEntityPatch<?> entitypatch,
        AssetAccessor<? extends DynamicAnimation> nextAnimation,
        boolean isEnd,
        CallbackInfo ci
    ) {
        if (entitypatch != null
            && entitypatch.getOriginal() instanceof AbstractEntityCitizen citizen) {
            var animation = ((AttackAnimation) (Object) this).getAccessor();
            WhirlwindCombat.onAttackEnd(citizen, animation);
            CavalryChargeGoal.onAttackAnimationEnd(citizen, animation);
        }
    }

    @Inject(method = "getMaxStrikes", at = @At("RETURN"), cancellable = true, remap = false)
    private void coloniestrivia$doubleWhirlwindStrikes(
        LivingEntityPatch<?> entitypatch,
        AttackAnimation.Phase phase,
        CallbackInfoReturnable<Integer> cir
    ) {
        if (entitypatch != null
            && entitypatch.getOriginal() instanceof AbstractEntityCitizen citizen
            && WhirlwindCombat.isDoubleStrike(citizen,
                ((AttackAnimation) (Object) this).getAccessor())) {
            cir.setReturnValue(cir.getReturnValue() * 2);
        }
    }
}
