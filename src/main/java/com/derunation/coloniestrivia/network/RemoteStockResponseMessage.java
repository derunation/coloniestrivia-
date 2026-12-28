package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Stored daily stock report payload. A stored report with many item types is split into several
 * messages; only the last one has done() == true. day() is the in-game day of the report, or -1
 * when the colony has no stored report yet. deltas() is aligned with stacks()/counts() and is the
 * change from the previous calendar day's report (hasPrevious() == true), or all zeros when there
 * is no previous-day report.
 */
public final class RemoteStockResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteStockResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_stock_response", RemoteStockResponseMessage::new);
    private static final int MAX_ITEMS_PER_MESSAGE = 512;

    private final int requestId;
    private final boolean ok;
    private final String error;
    private final int totalBuildings;
    private final int scannedBuildings;
    private final int skippedContainers;
    private final long day;
    private final boolean hasPrevious;
    private final boolean done;
    private final List<ItemStack> stacks;
    private final long[] counts;
    private final long[] deltas;

    public RemoteStockResponseMessage(
        int requestId, boolean ok, String error, int totalBuildings, int scannedBuildings,
        int skippedContainers, long day, boolean hasPrevious, boolean done,
        List<ItemStack> stacks, long[] counts, long[] deltas
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.ok = ok;
        this.error = error == null ? "" : error;
        this.totalBuildings = Math.max(0, totalBuildings);
        this.scannedBuildings = Math.max(0, scannedBuildings);
        this.skippedContainers = Math.max(0, skippedContainers);
        this.day = day;
        this.hasPrevious = hasPrevious;
        this.done = done;
        this.stacks = List.copyOf(stacks);
        this.counts = counts.clone();
        this.deltas = deltas.clone();
    }

    protected RemoteStockResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.ok = buf.readBoolean();
        this.error = buf.readUtf(256);
        this.totalBuildings = Math.max(0, buf.readVarInt());
        this.scannedBuildings = Math.max(0, buf.readVarInt());
        this.skippedContainers = Math.max(0, buf.readVarInt());
        this.day = buf.readLong();
        this.hasPrevious = buf.readBoolean();
        this.done = buf.readBoolean();
        int size = Math.max(0, Math.min(buf.readVarInt(), MAX_ITEMS_PER_MESSAGE));
        List<ItemStack> decodedStacks = new ArrayList<>(size);
        long[] decodedCounts = new long[size];
        long[] decodedDeltas = new long[size];
        for (int i = 0; i < size; i++) {
            decodedStacks.add(ItemStack.STREAM_CODEC.decode(buf));
            decodedCounts[i] = Math.max(0L, buf.readLong());
            decodedDeltas[i] = buf.readLong();
        }
        this.stacks = List.copyOf(decodedStacks);
        this.counts = decodedCounts;
        this.deltas = decodedDeltas;
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeBoolean(this.ok);
        buf.writeUtf(this.error, 256);
        buf.writeVarInt(this.totalBuildings);
        buf.writeVarInt(this.scannedBuildings);
        buf.writeVarInt(this.skippedContainers);
        buf.writeLong(this.day);
        buf.writeBoolean(this.hasPrevious);
        buf.writeBoolean(this.done);
        int size = Math.min(this.stacks.size(), Math.min(this.counts.length, this.deltas.length));
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            ItemStack.STREAM_CODEC.encode(buf, this.stacks.get(i));
            buf.writeLong(Math.max(0L, this.counts[i]));
            buf.writeLong(this.deltas[i]);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        ClientMessageRouter.dispatch(this);
    }

    public int requestId() {
        return this.requestId;
    }

    public boolean ok() {
        return this.ok;
    }

    public String error() {
        return this.error;
    }

    public int totalBuildings() {
        return this.totalBuildings;
    }

    public int scannedBuildings() {
        return this.scannedBuildings;
    }

    public int skippedContainers() {
        return this.skippedContainers;
    }

    public long day() {
        return this.day;
    }

    public boolean hasPrevious() {
        return this.hasPrevious;
    }

    public boolean done() {
        return this.done;
    }

    public List<ItemStack> stacks() {
        return this.stacks;
    }

    public long[] counts() {
        return this.counts;
    }

    public long[] deltas() {
        return this.deltas;
    }
}
