package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.combat.CavalryChargeGoal;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.other.cavalry.CavalryHorseEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The charge goal writes an exact world-space velocity each tick. The horse's ordinary travel
 * code also adds a movement-input acceleration (left over from navigation / MoveControl), which
 * made the 0.5.10 measured charge speed about 1.545x the planned mount speed. Zero only the AI
 * movement inputs for a committed charge horse, immediately before travel; the charge goal's
 * delta movement is left untouched, so the horse moves at the intended mount speed.
 */
@Mixin(value = LivingEntity.class, remap = false)
public abstract class CavalryChargeTravelMixin {
    @Inject(method = "travel", at = @At("HEAD"), remap = false)
    private void coloniestrivia$zeroTravelInputDuringCharge(
        Vec3 travelVector, CallbackInfo ci
    ) {
        if (!((Object) this instanceof CavalryHorseEntity horse)) {
            return;
        }
        if (horse.getControllingPassenger() instanceof AbstractEntityCitizen citizen
            && CavalryChargeGoal.isChargeCommitted(citizen)) {
            horse.setSpeed(0.0F);
            horse.setZza(0.0F);
            horse.setXxa(0.0F);
        }
    }
}
