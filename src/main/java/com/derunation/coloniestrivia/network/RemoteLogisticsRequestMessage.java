package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.logistics.LogisticsRules.SlotRule;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client asks for, or saves, the equipment rules of one building-type/job pair. */
public final class RemoteLogisticsRequestMessage extends AbstractServerPlayMessage {
    public static final PlayMessageType<RemoteLogisticsRequestMessage> TYPE =
        PlayMessageType.forServer(
            ColoniesTrivia.MODID, "remote_logistics_request", RemoteLogisticsRequestMessage::new);
    private static final int MAX_RULES = 16;

    private final int colonyId;
    private final boolean save;
    private final String buildingType;
    private final String job;
    private final List<SlotRule> rules;

    public RemoteLogisticsRequestMessage(
        int colonyId, boolean save, String buildingType, String job, List<SlotRule> rules
    ) {
        super(TYPE);
        this.colonyId = colonyId;
        this.save = save;
        this.buildingType = buildingType == null ? "" : buildingType;
        this.job = job == null ? "" : job;
        this.rules = rules == null ? List.of() : List.copyOf(rules);
    }

    protected RemoteLogisticsRequestMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.colonyId = buf.readVarInt();
        this.save = buf.readBoolean();
        this.buildingType = buf.readUtf(128);
        this.job = buf.readUtf(128);
        int size = Math.min(Math.max(0, buf.readVarInt()), MAX_RULES);
        List<SlotRule> decoded = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            String slot = buf.readUtf(64);
            String mode = buf.readUtf(32);
            String item = buf.readUtf(256);
            decoded.add(new SlotRule(slot, mode, item));
        }
        this.rules = List.copyOf(decoded);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.colonyId);
        buf.writeBoolean(this.save);
        buf.writeUtf(this.buildingType, 128);
        buf.writeUtf(this.job, 128);
        int size = Math.min(this.rules.size(), MAX_RULES);
        buf.writeVarInt(size);
        for (int i = 0; i < size; i++) {
            SlotRule rule = this.rules.get(i);
            buf.writeUtf(rule.slot(), 64);
            buf.writeUtf(rule.mode(), 32);
            buf.writeUtf(rule.item(), 256);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, ServerPlayer player) {
        if (player != null) {
            LogisticsService.handleClientMessage(
                player, this.colonyId, this.save, this.buildingType, this.job, this.rules);
        }
    }
}
