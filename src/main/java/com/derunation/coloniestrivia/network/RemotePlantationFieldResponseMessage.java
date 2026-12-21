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
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client placeholder data for a far-away plantation field window.
 */
public final class RemotePlantationFieldResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemotePlantationFieldResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_plantation_field_response", RemotePlantationFieldResponseMessage::new);

    private final int requestId;
    private final BlockPos pos;
    private final boolean ok;
    private final String packName;
    private final String blueprintPath;
    private final String schematicName;
    private final int rotationMirrorOrdinal;
    private final List<String> fieldTags;

    public RemotePlantationFieldResponseMessage(
        int requestId, BlockPos pos, boolean ok, String packName, String blueprintPath,
        String schematicName, int rotationMirrorOrdinal, List<String> fieldTags
    ) {
        super(TYPE);
        this.requestId = requestId;
        this.pos = pos;
        this.ok = ok;
        this.packName = packName;
        this.blueprintPath = blueprintPath;
        this.schematicName = schematicName;
        this.rotationMirrorOrdinal = rotationMirrorOrdinal;
        this.fieldTags = List.copyOf(fieldTags);
    }

    protected RemotePlantationFieldResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.requestId = buf.readVarInt();
        this.pos = buf.readBlockPos();
        this.ok = buf.readBoolean();
        this.packName = buf.readUtf(32767);
        this.blueprintPath = buf.readUtf(32767);
        this.schematicName = buf.readUtf(32767);
        this.rotationMirrorOrdinal = buf.readVarInt();
        int size = buf.readVarInt();
        List<String> tags = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            tags.add(buf.readUtf(32767));
        }
        this.fieldTags = List.copyOf(tags);
    }

    public static RemotePlantationFieldResponseMessage error(int requestId, BlockPos pos) {
        return new RemotePlantationFieldResponseMessage(requestId, pos, false, "", "", "", 0, List.of());
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.requestId);
        buf.writeBlockPos(this.pos);
        buf.writeBoolean(this.ok);
        buf.writeUtf(this.packName, 32767);
        buf.writeUtf(this.blueprintPath, 32767);
        buf.writeUtf(this.schematicName, 32767);
        buf.writeVarInt(this.rotationMirrorOrdinal);
        buf.writeVarInt(this.fieldTags.size());
        for (String tag : this.fieldTags) {
            buf.writeUtf(tag, 32767);
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        RemoteBuildingData.handlePlantationField(this);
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

    public String packName() {
        return this.packName;
    }

    public String blueprintPath() {
        return this.blueprintPath;
    }

    public String schematicName() {
        return this.schematicName;
    }

    public int rotationMirrorOrdinal() {
        return this.rotationMirrorOrdinal;
    }

    public List<String> fieldTags() {
        return this.fieldTags;
    }
}
