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
 * On-demand request for data that MineColonies normally reads from client-side blocks.
 * Used only by the "all inventory" window and the build/repair resource preview.
 */
public final class RemoteBuildingRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteBuildingRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_building_request", RemoteBuildingRequestMessage::new);

    private final int requestId;
    private final int colonyId;
    private final BlockPos buildingPos;
    private final boolean preview;
    private final String style;
    private final int targetLevel;

    public RemoteBuildingRequestMessage(int requestId, int colonyId, BlockPos buildingPos) {
        this(requestId, colonyId, buildingPos, false, "", 0);
    }

    public RemoteBuildingRequestMessage(int requestId, int colonyId, BlockPos buildingPos, String style, int targetLevel) {
        this(requestId, colonyId, buildingPos, true, style, targetLevel);
    }

    private RemoteBuildingRequestMessage(
        int requestId, int colonyId, BlockPos buildingPos, boolean preview, String style, int targetLevel
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.colonyId = colonyId;
        this.buildingPos = buildingPos;
        this.preview = preview;
        this.style = style;
        this.targetLevel = targetLevel;
    }

    protected RemoteBuildingRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.colonyId = buf.readVarInt();
        this.buildingPos = buf.readBlockPos();
        this.preview = buf.readBoolean();
        this.style = buf.readUtf(256);
        this.targetLevel = buf.readVarInt();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.colonyId);
        buf.writeBlockPos(this.buildingPos);
        buf.writeBoolean(this.preview);
        buf.writeUtf(this.style, 256);
        buf.writeVarInt(this.targetLevel);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        IColony colony = IColonyManager.getInstance().getColonyByWorld(this.colonyId, player.serverLevel());
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            return;
        }
        IBuilding building = colony.getServerBuildingManager().getBuilding(this.buildingPos);
        if (building == null) {
            RemoteBuildingResponseMessage.error(this.requestId, this.buildingPos, this.preview).sendToPlayer(player);
            return;
        }
        if (this.preview) {
            RemoteBuildingService.sendPreview(player, building, this.requestId, this.style, this.targetLevel);
        } else {
            RemoteBuildingService.collectInventory(player.serverLevel(), building, this.requestId).sendToPlayer(player);
        }
    }
}
