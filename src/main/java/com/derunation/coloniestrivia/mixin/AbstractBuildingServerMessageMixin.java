package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.network.messages.server.AbstractBuildingServerMessage;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Allows building operations (upgrades, hiring, crafting GUI, field assignment, ...) issued from
 * the map even when the player is far away from the building. Permission checks still run.
 */
@Mixin(value = AbstractBuildingServerMessage.class, remap = false)
public abstract class AbstractBuildingServerMessageMixin {
    @Redirect(
        method = "onExecute(Lnet/neoforged/neoforge/network/handling/IPayloadContext;Lnet/minecraft/server/level/ServerPlayer;Lcom/minecolonies/api/colony/IColony;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/core/network/messages/server/AbstractBuildingServerMessage;isInRange(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$allowRemoteBuildingAction(
        AbstractBuildingServerMessage<?> instance, BlockPos from, BlockPos to
    ) {
        return true;
    }
}
