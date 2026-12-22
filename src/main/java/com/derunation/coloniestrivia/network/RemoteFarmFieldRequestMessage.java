package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.tileentities.TileEntityScarecrow;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Fetches the field radii, biome and position metadata for a far-away WindowField. The client
 * extension view already has the seed and farmer, but not the real biome or block-entity radii.
 */
public final class RemoteFarmFieldRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteFarmFieldRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_farm_field_request", RemoteFarmFieldRequestMessage::new);

    private final int requestId;
    private final int colonyId;
    private final BlockPos pos;

    public RemoteFarmFieldRequestMessage(int requestId, int colonyId, BlockPos pos) {
        super(TYPE);
        this.requestId = requestId;
        this.colonyId = colonyId;
        this.pos = pos;
    }

    protected RemoteFarmFieldRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.colonyId = buf.readVarInt();
        this.pos = buf.readBlockPos();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.colonyId);
        buf.writeBlockPos(this.pos);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByWorld(this.colonyId, player.serverLevel());
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            RemoteFarmFieldResponseMessage.error(this.requestId, this.pos).sendToPlayer(player);
            return;
        }
        try {
            int chunkX = this.pos.getX() >> 4;
            int chunkZ = this.pos.getZ() >> 4;
            if (!player.serverLevel().hasChunk(chunkX, chunkZ)) {
                player.serverLevel().getChunk(chunkX, chunkZ);
            }
            if (!(player.serverLevel().getBlockEntity(this.pos) instanceof TileEntityScarecrow scarecrow)) {
                RemoteFarmFieldResponseMessage.error(this.requestId, this.pos).sendToPlayer(player);
                return;
            }
            String biomeId = player.serverLevel().getBiome(this.pos).unwrapKey()
                .map(key -> key.location().toString()).orElse("");
            if (biomeId.isEmpty()) {
                var registry = player.serverLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
                var key = registry.getKey(player.serverLevel().getBiome(this.pos).value());
                biomeId = key == null ? "" : key.toString();
            }
            new RemoteFarmFieldResponseMessage(
                this.requestId, this.pos, true, scarecrow.getFieldSize().clone(), biomeId
            ).sendToPlayer(player);
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn("Could not read farm field metadata at {}", this.pos, throwable);
            RemoteFarmFieldResponseMessage.error(this.requestId, this.pos).sendToPlayer(player);
        }
    }
}
