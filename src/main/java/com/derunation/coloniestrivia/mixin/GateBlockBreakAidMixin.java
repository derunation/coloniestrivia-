package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Some player attacks (notably creative-mode instant breaking) go straight to destruction without
 * calling BlockState.attack. Alert nearby guards when a player starts destroying a gate as well.
 */
@Mixin(value = AbstractBlockGate.class, remap = false)
public abstract class GateBlockBreakAidMixin {
    @Inject(method = "playerWillDestroy", at = @At("HEAD"), remap = false)
    private void coloniestrivia$alertGuardsOnGateBreak(
        Level level, BlockPos pos, BlockState state, Player player, CallbackInfoReturnable<BlockState> cir
    ) {
        if (level instanceof ServerLevel server && state.getBlock() instanceof AbstractBlockGate) {
            GuardCommandService.alertGate(server, pos, player);
        }
    }
}
