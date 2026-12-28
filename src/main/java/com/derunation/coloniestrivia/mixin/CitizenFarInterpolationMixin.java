package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Diorama interpolates radar positions from Entity.xo/yo/zo to the current position. Citizens
 * tracked into client-unloaded chunks are not in ClientLevel's tickingEntities, so their vanilla
 * tick never refreshes those previous-position fields. Before a movement packet's lerpTo updates
 * the position, snapshot the previous one for those specific entities so the native radar marker
 * moves from packet to packet instead of interpolating from an old spawn position.
 */
@Mixin(value = Entity.class, remap = false)
public abstract class CitizenFarInterpolationMixin {
    @Inject(method = "lerpTo", at = @At("HEAD"), remap = false)
    private void coloniestrivia$snapshotFarCitizenPosition(
        double x, double y, double z, float yaw, float pitch, int interpolationSteps, CallbackInfo ci
    ) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof AbstractEntityCitizen) || !self.level().isClientSide()) {
            return;
        }
        if (self.level().getChunkSource().hasChunk(self.chunkPosition().x, self.chunkPosition().z)) {
            return;
        }
        self.xo = self.getX();
        self.yo = self.getY();
        self.zo = self.getZ();
        self.xRotO = self.getXRot();
        self.yRotO = self.getYRot();
    }
}
