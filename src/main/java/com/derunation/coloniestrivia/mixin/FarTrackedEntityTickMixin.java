package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.mobs.AbstractEntityMinecoloniesRaider;
import com.minecolonies.core.entity.mobs.EntityMercenary;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Far entities tracked into client-unloaded chunks are stored in the client level but are not in
 * {@code ClientLevel.tickingEntities}. Their normal client tick never runs, so neither
 * {@code setOldPosAndRot()} nor LivingEntity's lerpSteps interpolation (which applies the
 * lerpX/lerpY/lerpZ targets stored by lerpTo) happens. Diorama therefore saw stale/interpolating
 * positions and its markers jittered or stuck. Refresh the previous position and apply the pending
 * interpolation step once per client entity tick, at the same stage as normal entity ticking, and
 * only for far tracked entities in client-unloaded chunks.
 */
@Mixin(value = ClientLevel.class, remap = false)
public abstract class FarTrackedEntityTickMixin {
    @Inject(method = "tickEntities", at = @At("HEAD"), remap = false)
    private void coloniestrivia$tickOldPositionsForFarTrackedEntities(CallbackInfo ci) {
        ClientLevel self = (ClientLevel) (Object) this;
        for (Entity entity : self.entitiesForRendering()) {
            if (entity == null || entity.isRemoved() || !coloniestrivia$isFarTracked(entity)) {
                continue;
            }
            if (!self.getChunkSource().hasChunk(entity.chunkPosition().x, entity.chunkPosition().z)) {
                entity.setOldPosAndRot();
                if (entity instanceof LivingEntity living) {
                    LivingEntityLerpAccessor lerp = (LivingEntityLerpAccessor) (Object) living;
                    int steps = lerp.coloniestrivia$getLerpSteps();
                    if (steps > 0) {
                        // Same arithmetic as Entity.lerpPositionAndRotationStep, which
                        // LivingEntity.aiStep normally calls on a client-ticking entity.
                        double factor = 1.0D / (double) steps;
                        double x = Mth.lerp(factor, living.getX(), lerp.coloniestrivia$getLerpX());
                        double y = Mth.lerp(factor, living.getY(), lerp.coloniestrivia$getLerpY());
                        double z = Mth.lerp(factor, living.getZ(), lerp.coloniestrivia$getLerpZ());
                        float yaw = (float) Mth.rotLerp(
                            factor, living.getYRot(), lerp.coloniestrivia$getLerpYRot()
                        );
                        float pitch = (float) Mth.lerp(
                            factor, living.getXRot(), lerp.coloniestrivia$getLerpXRot()
                        );
                        living.setPos(x, y, z);
                        living.setYRot(yaw);
                        living.setXRot(pitch);
                        lerp.coloniestrivia$setLerpSteps(steps - 1);
                    }
                }
            }
        }
    }

    private static boolean coloniestrivia$isFarTracked(Entity entity) {
        return entity instanceof AbstractEntityCitizen
            || entity instanceof AbstractEntityMinecoloniesRaider
            || entity instanceof EntityMercenary;
    }
}
