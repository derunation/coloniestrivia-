package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildingextensions.plantation.IPlantationModule;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.core.tileentities.TileEntityPlantationField;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Fetches the plantation-field block-entity data needed to build a client placeholder window:
 * the field type tags determine the crop list, and pack/path/rotation are needed by the repair
 * button. The real block entity is loaded on the server only for this request.
 */
public final class RemotePlantationFieldRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemotePlantationFieldRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_plantation_field_request", RemotePlantationFieldRequestMessage::new);

    private final int requestId;
    private final int colonyId;
    private final BlockPos pos;

    public RemotePlantationFieldRequestMessage(int requestId, int colonyId, BlockPos pos) {
        super(TYPE);
        this.requestId = requestId;
        this.colonyId = colonyId;
        this.pos = pos;
    }

    protected RemotePlantationFieldRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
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
            RemotePlantationFieldResponseMessage.error(this.requestId, this.pos).sendToPlayer(player);
            return;
        }
        try {
            int chunkX = this.pos.getX() >> 4;
            int chunkZ = this.pos.getZ() >> 4;
            if (!player.serverLevel().hasChunk(chunkX, chunkZ)) {
                player.serverLevel().getChunk(chunkX, chunkZ);
            }
            if (!(player.serverLevel().getBlockEntity(this.pos) instanceof TileEntityPlantationField field)) {
                RemotePlantationFieldResponseMessage.error(this.requestId, this.pos).sendToPlayer(player);
                return;
            }
            List<String> tags = new ArrayList<>();
            for (var entry : field.getPlantationFieldTypes()) {
                for (var producer : entry.getExtensionModuleProducers()) {
                    var module = producer.apply(null);
                    if (module instanceof IPlantationModule plantation && plantation.getFieldTag() != null
                        && !tags.contains(plantation.getFieldTag())) {
                        tags.add(plantation.getFieldTag());
                    }
                }
            }
            new RemotePlantationFieldResponseMessage(
                this.requestId, this.pos, true,
                safe(field.getPackName()), safe(field.getBlueprintPath()), safe(field.getSchematicName()),
                field.getRotationMirror() == null ? 0 : field.getRotationMirror().ordinal(), tags
            ).sendToPlayer(player);
        } catch (Throwable throwable) {
            ColoniesTrivia.LOGGER.warn("Could not read plantation field metadata at {}", this.pos, throwable);
            RemotePlantationFieldResponseMessage.error(this.requestId, this.pos).sendToPlayer(player);
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }
}
