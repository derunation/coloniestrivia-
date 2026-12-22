package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Positions from a repair-status request whose blueprint differs from the actual building.
 */
public final class RemoteRepairStatusResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteRepairStatusResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_repair_status_response", RemoteRepairStatusResponseMessage::new);

    private final int requestId;
    private final List<BlockPos> needingRepair;
    private final List<PlantationFieldInfo> plantationFields;

    public RemoteRepairStatusResponseMessage(int requestId, List<BlockPos> needingRepair) {
        this(requestId, needingRepair, List.of());
    }

    public RemoteRepairStatusResponseMessage(
        int requestId, List<BlockPos> needingRepair, List<PlantationFieldInfo> plantationFields
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.needingRepair = List.copyOf(needingRepair);
        this.plantationFields = List.copyOf(plantationFields);
    }

    protected RemoteRepairStatusResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        int size = buf.readVarInt();
        List<BlockPos> decoded = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            decoded.add(buf.readBlockPos());
        }
        this.needingRepair = List.copyOf(decoded);
        int fieldSize = buf.readVarInt();
        List<PlantationFieldInfo> fields = new ArrayList<>(fieldSize);
        for (int i = 0; i < fieldSize; i++) {
            fields.add(new PlantationFieldInfo(
                buf.readBlockPos(), buf.readUtf(32767), buf.readUtf(32767), buf.readVarInt()
            ));
        }
        this.plantationFields = List.copyOf(fields);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.needingRepair.size());
        for (BlockPos pos : this.needingRepair) {
            buf.writeBlockPos(pos);
        }
        buf.writeVarInt(this.plantationFields.size());
        for (PlantationFieldInfo field : this.plantationFields) {
            buf.writeBlockPos(field.pos());
            buf.writeUtf(field.packName(), 32767);
            buf.writeUtf(field.blueprintPath(), 32767);
            buf.writeVarInt(field.rotationMirrorOrdinal());
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        RemoteBuildingData.handleRepairStatus(this);
    }

    public int requestId() {
        return this.requestId;
    }

    public List<BlockPos> needingRepair() {
        return this.needingRepair;
    }

    public List<PlantationFieldInfo> plantationFields() {
        return this.plantationFields;
    }

    public record PlantationFieldInfo(
        BlockPos pos, String packName, String blueprintPath, int rotationMirrorOrdinal
    ) {
    }
}
