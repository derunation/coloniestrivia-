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

/** Client asks the server for a MOVE (new route or appended waypoint) or a native HOLD. */
public final class RemoteGuardOrderMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteGuardOrderMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_guard_order", RemoteGuardOrderMessage::new);
    private static final int MAX_BUILDINGS = 256;

    private final boolean hold;
    private final boolean appendWaypoint;
    private final BlockPos target;
    private final List<BlockPos> buildings;

    public RemoteGuardOrderMessage(boolean hold, BlockPos target, List<BlockPos> buildings) {
        this(hold, false, target, buildings);
    }

    public RemoteGuardOrderMessage(boolean hold, boolean appendWaypoint, BlockPos target, List<BlockPos> buildings) {
        super(TYPE);
        this.hold = hold;
        this.appendWaypoint = appendWaypoint;
        this.target = target.immutable();
        this.buildings = List.copyOf(buildings);
    }

    protected RemoteGuardOrderMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.hold = buf.readBoolean();
        this.appendWaypoint = buf.readBoolean();
        this.target = buf.readBlockPos();
        int size = Math.min(buf.readVarInt(), MAX_BUILDINGS);
        List<BlockPos> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(buf.readBlockPos());
        }
        this.buildings = List.copyOf(list);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeBoolean(this.hold);
        buf.writeBoolean(this.appendWaypoint);
        buf.writeBlockPos(this.target);
        buf.writeVarInt(this.buildings.size());
        for (BlockPos pos : this.buildings) {
            buf.writeBlockPos(pos);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player == null) {
            return;
        }
        if (this.hold) {
            GuardCommandService.issue(player, this.target, GuardCommandService.OrderMode.HOLD, this.buildings);
        } else {
            GuardCommandService.issueMove(player, this.target, this.buildings, this.appendWaypoint);
        }
    }
}
