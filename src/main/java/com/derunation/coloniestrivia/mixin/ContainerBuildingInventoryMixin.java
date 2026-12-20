package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.inventory.container.ContainerBuildingInventory;
import com.minecolonies.core.tileentities.TileEntityColonyBuilding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * ContainerBuildingInventory's client constructor requires a TileEntityColonyBuilding at the
 * building position. A far-away building's chunk is not loaded on the client, so that lookup
 * returned null and the inventory screen failed before it could open. The real server side still
 * owns the menu and validates permission; on the client a minimal placeholder block entity is
 * enough to build the 27-slot building-inventory screen.
 */
@Mixin(value = ContainerBuildingInventory.class, remap = false)
public abstract class ContainerBuildingInventoryMixin {
    @Redirect(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;ILnet/minecraft/core/BlockPos;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"
        ),
        remap = false
    )
    private BlockEntity coloniestrivia$placeholderBuilding(Level level, BlockPos pos) {
        BlockEntity existing = level.getBlockEntity(pos);
        if (!level.isClientSide || existing instanceof TileEntityColonyBuilding) {
            return existing;
        }
        TileEntityColonyBuilding placeholder = new TileEntityColonyBuilding(pos, level.getBlockState(pos));
        placeholder.setLevel(level);
        return placeholder;
    }
}
