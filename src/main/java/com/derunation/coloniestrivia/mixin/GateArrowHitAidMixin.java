package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Arrows and tridents hitting a MineColonies gate also count as an attack. Stray arrows owned by
 * colony citizens are ignored so a guard's missed shot does not summon other guards.
 */
@Mixin(value = AbstractArrow.class, remap = false)
public abstract class GateArrowHitAidMixin {
    @Inject(method = "onHitBlock", at = @At("HEAD"), remap = false)
    private void coloniestrivia$alertGuardsOnGateArrowHit(
        BlockHitResult hit, CallbackInfo ci
    ) {
        AbstractArrow arrow = (AbstractArrow) (Object) this;
        if (!(arrow.level() instanceof ServerLevel server)
            || arrow.getOwner() instanceof AbstractEntityCitizen
            || !(server.getBlockState(hit.getBlockPos()).getBlock() instanceof AbstractBlockGate)) {
            return;
        }
        Entity owner = arrow.getOwner();
        GuardCommandService.alertGate(
            server, hit.getBlockPos(), owner instanceof Player player ? player : null
        );
    }
}
