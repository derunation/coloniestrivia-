package com.derunation.coloniestrivia.client.remote;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * Implemented by WindowBuildBuilding through its mixin.
 */
public interface RemotePreviewReceiver {
    BlockPos coloniestrivia$buildingPos();

    void coloniestrivia$applyRemotePreview(
        int requestId, boolean ok, List<ItemStack> stacks, int[] counts
    );
}
