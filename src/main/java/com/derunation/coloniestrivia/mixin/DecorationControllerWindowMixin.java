package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.derunation.coloniestrivia.network.RemoteDecorationsResponseMessage.DecorationData;
import com.ldtteam.structurize.api.RotationMirror;
import com.minecolonies.api.blocks.ModBlocks;
import com.minecolonies.core.client.gui.WindowDecorationController;
import com.minecolonies.core.tileentities.TileEntityDecorationController;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * WindowDecorationController reads the controller block entity from the client level. For a
 * far-away decoration that chunk is not loaded, so use a client-only placeholder populated with
 * the metadata sent by our decoration scan. The window only needs pack/path/rotation to display
 * its buttons and send build/repair messages; the real server block entity stays untouched.
 */
@Mixin(value = WindowDecorationController.class, remap = false)
public abstract class DecorationControllerWindowMixin {
    @Redirect(
        method = "<init>(Lnet/minecraft/core/BlockPos;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
        ),
        remap = false
    )
    private BlockEntity coloniestrivia$placeholderController(Level level, BlockPos pos) {
        BlockEntity existing = level.getBlockEntity(pos);
        if (existing instanceof TileEntityDecorationController || !level.isClientSide) {
            return existing;
        }
        DecorationData data = RemoteBuildingData.decoration(level.dimension(), pos);
        if (data == null) {
            return existing;
        }
        TileEntityDecorationController placeholder = new TileEntityDecorationController(
            pos, ModBlocks.blockDecorationPlaceholder.defaultBlockState()
        );
        placeholder.setPackName(data.packName());
        placeholder.setBlueprintPath(data.blueprintPath());
        placeholder.setSchematicName(data.schematicName());
        RotationMirror[] mirrors = RotationMirror.values();
        int rotation = Math.max(0, Math.min(mirrors.length - 1, data.rotationMirrorOrdinal()));
        placeholder.rotateAndMirror(mirrors[rotation]);
        placeholder.setLevel(level);
        return placeholder;
    }
}
