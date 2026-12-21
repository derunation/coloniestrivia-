package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.remote.RemoteBuildingData;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server list of decoration controller positions for one colony in one dimension.
 */
public final class RemoteDecorationsResponseMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteDecorationsResponseMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_decorations_response", RemoteDecorationsResponseMessage::new);

    private final ResourceKey<Level> dimension;
    private final int colonyId;
    private final boolean ok;
    private final List<DecorationData> decorations;

    public RemoteDecorationsResponseMessage(
        ResourceKey<Level> dimension, int colonyId, boolean ok, List<DecorationData> decorations
    ) {
        super(TYPE);
        this.dimension = dimension;
        this.colonyId = colonyId;
        this.ok = ok;
        this.decorations = List.copyOf(decorations);
    }

    protected RemoteDecorationsResponseMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        this.dimension = buf.readResourceKey(Registries.DIMENSION);
        this.colonyId = buf.readVarInt();
        this.ok = buf.readBoolean();
        int size = buf.readVarInt();
        List<DecorationData> decoded = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            BlockPos pos = buf.readBlockPos();
            String packName = buf.readUtf(32767);
            String blueprintPath = buf.readUtf(32767);
            String schematicName = buf.readUtf(32767);
            int rotationMirror = buf.readVarInt();
            decoded.add(new DecorationData(pos, packName, blueprintPath, schematicName, rotationMirror));
        }
        this.decorations = List.copyOf(decoded);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeResourceKey(this.dimension);
        buf.writeVarInt(this.colonyId);
        buf.writeBoolean(this.ok);
        buf.writeVarInt(this.decorations.size());
        for (DecorationData decoration : this.decorations) {
            buf.writeBlockPos(decoration.pos());
            buf.writeUtf(decoration.packName(), 32767);
            buf.writeUtf(decoration.blueprintPath(), 32767);
            buf.writeUtf(decoration.schematicName(), 32767);
            buf.writeVarInt(decoration.rotationMirrorOrdinal());
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        RemoteBuildingData.handleDecorations(this);
    }

    public ResourceKey<Level> dimension() {
        return this.dimension;
    }

    public int colonyId() {
        return this.colonyId;
    }

    public boolean ok() {
        return this.ok;
    }

    public List<DecorationData> decorations() {
        return this.decorations;
    }

    public record DecorationData(
        BlockPos pos,
        String packName,
        String blueprintPath,
        String schematicName,
        int rotationMirrorOrdinal
    ) {
    }
}
