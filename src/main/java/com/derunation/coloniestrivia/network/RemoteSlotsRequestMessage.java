package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.permissions.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Requests the occupied/free slot counts for a building's containers. MineColonies Tweaks normally
 * counts these from the client world, which is empty for far-away buildings; the server has the
 * authoritative block entities.
 */
public final class RemoteSlotsRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteSlotsRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_slots_request", RemoteSlotsRequestMessage::new);

    private final int colonyId;
    private final BlockPos buildingPos;

    public RemoteSlotsRequestMessage(int colonyId, BlockPos buildingPos) {
        super(TYPE);
        this.colonyId = colonyId;
        this.buildingPos = buildingPos;
    }

    protected RemoteSlotsRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
        this.buildingPos = buf.readBlockPos();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.colonyId);
        buf.writeBlockPos(this.buildingPos);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByWorld(this.colonyId, player.serverLevel());
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            ColoniesTrivia.LOGGER.warn(
                "PROBE [slots request] rejected player={} colony={} building={}",
                player.getName().getString(), this.colonyId, this.buildingPos
            );
            return;
        }
        IBuilding building = colony.getServerBuildingManager().getBuilding(this.buildingPos);
        if (building == null) {
            RemoteSlotsResponseMessage.error(this.buildingPos).sendToPlayer(player);
            return;
        }
        try {
            RemoteBuildingService.collectSlots(player.serverLevel(), building).sendToPlayer(player);
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn(
                "Could not compute remote slot stats for building {}", this.buildingPos, throwable
            );
            RemoteSlotsResponseMessage.error(this.buildingPos).sendToPlayer(player);
        }
    }
}
