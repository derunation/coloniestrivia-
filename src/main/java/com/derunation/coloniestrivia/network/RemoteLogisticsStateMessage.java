package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.logistics.LogisticsRules.Entry;
import com.derunation.coloniestrivia.logistics.LogisticsRules.SlotRule;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server sends the saved equipment rules of a colony to the logistics panel. */
public final class RemoteLogisticsStateMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteLogisticsStateMessage> TYPE =
        PlayMessageType.forClient(
            ColoniesTrivia.MODID, "remote_logistics_state", RemoteLogisticsStateMessage::new);
    private static final int MAX_ENTRIES = 128;
    private static final int MAX_RULES = 16;

    private final int colonyId;
    private final String error;
    private final List<Entry> entries;

    public RemoteLogisticsStateMessage(int colonyId, String error, List<Entry> entries) {
        super(TYPE);
        this.colonyId = colonyId;
        this.error = error == null ? "" : error;
        this.entries = entries == null ? List.of() : List.copyOf(entries);
    }

    protected RemoteLogisticsStateMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
        this.error = buf.readUtf(256);
        int entryCount = Math.min(Math.max(0, buf.readVarInt()), MAX_ENTRIES);
        List<Entry> decoded = new ArrayList<>(entryCount);
        for (int i = 0; i < entryCount; i++) {
            String buildingType = buf.readUtf(128);
            String job = buf.readUtf(128);
            int ruleCount = Math.min(Math.max(0, buf.readVarInt()), MAX_RULES);
            List<SlotRule> rules = new ArrayList<>(ruleCount);
            for (int j = 0; j < ruleCount; j++) {
                rules.add(new SlotRule(buf.readUtf(64), buf.readUtf(32), buf.readUtf(256)));
            }
            decoded.add(new Entry(buildingType, job, rules));
        }
        this.entries = List.copyOf(decoded);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.colonyId);
        buf.writeUtf(this.error, 256);
        int entryCount = Math.min(this.entries.size(), MAX_ENTRIES);
        buf.writeVarInt(entryCount);
        for (int i = 0; i < entryCount; i++) {
            Entry entry = this.entries.get(i);
            buf.writeUtf(entry.buildingType(), 128);
            buf.writeUtf(entry.job(), 128);
            int ruleCount = Math.min(entry.rules().size(), MAX_RULES);
            buf.writeVarInt(ruleCount);
            for (int j = 0; j < ruleCount; j++) {
                SlotRule rule = entry.rules().get(j);
                buf.writeUtf(rule.slot(), 64);
                buf.writeUtf(rule.mode(), 32);
                buf.writeUtf(rule.item(), 256);
            }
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

    public List<Entry> entries() {
        return this.entries;
    }
}
