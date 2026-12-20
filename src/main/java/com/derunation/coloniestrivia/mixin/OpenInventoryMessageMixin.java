package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.network.RemoteChunkLoader;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Allows hut and citizen inventories to be opened remotely from the map.
 */
@Mixin(value = OpenInventoryMessage.class, remap = false)
public abstract class OpenInventoryMessageMixin {
    @Shadow
    private BlockPos tePos;

    @Inject(
        method = "doHutInventory(Lnet/minecraft/server/level/ServerPlayer;Lcom/minecolonies/api/colony/IColony;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void coloniestrivia$loadHutInventoryChunk(
        ServerPlayer player, IColony colony, CallbackInfo ci
    ) {
        if (player == null || colony == null
            || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            return;
        }
        RemoteChunkLoader.loadAround(player.serverLevel(), this.tePos, 2);
    }

    @Redirect(
        method = "doCitizenInventory(Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/core/network/messages/server/colony/OpenInventoryMessage;isInRange(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$allowRemoteCitizenInventory(
        OpenInventoryMessage instance, BlockPos from, BlockPos to
    ) {
        return true;
    }

    @Redirect(
        method = "doHutInventory(Lnet/minecraft/server/level/ServerPlayer;Lcom/minecolonies/api/colony/IColony;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/core/network/messages/server/colony/OpenInventoryMessage;isInRange(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$allowRemoteHutInventory(
        OpenInventoryMessage instance, BlockPos from, BlockPos to
    ) {
        return true;
    }
}
