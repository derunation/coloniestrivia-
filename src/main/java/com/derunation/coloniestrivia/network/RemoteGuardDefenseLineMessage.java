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

/** CTRL+right-drag sketch converted to a polyline of world anchors for the native HOLD defence. */
public final class RemoteGuardDefenseLineMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteGuardDefenseLineMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_guard_defense_line", RemoteGuardDefenseLineMessage::new);
    private static final int MAX_ANCHORS = 256;
    private static final int MAX_BUILDINGS = 256;

    private final List<BlockPos> anchors;
    private final List<BlockPos> buildings;

    public RemoteGuardDefenseLineMessage(List<BlockPos> anchors, List<BlockPos> buildings) {
        super(TYPE);
        this.anchors = List.copyOf(anchors);
        this.buildings = List.copyOf(buildings);
    }

    protected RemoteGuardDefenseLineMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        int anchorCount = Math.min(buf.readVarInt(), MAX_ANCHORS);
        List<BlockPos> decodeAnchors = new ArrayList<>(anchorCount);
        for (int i = 0; i < anchorCount; i++) {
            decodeAnchors.add(buf.readBlockPos());
        }
        int buildingCount = Math.min(buf.readVarInt(), MAX_BUILDINGS);
        List<BlockPos> decodeBuildings = new ArrayList<>(buildingCount);
        for (int i = 0; i < buildingCount; i++) {
            decodeBuildings.add(buf.readBlockPos());
        }
        this.anchors = List.copyOf(decodeAnchors);
        this.buildings = List.copyOf(decodeBuildings);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.anchors.size());
        for (BlockPos anchored : this.anchors) {
            buf.writeBlockPos(anchored);
        }
        buf.writeVarInt(this.buildings.size());
        for (BlockPos building : this.buildings) {
            buf.writeBlockPos(building);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            GuardCommandService.defenseLine(player, this.anchors, this.buildings);
        }
    }
}
