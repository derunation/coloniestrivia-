package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.formation.FormationService;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage.MemberRef;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Create/rename/delete formation or set/add its member buildings. Server answers with new state. */
public final class RemoteFormationActionMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteFormationActionMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_formation_action", RemoteFormationActionMessage::new);

    private final int action;
    private final int formationId;
    private final String name;
    private final List<MemberRef> members;

    public RemoteFormationActionMessage(
        int action, int formationId, String name, List<MemberRef> members
    ) {
        super(TYPE);
        this.action = action;
        this.formationId = formationId;
        this.name = name == null ? "" : name;
        this.members = List.copyOf(members == null ? List.of() : members);
    }

    protected RemoteFormationActionMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.action = buf.readVarInt();
        this.formationId = buf.readVarInt();
        this.name = buf.readUtf(128);
        this.members = RemoteFormationStateMessage.readMembers(buf);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.action);
        buf.writeVarInt(this.formationId);
        buf.writeUtf(this.name, 128);
        RemoteFormationStateMessage.writeMembers(buf, this.members);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            FormationService.handleAction(player, this.action, this.formationId, this.name, this.members);
        }
    }
}
