package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Injects the server-sent biome for a far-away farm field at the most general client entry point.
 *
 * <p>WindowField calls ClientLevel.getBiome(pos) for its biome/climate text and seed filter, but
 * Colony Pathing Edition's WindowCropRotation (which replaces WindowField.selectSeed) calls the
 * same method directly from its own class. Redirecting only inside WindowField misses that
 * screen, leaving the far-field rotation picker with the default biome of an empty client chunk.
 * LevelReader#getBiome(BlockPos) is the default method used by ClientLevel and by all callers,
 * including addon screens, so intercept it for cached far-field positions here. Real loaded
 * chunks are untouched and continue to use the client's normal biome/tag data.</p>
 */
@Mixin(value = LevelReader.class, remap = false)
public interface LevelReaderBiomeMixin {
    @Inject(
        method = "getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;",
        at = @At("HEAD"),
        cancellable = true,
        remap = false
    )
    private void coloniestrivia$useServerFieldBiome(
        BlockPos pos, CallbackInfoReturnable<Holder<Biome>> cir
    ) {
        if (!((Object) this instanceof ClientLevel level)) {
            return;
        }
        // NOTE: ClientLevel.hasChunk(int, int) is hard-coded to return true (vanilla). It does NOT
        // mean the chunk is loaded. Use the client chunk source so unloaded far-away chunks are
        // actually detected and replaced by the server-sent field biome.
        if (level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            return;
        }
        String id = RemoteBuildingData.farmFieldBiome(level.dimension(), pos);
        if (id == null || id.isEmpty()) {
            return;
        }
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return;
        }
        var holder = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(location);
        if (holder.isPresent()) {
            cir.setReturnValue(holder.get());
        }
    }
}
