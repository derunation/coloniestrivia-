package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.guard.TroopCompositionService.Entry;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server sends the saved troop composition entries of a colony. {@code overview} messages only
 * refresh the client map cache; {@code preview} messages answer a conflict check.
 */
public final class RemoteTroopCompositionStateMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteTroopCompositionStateMessage> TYPE =
        PlayMessageType.forClient(
            ColoniesTrivia.MODID, "remote_troop_composition_state",
            RemoteTroopCompositionStateMessage::new);
    private static final int MAX_ENTRIES = 128;
    private static final int MAX_SLOTS = 8;

    private final int colonyId;
    private final String error;
    private final int conflictCount;
    private final boolean preview;
    private final boolean overview;
    private final List<Entry> entries;

    public RemoteTroopCompositionStateMessage(
        int colonyId, String error, int conflictCount, boolean preview, boolean overview,
        List<Entry> entries
    ) {
        super(TYPE);
        this.colonyId = colonyId;
        this.error = error == null ? "" : error;
        this.conflictCount = Math.max(0, conflictCount);
        this.preview = preview;
        this.overview = overview;
        this.entries = entries == null ? List.of() : List.copyOf(entries);
    }

    protected RemoteTroopCompositionStateMessage(
        RegistryFriendlyByteBuf buf, PlayMessageType<?> type
    ) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
        this.error = buf.readUtf(256);
        this.conflictCount = Math.max(0, buf.readVarInt());
        this.preview = buf.readBoolean();
        this.overview = buf.readBoolean();
        int count = Math.min(Math.max(0, buf.readVarInt()), MAX_ENTRIES);
        List<Entry> decoded = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            BlockPos pos = buf.readBlockPos();
            int slotCount = Math.min(Math.max(0, buf.readVarInt()), MAX_SLOTS);
            List<String> slots = new ArrayList<>(slotCount);
            for (int j = 0; j < slotCount; j++) {
                slots.add(buf.readUtf(128));
            }
            decoded.add(new Entry(
                pos, slots, buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean()));
        }
        this.entries = List.copyOf(decoded);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.colonyId);
        buf.writeUtf(this.error, 256);
        buf.writeVarInt(this.conflictCount);
        buf.writeBoolean(this.preview);
        buf.writeBoolean(this.overview);
        int count = Math.min(this.entries.size(), MAX_ENTRIES);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Entry entry = this.entries.get(i);
            buf.writeBlockPos(entry.pos());
            int slotCount = Math.min(entry.slots().size(), MAX_SLOTS);
            buf.writeVarInt(slotCount);
            for (int j = 0; j < slotCount; j++) {
                buf.writeUtf(entry.slots().get(j), 128);
            }
            buf.writeVarInt(entry.knightThreshold());
            buf.writeVarInt(entry.archerThreshold());
            buf.writeVarInt(entry.druidThreshold());
            buf.writeBoolean(entry.hireTrainees());
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        ClientMessageRouter.dispatch(this);
    }

    public int colonyId() {
        return this.colonyId;
    }

    public String error() {
        return this.error;
    }

    public int conflictCount() {
        return this.conflictCount;
    }

    public boolean preview() {
        return this.preview;
    }

    public boolean overview() {
        return this.overview;
    }

    public List<Entry> entries() {
        return this.entries;
    }
}
