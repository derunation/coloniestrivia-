package com.derunation.coloniestrivia.mixin;

import com.minecolonies.core.network.messages.server.colony.building.fields.FarmFieldPlotResizeMessage;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Allows farm-field resizing from the field GUI opened on the map while far away.
 */
@Mixin(value = FarmFieldPlotResizeMessage.class, remap = false)
public abstract class FarmFieldPlotResizeMessageMixin {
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
