package com.derunation.coloniestrivia.mixin;

import net.kenji.epic_colonies.api.handlers.CitizenGuardHandler;
import net.kenji.epic_colonies.gameasset.patch.base.AbstractExpressiveHumanoidPatch;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import yesman.epicfight.api.animation.AnimationPlayer;
import yesman.epicfight.api.animation.types.AttackAnimation;

/**
 * Epic Colonies' {@code CitizenGuardHandler.canStartGuard()} only rejects an attack during Epic
 * Fight's ATTACKING state (the contact frames). The same attack animation still has a recovery
 * portion after that state ends. Because the guard stance is applied as an optional composite
 * living animation, starting it during recovery overlays the block pose on top of the attack and
 * looks like the guard interrupted its own swing.
 *
 * <p>Do not start a guard while an attack animation is still playing. There is no dedicated
 * guard-start animation here, so this only delays the next guard until the current attack has
 * actually finished.</p>
 */
@Mixin(value = CitizenGuardHandler.class, remap = false)
public abstract class EpicColoniesGuardAnimationMixin {
    @Shadow(remap = false)
    @Final
    private AbstractExpressiveHumanoidPatch<?> patch;

    @Inject(method = "canStartGuard", at = @At("RETURN"), cancellable = true, remap = false)
    private void coloniestrivia$waitForAttackRecovery(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) {
            return;
        }
        AnimationPlayer player = this.patch.getAnimator().getPlayerFor(null);
        if (player == null || player.getAnimation() == null || player.isEnd()) {
            return;
        }
        if (player.getRealAnimation().get() instanceof AttackAnimation) {
            cir.setReturnValue(false);
        }
    }
}
