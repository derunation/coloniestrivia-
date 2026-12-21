package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client placeholder data for a far-away WindowField.
 */
public final class RemoteFarmFieldResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteFarmFieldResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_farm_field_response", RemoteFarmFieldResponseMessage::new);

    private final int requestId;
    private final BlockPos pos;
    private final boolean ok;
    private final int[] fieldSizes;
    private final String biomeId;

    public RemoteFarmFieldResponseMessage(
        int requestId, BlockPos pos, boolean ok, int[] fieldSizes, String biomeId
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.pos = pos;
        this.ok = ok;
        this.fieldSizes = fieldSizes.clone();
        this.biomeId = biomeId;
    }

    protected RemoteFarmFieldResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.pos = buf.readBlockPos();
        this.ok = buf.readBoolean();
        this.fieldSizes = buf.readVarIntArray();
        this.biomeId = buf.readUtf(32767);
    }

    public static RemoteFarmFieldResponseMessage error(int requestId, BlockPos pos) {
        return new RemoteFarmFieldResponseMessage(requestId, pos, false, new int[0], "");
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeBlockPos(this.pos);
        buf.writeBoolean(this.ok);
        buf.writeVarIntArray(this.fieldSizes);
        buf.writeUtf(this.biomeId, 32767);
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        RemoteBuildingData.handleFarmField(this);
    }

    public int requestId() {
        return this.requestId;
    }

    public BlockPos pos() {
        return this.pos;
    }

    public boolean ok() {
        return this.ok;
    }

    public int[] fieldSizes() {
        return this.fieldSizes;
    }

    public String biomeId() {
        return this.biomeId;
    }
}
