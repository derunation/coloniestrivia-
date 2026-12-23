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

/** Client asks the server to give the selected guard buildings a transient move/hold order. */
public final class RemoteGuardOrderMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteGuardOrderMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_guard_order", RemoteGuardOrderMessage::new);
    private static final int MAX_BUILDINGS = 256;

    private final boolean hold;
    private final BlockPos target;
    private final List<BlockPos> buildings;

    public RemoteGuardOrderMessage(boolean hold, BlockPos target, List<BlockPos> buildings) {
        super(TYPE);
        this.hold = hold;
        this.target = target.immutable();
        this.buildings = List.copyOf(buildings);
    }

    protected RemoteGuardOrderMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.hold = buf.readBoolean();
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
        GuardCommandService.issue(player, this.target,
            this.hold ? GuardCommandService.OrderMode.HOLD : GuardCommandService.OrderMode.MOVE,
            this.buildings);
    }
}
