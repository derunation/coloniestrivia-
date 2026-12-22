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

    public RemoteRepairStatusResponseMessage(int requestId, List<BlockPos> needingRepair) {
        super(TYPE);
        this.requestId = requestId;
        this.needingRepair = List.copyOf(needingRepair);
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
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.needingRepair.size());
        for (BlockPos pos : this.needingRepair) {
            buf.writeBlockPos(pos);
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
}
