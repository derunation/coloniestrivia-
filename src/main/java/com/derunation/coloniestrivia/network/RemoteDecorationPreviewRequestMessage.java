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
 * Asks the server to compute the resource preview for a decoration build/repair window. MineColonies
 * normally scans the blueprint against the client level; far-away chunks are absent there, which
 * makes every decoration block look missing, just like the old building-options preview.
 */
public final class RemoteDecorationPreviewRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteDecorationPreviewRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_decoration_preview_request", RemoteDecorationPreviewRequestMessage::new);

    private final int requestId;
    private final BlockPos center;
    private final String packName;
    private final String path;
    private final int rotationMirrorOrdinal;

    public RemoteDecorationPreviewRequestMessage(
        int requestId, BlockPos center, String packName, String path, int rotationMirrorOrdinal
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.center = center;
        this.packName = packName;
        this.path = path;
        this.rotationMirrorOrdinal = rotationMirrorOrdinal;
    }

    protected RemoteDecorationPreviewRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.center = buf.readBlockPos();
        this.packName = buf.readUtf(32767);
        this.path = buf.readUtf(32767);
        this.rotationMirrorOrdinal = buf.readVarInt();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeBlockPos(this.center);
        buf.writeUtf(this.packName, 32767);
        buf.writeUtf(this.path, 32767);
        buf.writeVarInt(this.rotationMirrorOrdinal);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(player.serverLevel(), this.center);
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.MANAGE_HUTS)) {
            new RemoteBuildingResponseMessage(this.requestId, this.center, true, false, java.util.List.of(), new int[0])
                .sendToPlayer(player);
            return;
        }
        RemoteBuildingService.sendDecorationPreview(
            player, this.requestId, this.center, this.packName, this.path, this.rotationMirrorOrdinal
        );
    }
}
