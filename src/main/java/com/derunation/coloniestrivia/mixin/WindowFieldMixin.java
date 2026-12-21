package com.derunation.coloniestrivia.mixin;

import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.minecolonies.core.client.gui.containers.WindowField;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * For a far-away farm field the client level's empty chunk reports a default biome (usually
 * plains). WindowField reads the biome to show the biome/climate labels and to filter plantable
 * seeds. Use the biome sent by our farm-field metadata response whenever it is available for
 * this position; near fields without cached metadata keep using the real client biome.
 */
@Mixin(value = WindowField.class, remap = false)
public abstract class WindowFieldMixin {
    @Redirect(
        method = "<init>(Lcom/minecolonies/core/tileentities/TileEntityScarecrow;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"
        ),
        remap = false
    )
    private Holder<Biome> coloniestrivia$biomeForConstructor(ClientLevel level, BlockPos pos) {
        return coloniestrivia$biome(level, pos);
    }

    @Redirect(
        method = "selectSeed",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"
        ),
        remap = false
    )
    private Holder<Biome> coloniestrivia$biomeForSelectSeed(ClientLevel level, BlockPos pos) {
        return coloniestrivia$biome(level, pos);
    }

    private static Holder<Biome> coloniestrivia$biome(ClientLevel level, BlockPos pos) {
        String id = RemoteBuildingData.farmFieldBiome(level.dimension(), pos);
        if (id != null && !id.isEmpty()) {
            ResourceLocation location = ResourceLocation.tryParse(id);
            if (location != null) {
                var holder = level.registryAccess().registryOrThrow(Registries.BIOME).getHolder(location);
                if (holder.isPresent()) {
                    return holder.get();
                }
            }
        }
        return level.getBiome(pos);
    }
}
