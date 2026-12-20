package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent when a map icon is clicked. The server verifies colony permission and then keeps a small
 * area around the clicked building/field loaded for a limited time via a region ticket.
 */
public final class RemoteChunkTicketMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteChunkTicketMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_chunk_ticket", RemoteChunkTicketMessage::new);

    private final int colonyId;
    private final BlockPos primaryPos;
    private final BlockPos secondaryPos;
    private final int primaryRadius;
    private final int secondaryRadius;

    public RemoteChunkTicketMessage(
        int colonyId, BlockPos primaryPos, BlockPos secondaryPos, int primaryRadius, int secondaryRadius
    ) {
        super(TYPE);
        this.colonyId = colonyId;
        this.primaryPos = primaryPos;
        this.secondaryPos = secondaryPos;
        this.primaryRadius = primaryRadius;
        this.secondaryRadius = secondaryRadius;
    }

    protected RemoteChunkTicketMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
        this.primaryPos = buf.readBlockPos();
        this.secondaryPos = buf.readBoolean() ? buf.readBlockPos() : null;
        this.primaryRadius = buf.readVarInt();
        this.secondaryRadius = buf.readVarInt();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.colonyId);
        buf.writeBlockPos(this.primaryPos);
        buf.writeBoolean(this.secondaryPos != null);
        if (this.secondaryPos != null) {
            buf.writeBlockPos(this.secondaryPos);
        }
        buf.writeVarInt(this.primaryRadius);
        buf.writeVarInt(this.secondaryRadius);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        ColoniesTrivia.LOGGER.info(
            "PROBE [ticket] request player={} colony={} pos={} radius={} secondary={} secondaryRadius={}",
            player.getName().getString(), this.colonyId, this.primaryPos, this.primaryRadius,
            this.secondaryPos, this.secondaryRadius
        );
        IColony colony = IColonyManager.getInstance().getColonyByWorld(this.colonyId, player.serverLevel());
        if (colony == null) {
            ColoniesTrivia.LOGGER.warn("PROBE [ticket] rejected: colony {} not found in player's level", this.colonyId);
            return;
        }
        if (!colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            ColoniesTrivia.LOGGER.warn("PROBE [ticket] rejected: player lacks ACCESS_HUTS in colony {}", this.colonyId);
            return;
        }
        short primaryChunkX = (short) (this.primaryPos.getX() >> 4);
        short primaryChunkZ = (short) (this.primaryPos.getZ() >> 4);
        long primaryChunkLong = ChunkPos.asLong(primaryChunkX, primaryChunkZ);
        ColoniesTrivia.LOGGER.info(
            "PROBE [ticket] colony={} closeSubscribers={} importantPlayers={} loadedChunks={} ticketedChunks={} mineColoniesTicketedThisChunk={} centreLoadedBefore={}",
            this.colonyId, colony.getPackageManager().getCloseSubscribers().size(),
            colony.getPackageManager().getImportantColonyPlayers().size(),
            colony.getLoadedChunkCount(), colony.getTicketedChunks().size(),
            colony.getTicketedChunks().contains(primaryChunkLong),
            player.serverLevel().hasChunk(primaryChunkX, primaryChunkZ)
        );
        RemoteChunkLoader.loadAround(player.serverLevel(), this.primaryPos, this.primaryRadius);
        if (this.secondaryPos != null && !this.secondaryPos.equals(this.primaryPos)) {
            RemoteChunkLoader.loadAround(player.serverLevel(), this.secondaryPos, this.secondaryRadius);
        }
        BlockEntity blockEntity = player.serverLevel().getBlockEntity(this.primaryPos);
        ColoniesTrivia.LOGGER.info(
            "PROBE [ticket] after: centreLoaded={} blockEntity={}",
            player.serverLevel().hasChunk(primaryChunkX, primaryChunkZ),
            blockEntity == null ? "null" : blockEntity.getClass().getName()
        );
    }
}
