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
        IColony colony = IColonyManager.getInstance().getColonyByWorld(this.colonyId, player.serverLevel());
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            return;
        }
        RemoteChunkLoader.loadAround(player.serverLevel(), this.primaryPos, this.primaryRadius);
        if (this.secondaryPos != null && !this.secondaryPos.equals(this.primaryPos)) {
            RemoteChunkLoader.loadAround(player.serverLevel(), this.secondaryPos, this.secondaryRadius);
        }
    }
}
