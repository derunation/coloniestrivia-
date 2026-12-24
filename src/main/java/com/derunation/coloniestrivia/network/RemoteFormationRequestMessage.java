package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.formation.FormationService;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client asks for the current global formation snapshot. */
public final class RemoteFormationRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteFormationRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_formation_request", RemoteFormationRequestMessage::new);

    public RemoteFormationRequestMessage() {
        super(TYPE);
    }

    protected RemoteFormationRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            FormationService.sync(player);
        }
    }
}
