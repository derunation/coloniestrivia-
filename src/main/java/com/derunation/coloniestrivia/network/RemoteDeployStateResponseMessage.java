package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.guard.GuardCommandService;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server snapshot used only for rendering markers/lines and remembering shared targets. */
public final class RemoteDeployStateResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteDeployStateResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_deploy_state_response", RemoteDeployStateResponseMessage::new);
    private static final int MAX_STATES = 256;
    private static final int MAX_LIST = 256;

    public record BuildingState(
        BlockPos buildingPos,
        List<BlockPos> moveWaypoints,
        BlockPos nextMoveAnchor,
        BlockPos holdAnchor,
        List<BlockPos> defenseLine,
        BlockPos guardPos,
        boolean manualPatrol
    ) {
    }

    private final int requestId;
    private final List<BuildingState> states;

    public RemoteDeployStateResponseMessage(int requestId, List<GuardCommandService.BuildingState> states) {
        super(TYPE);
        this.requestId = requestId;
        List<BuildingState> converted = new ArrayList<>(states.size());
        for (GuardCommandService.BuildingState state : states) {
            converted.add(new BuildingState(
                state.buildingPos(), state.moveWaypoints(), state.nextMoveAnchor(),
                state.holdAnchor(), state.defenseLine(), state.guardPos(), state.manualPatrol()
            ));
        }
        this.states = List.copyOf(converted);
    }

    protected RemoteDeployStateResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        int size = Math.min(buf.readVarInt(), MAX_STATES);
        List<BuildingState> decoded = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            BlockPos buildingPos = buf.readBlockPos();
            boolean manualPatrol = buf.readBoolean();
            List<BlockPos> waypoints = readPosList(buf);
            BlockPos nextAnchor = buf.readBoolean() ? buf.readBlockPos() : null;
            BlockPos holdAnchor = buf.readBoolean() ? buf.readBlockPos() : null;
            List<BlockPos> defense = readPosList(buf);
            BlockPos guardPos = buf.readBoolean() ? buf.readBlockPos() : null;
            decoded.add(new BuildingState(buildingPos, waypoints, nextAnchor, holdAnchor, defense, guardPos, manualPatrol));
        }
        this.states = List.copyOf(decoded);
    }

    private static List<BlockPos> readPosList(RegistryFriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), MAX_LIST);
        List<BlockPos> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(buf.readBlockPos());
        }
        return List.copyOf(list);
    }

    private static void writePosList(RegistryFriendlyByteBuf buf, List<BlockPos> list) {
        buf.writeVarInt(list.size());
        for (BlockPos pos : list) {
            buf.writeBlockPos(pos);
        }
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.states.size());
        for (BuildingState state : this.states) {
            buf.writeBlockPos(state.buildingPos());
            buf.writeBoolean(state.manualPatrol());
            writePosList(buf, state.moveWaypoints());
            buf.writeBoolean(state.nextMoveAnchor() != null);
            if (state.nextMoveAnchor() != null) {
                buf.writeBlockPos(state.nextMoveAnchor());
            }
            buf.writeBoolean(state.holdAnchor() != null);
            if (state.holdAnchor() != null) {
                buf.writeBlockPos(state.holdAnchor());
            }
            writePosList(buf, state.defenseLine());
            buf.writeBoolean(state.guardPos() != null);
            if (state.guardPos() != null) {
                buf.writeBlockPos(state.guardPos());
            }
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        BuildPlanner.handleDeployStateResponse(this.requestId, this.states);
    }

    public int requestId() {
        return this.requestId;
    }

    public List<BuildingState> states() {
        return this.states;
    }
}
