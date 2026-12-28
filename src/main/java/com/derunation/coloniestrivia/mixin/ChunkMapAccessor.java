package com.derunation.coloniestrivia.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exposes the original view-distance and chunk-tracking checks for non-citizen entities. */
@Mixin(value = ChunkMap.class, remap = false)
public interface ChunkMapAccessor {
    @Invoker(value = "getPlayerViewDistance", remap = false)
    int coloniestrivia$getPlayerViewDistance(ServerPlayer player);

    @Invoker(value = "isChunkTracked", remap = false)
    boolean coloniestrivia$isChunkTracked(ServerPlayer player, int chunkX, int chunkZ);
}
