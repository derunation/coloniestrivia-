package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server-computed inventory summary or build/repair resource preview for the currently opened GUI.
 */
public final class RemoteBuildingResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteBuildingResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_building_response", RemoteBuildingResponseMessage::new);

    private final int requestId;
    private final BlockPos buildingPos;
    private final boolean preview;
    private final boolean ok;
    private final List<ItemStack> stacks;
    private final int[] counts;

    public RemoteBuildingResponseMessage(
        int requestId, BlockPos buildingPos, boolean preview, boolean ok, List<ItemStack> stacks, int[] counts
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.buildingPos = buildingPos;
        this.preview = preview;
        this.ok = ok;
        this.stacks = List.copyOf(stacks);
        this.counts = counts.clone();
    }

    protected RemoteBuildingResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.buildingPos = buf.readBlockPos();
        this.preview = buf.readBoolean();
        this.ok = buf.readBoolean();
        int size = buf.readVarInt();
        List<ItemStack> decodedStacks = new ArrayList<>(size);
        int[] decodedCounts = new int[size];
        for (int i = 0; i < size; i++) {
            decodedStacks.add(ItemStack.STREAM_CODEC.decode(buf));
            decodedCounts[i] = buf.readVarInt();
        }
        this.stacks = List.copyOf(decodedStacks);
        this.counts = decodedCounts;
    }

    public static RemoteBuildingResponseMessage error(int requestId, BlockPos buildingPos, boolean preview) {
        return new RemoteBuildingResponseMessage(requestId, buildingPos, preview, false, List.of(), new int[0]);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeBlockPos(this.buildingPos);
        buf.writeBoolean(this.preview);
        buf.writeBoolean(this.ok);
        buf.writeVarInt(this.stacks.size());
        for (int i = 0; i < this.stacks.size(); i++) {
            ItemStack.STREAM_CODEC.encode(buf, this.stacks.get(i));
            buf.writeVarInt(this.counts[i]);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        RemoteBuildingData.handleResponse(this);
    }

    public int requestId() {
        return this.requestId;
    }

    public BlockPos buildingPos() {
        return this.buildingPos;
    }

    public boolean preview() {
        return this.preview;
    }

    public boolean ok() {
        return this.ok;
    }

    public List<ItemStack> stacks() {
        return this.stacks;
    }

    public int[] counts() {
        return this.counts;
    }
}
