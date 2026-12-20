package com.derunation.coloniestrivia.client.remote;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/**
 * Implemented by WindowHutAllInventory through its mixin.
 */
public interface RemoteInventoryReceiver {
    BlockPos coloniestrivia$buildingPos();

    void coloniestrivia$applyRemoteInventory(
        int requestId, boolean ok, List<ItemStack> stacks, int[] counts
    );
}
