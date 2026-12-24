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

/** The Follow tab: selected guard buildings switch to native FOLLOW mode for this player. */
public final class RemoteGuardFollowMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteGuardFollowMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_guard_follow", RemoteGuardFollowMessage::new);
    private static final int MAX_BUILDINGS = 256;

    private final List<BlockPos> buildings;

    public RemoteGuardFollowMessage(List<BlockPos> buildings) {
        super(TYPE);
        this.buildings = List.copyOf(buildings);
    }

    protected RemoteGuardFollowMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        int size = Math.min(buf.readVarInt(), MAX_BUILDINGS);
        List<BlockPos> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(buf.readBlockPos());
        }
        this.buildings = List.copyOf(list);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.buildings.size());
        for (BlockPos pos : this.buildings) {
            buf.writeBlockPos(pos);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            GuardCommandService.follow(player, this.buildings);
        }
    }
}
