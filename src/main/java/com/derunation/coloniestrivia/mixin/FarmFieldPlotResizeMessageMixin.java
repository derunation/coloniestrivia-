package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.network.RemoteChunkLoader;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.network.messages.server.colony.building.fields.FarmFieldPlotResizeMessage;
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
 * Allows farm-field resizing from the field GUI opened on the map while far away.
 */
@Mixin(value = FarmFieldPlotResizeMessage.class, remap = false)
public abstract class FarmFieldPlotResizeMessageMixin {
    @Shadow
    @Final
    private BlockPos position;

    @Inject(
        method = "onExecute(Lnet/neoforged/neoforge/network/handling/IPayloadContext;Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At("HEAD"),
        remap = false
    )
    private void coloniestrivia$loadFieldChunk(
        IPayloadContext context, ServerPlayer player, CallbackInfo ci
    ) {
        if (player == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(player.serverLevel(), this.position);
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            return;
        }
        RemoteChunkLoader.loadAround(player.serverLevel(), this.position, 2);
    }

    @Redirect(
        method = "onExecute(Lnet/neoforged/neoforge/network/handling/IPayloadContext;Lnet/minecraft/server/level/ServerPlayer;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcom/minecolonies/core/network/messages/server/colony/building/fields/FarmFieldPlotResizeMessage;isInRange(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$allowRemoteFieldResize(
        FarmFieldPlotResizeMessage instance, BlockPos from, BlockPos to
    ) {
        return true;
    }
}
