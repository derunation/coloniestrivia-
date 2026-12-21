package com.derunation.coloniestrivia.client;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * One clickable icon on the map.
 *
 * @param parentPos        for a child hut, the position of its parent building; otherwise null
 * @param ownerBuildingPos for a farm field, the assigned farmer building if any; otherwise null
 */
public record MapIcon(
    ResourceKey<Level> dimension,
    int colonyId,
    BlockPos pos,
    BlockPos parentPos,
    BlockPos ownerBuildingPos,
    ItemStack icon,
    Kind kind
) {
    public enum Kind {
        HUT,
        FARM_FIELD,
        PLANTATION_FIELD,
        DECORATION
    }
}
