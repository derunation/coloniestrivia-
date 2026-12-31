package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.guard.TroopCompositionService.Entry;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client loads, previews or saves the troop composition page's building rules. */
public final class RemoteTroopCompositionRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteTroopCompositionRequestMessage> TYPE =
        PlayMessageType.forServer(
            ColoniesTrivia.MODID, "remote_troop_composition_request",
            RemoteTroopCompositionRequestMessage::new);
    private static final int MAX_ENTRIES = 256;
    private static final int MAX_SLOTS = 8;

    private final int colonyId;
    private final int action;
    private final List<Entry> entries;

    public RemoteTroopCompositionRequestMessage(
        int colonyId, int action, List<Entry> entries
    ) {
        super(TYPE);
        this.colonyId = colonyId;
        this.action = action;
        this.entries = entries == null ? List.of() : List.copyOf(entries);
    }

    protected RemoteTroopCompositionRequestMessage(
        RegistryFriendlyByteBuf buf, PlayMessageType<?> type
    ) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
        this.action = buf.readVarInt();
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
        buf.writeVarInt(this.action);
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
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            TroopCompositionService.handleClientMessage(
                player, this.colonyId, this.action, this.entries);
        }
    }
}
