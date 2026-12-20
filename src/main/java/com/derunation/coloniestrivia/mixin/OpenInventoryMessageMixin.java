package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.network.messages.server.colony.OpenInventoryMessage;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Allows hut and citizen inventories to be opened remotely from the map.
 */
@Mixin(value = OpenInventoryMessage.class, remap = false)
public abstract class OpenInventoryMessageMixin {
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
