package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.tileentities.TileEntityDecorationController;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Requests the positions of MineColonies decoration controllers in the colony's currently loaded
 * chunks. Decoration controllers are block entities, not IBuildingViews, so there is no colony
 * view list to enumerate on the client. The request is only sent while the decoration layer is
 * enabled in at least one map layer.
 */
public final class RemoteDecorationsRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteDecorationsRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_decorations_request", RemoteDecorationsRequestMessage::new);

    private final int colonyId;

    public RemoteDecorationsRequestMessage(int colonyId) {
        super(TYPE);
        this.colonyId = colonyId;
    }

    protected RemoteDecorationsRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.colonyId);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        ServerLevel world = player.serverLevel();
        IColony colony = IColonyManager.getInstance().getColonyByWorld(this.colonyId, world);
        if (colony == null || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
            return;
        }
        try {
            List<RemoteDecorationsResponseMessage.DecorationData> positions = collectDecorations(world, colony);
            new RemoteDecorationsResponseMessage(
                world.dimension(), this.colonyId, true, positions
            ).sendToPlayer(player);
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn(
                "Could not collect decoration controllers for colony {}", this.colonyId, throwable
            );
            new RemoteDecorationsResponseMessage(
                world.dimension(), this.colonyId, false, List.of()
            ).sendToPlayer(player);
        }
    }

    private static List<RemoteDecorationsResponseMessage.DecorationData> collectDecorations(ServerLevel world, IColony colony) {
        List<RemoteDecorationsResponseMessage.DecorationData> result = new ArrayList<>();
        for (long packed : new ArrayList<>(colony.getLoadedChunks())) {
            int chunkX = ChunkPos.getX(packed);
            int chunkZ = ChunkPos.getZ(packed);
            LevelChunk chunk = world.getChunk(chunkX, chunkZ);
            for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                if (blockEntity instanceof TileEntityDecorationController controller) {
                    result.add(new RemoteDecorationsResponseMessage.DecorationData(
                        blockEntity.getBlockPos().immutable(),
                        safe(controller.getPackName()),
                        safe(controller.getBlueprintPath()),
                        safe(controller.getSchematicName()),
                        controller.getRotationMirror() == null ? 0 : controller.getRotationMirror().ordinal()
                    ));
                }
            }
        }
        result.sort(Comparator
            .comparingInt((RemoteDecorationsResponseMessage.DecorationData data) -> data.pos().getX())
            .thenComparingInt(data -> data.pos().getZ())
            .thenComparingInt(data -> data.pos().getY()));
        return result;
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
