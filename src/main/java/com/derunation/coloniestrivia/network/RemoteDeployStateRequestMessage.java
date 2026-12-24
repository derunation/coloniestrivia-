package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client asks for the current shared MOVE/HOLD state of its selected guard buildings. */
public final class RemoteDeployStateRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteDeployStateRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_deploy_state_request", RemoteDeployStateRequestMessage::new);
    private static final int MAX_BUILDINGS = 256;

    private final int requestId;
    private final List<BlockPos> buildings;

    public RemoteDeployStateRequestMessage(int requestId, List<BlockPos> buildings) {
        super(TYPE);
        this.requestId = requestId;
        this.buildings = List.copyOf(buildings);
    }

    protected RemoteDeployStateRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        int size = Math.min(buf.readVarInt(), MAX_BUILDINGS);
        List<BlockPos> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(buf.readBlockPos());
        }
        this.buildings = List.copyOf(list);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.buildings.size());
        for (BlockPos pos : this.buildings) {
            buf.writeBlockPos(pos);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            new RemoteDeployStateResponseMessage(
                this.requestId, GuardCommandService.displayStates(player, this.buildings)
            ).sendToPlayer(player);
        }
    }
}
