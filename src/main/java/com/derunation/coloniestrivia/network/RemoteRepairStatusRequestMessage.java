package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Asks the server to compare the current blueprint of a batch of buildings against the real
 * server world, mirroring MineColonies Tweaks' "Repair buildings" town-hall feature. Buildings
 * with no missing/different blocks are omitted from the response so the planner can hide them.
 */
public final class RemoteRepairStatusRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteRepairStatusRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_repair_status_request", RemoteRepairStatusRequestMessage::new);
    private static final int MAX_POSITIONS = 4096;

    private final int requestId;
    private final List<BlockPos> positions;

    public RemoteRepairStatusRequestMessage(int requestId, List<BlockPos> positions) {
        super(TYPE);
        this.requestId = requestId;
        this.positions = List.copyOf(positions);
    }

    protected RemoteRepairStatusRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        int size = Math.min(buf.readVarInt(), MAX_POSITIONS);
        List<BlockPos> decoded = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            decoded.add(buf.readBlockPos());
        }
        this.positions = List.copyOf(decoded);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.positions.size());
        for (BlockPos pos : this.positions) {
            buf.writeBlockPos(pos);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        Set<BlockPos> unique = new LinkedHashSet<>();
        for (BlockPos pos : this.positions) {
            if (unique.add(pos.immutable())) {
                if (unique.size() >= MAX_POSITIONS) {
                    break;
                }
            }
        }
        RemoteBuildingService.sendRepairStatus(player, this.requestId, new ArrayList<>(unique));
    }
}
