package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.network.RemoteChunkLoader;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.network.messages.server.AbstractBuildingServerMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Allows building operations (upgrades, hiring, crafting GUI, field assignment, ...) issued from
 * the map even when the player is far away from the building. Permission checks still run.
 */
@Mixin(value = AbstractBuildingServerMessage.class, remap = false)
public abstract class AbstractBuildingServerMessageMixin {
    @Shadow
    @Final
    private BlockPos buildingId;

    @Inject(
        method = "onExecute(Lnet/neoforged/neoforge/network/handling/IPayloadContext;Lnet/minecraft/server/level/ServerPlayer;Lcom/minecolonies/api/colony/IColony;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void coloniestrivia$loadBuildingChunk(
        IPayloadContext context, ServerPlayer player, IColony colony, CallbackInfo ci
    ) {
        if (player == null || colony == null
            || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            return;
        }
        RemoteChunkLoader.loadAround(player.serverLevel(), this.buildingId, 2);
    }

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
