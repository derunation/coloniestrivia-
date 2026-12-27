package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.stock.StockScanService;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client closes its stock view and asks the server to stop the running scan. */
public final class RemoteStockCancelMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteStockCancelMessage> TYPE =
        PlayMessageType.forServer(ColoniesTrivia.MODID, "remote_stock_cancel", RemoteStockCancelMessage::new);

    private final int requestId;

    public RemoteStockCancelMessage(int requestId) {
        super(TYPE);
        this.requestId = requestId;
    }

    protected RemoteStockCancelMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            StockScanService.cancel(player, this.requestId);
        }
    }
}
