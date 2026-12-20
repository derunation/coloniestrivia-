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
 * Authoritative container slot counts returned for a building main window.
 */
public final class RemoteSlotsResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteSlotsResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_slots_response", RemoteSlotsResponseMessage::new);

    private final BlockPos buildingPos;
    private final boolean ok;
    private final int emptySlots;
    private final int totalSlots;

    public RemoteSlotsResponseMessage(BlockPos buildingPos, boolean ok, int emptySlots, int totalSlots) {
        super(TYPE);
        this.buildingPos = buildingPos;
        this.ok = ok;
        this.emptySlots = emptySlots;
        this.totalSlots = totalSlots;
    }

    protected RemoteSlotsResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.buildingPos = buf.readBlockPos();
        this.ok = buf.readBoolean();
        this.emptySlots = buf.readVarInt();
        this.totalSlots = buf.readVarInt();
    }

    public static RemoteSlotsResponseMessage error(BlockPos buildingPos) {
        return new RemoteSlotsResponseMessage(buildingPos, false, 0, 0);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(this.buildingPos);
        buf.writeBoolean(this.ok);
        buf.writeVarInt(this.emptySlots);
        buf.writeVarInt(this.totalSlots);
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        RemoteBuildingData.handleSlots(this);
    }

    public BlockPos buildingPos() {
        return this.buildingPos;
    }

    public boolean ok() {
        return this.ok;
    }

    public int emptySlots() {
        return this.emptySlots;
    }

    public int totalSlots() {
        return this.totalSlots;
    }
}
