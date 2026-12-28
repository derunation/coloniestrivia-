package com.derunation.coloniestrivia.mixin;

import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.entity.mobs.AbstractEntityMinecoloniesRaider;
import com.minecolonies.core.entity.mobs.EntityMercenary;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sends MineColonies citizens, visitors, raiders and mercenaries to clients beyond the vanilla
 * view-distance cap.
 *
 * <p>MineColonies registers all of its entities with a 256-chunk client tracking range
 * (4096 blocks). Vanilla's {@code TrackedEntity.updatePlayer} still caps every entity by
 * {@code getPlayerViewDistance(player) * 16} and requires the entity's chunk to be tracked, so
 * citizens disappear at the client's render distance even though the colony's forced chunks keep
 * ticking them. For the MineColonies mobile entities listed below, keep MineColonies' 4096-block
 * range but skip those two view-distance gates. The real entity is then tracked by vanilla: its
 * position/rotation packets arrive at the normal MineColonies update interval, it is added to the
 * client level's entity storage (even in a client-unloaded chunk) and Diorama's Radar.collect sees
 * it through {@code level.entitiesForRendering()} exactly like a nearby entity. Other entities keep
 * vanilla tracking behaviour.</p>
 */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity", remap = false)
public abstract class CitizenTrackingMixin {
    /** 256 chunks, matching MineColonies' clientTrackingRange for these entity types. */
    private static final int FAR_TRACKING_CHUNKS = 256;

    @Shadow
    @Final
    Entity entity;

    @Redirect(
        method = "updatePlayer",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkMap;getPlayerViewDistance(Lnet/minecraft/server/level/ServerPlayer;)I"
        ),
        remap = false
    )
    private int coloniestrivia$ignoreViewDistanceForFarEntity(ChunkMap chunkMap, ServerPlayer player) {
        if (this.coloniestrivia$isFarTracked()) {
            return FAR_TRACKING_CHUNKS;
        }
        return ((ChunkMapAccessor) (Object) chunkMap).coloniestrivia$getPlayerViewDistance(player);
    }

    @Redirect(
        method = "updatePlayer",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ChunkMap;isChunkTracked(Lnet/minecraft/server/level/ServerPlayer;II)Z"
        ),
        remap = false
    )
    private boolean coloniestrivia$trackFarEntityWithoutClientChunk(
        ChunkMap chunkMap, ServerPlayer player, int chunkX, int chunkZ
    ) {
        if (this.coloniestrivia$isFarTracked()) {
            return true;
        }
        return ((ChunkMapAccessor) (Object) chunkMap).coloniestrivia$isChunkTracked(player, chunkX, chunkZ);
    }

    private boolean coloniestrivia$isFarTracked() {
        return this.entity instanceof AbstractEntityCitizen
            || this.entity instanceof AbstractEntityMinecoloniesRaider
            || this.entity instanceof EntityMercenary;
    }
}
