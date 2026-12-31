package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.minecolonies.api.blocks.decorative.AbstractBlockGate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player holding left-click on a MineColonies wooden/iron gate calls BlockState.attack every
 * hit. Route those hits to the temporary guard defense response before vanilla mining damage.
 */
@Mixin(value = BlockBehaviour.BlockStateBase.class, remap = false)
public abstract class GateBlockAttackAidMixin {
    @Inject(method = "attack", at = @At("HEAD"), remap = false)
    private void coloniestrivia$alertGuardsOnGateAttack(
        Level level, BlockPos pos, Player player, CallbackInfo ci
    ) {
        if (level instanceof ServerLevel server
            && server.getBlockState(pos).getBlock() instanceof AbstractBlockGate) {
            GuardCommandService.alertGate(server, pos, player);
        }
    }
}
