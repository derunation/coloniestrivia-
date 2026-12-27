package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.stock.StockScanService;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client asks the server for the newest stored daily stock report of one of its colonies. */
public final class RemoteStockRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteStockRequestMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_stock_request", RemoteStockRequestMessage::new);

    private final int requestId;
    private final int colonyId;

    public RemoteStockRequestMessage(int requestId, int colonyId) {
        super(TYPE);
        this.requestId = requestId;
        this.colonyId = colonyId;
    }

    protected RemoteStockRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.colonyId = buf.readVarInt();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeVarInt(this.colonyId);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            StockScanService.sendLatestReport(player, this.requestId, this.colonyId);
        }
    }
}
