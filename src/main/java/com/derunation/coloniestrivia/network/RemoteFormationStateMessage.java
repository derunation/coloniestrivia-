package com.derunation.coloniestrivia.network;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.ldtteam.common.network.AbstractClientPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server snapshot of all formations and the guard names/counts they currently contain. */
public final class RemoteFormationStateMessage extends AbstractClientPlayMessage {
    public static final PlayMessageType<RemoteFormationStateMessage> TYPE =
        PlayMessageType.forClient(ColoniesTrivia.MODID, "remote_formation_state", RemoteFormationStateMessage::new);
    private static final int MAX_FORMATIONS = 64;
    private static final int MAX_GUARDS = 1024;
    private static final int MAX_MEMBERS = 256;

    public record MemberRef(int colonyId, BlockPos pos, ResourceLocation dimension) {
    }

    public record GuardEntry(
        String name, String jobPath, int colonyId, int citizenId, ResourceLocation dimension
    ) {
    }

    public record FormationEntry(
        int id, String name, List<GuardEntry> guards, List<MemberRef> members
    ) {
    }

    private final List<FormationEntry> formations;
    private final int capacity;

    public RemoteFormationStateMessage(List<FormationEntry> formations, int capacity) {
        super(TYPE);
        this.formations = List.copyOf(formations);
        this.capacity = Math.max(0, capacity);
    }

    protected RemoteFormationStateMessage(RegistryFriendlyByteBuf buf, PlayMessageType<?> type) {
        super(buf, type);
        int count = Math.min(buf.readVarInt(), MAX_FORMATIONS);
        this.capacity = buf.readVarInt();
        List<FormationEntry> decoded = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int id = buf.readVarInt();
            String name = buf.readUtf(128);
            int guardCount = Math.min(buf.readVarInt(), MAX_GUARDS);
            List<GuardEntry> guards = new ArrayList<>(guardCount);
            for (int j = 0; j < guardCount; j++) {
                guards.add(new GuardEntry(
                    buf.readUtf(128), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(),
                    buf.readResourceLocation()
                ));
            }
            List<MemberRef> members = readMembers(buf);
            decoded.add(new FormationEntry(id, name, List.copyOf(guards), members));
        }
        this.formations = List.copyOf(decoded);
    }

    @Override
    protected void toBytes(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(this.formations.size());
        buf.writeVarInt(this.capacity);
        for (FormationEntry formation : this.formations) {
            buf.writeVarInt(formation.id());
            buf.writeUtf(formation.name(), 128);
            buf.writeVarInt(formation.guards().size());
            for (GuardEntry guard : formation.guards()) {
                buf.writeUtf(guard.name(), 128);
                buf.writeUtf(guard.jobPath(), 128);
                buf.writeVarInt(guard.colonyId());
                buf.writeVarInt(guard.citizenId());
                buf.writeResourceLocation(guard.dimension());
            }
            writeMembers(buf, formation.members());
        }
    }

    @Override
    protected void onExecute(IPayloadContext context, Player player) {
        ClientMessageRouter.dispatch(this);
    }

    public List<FormationEntry> formations() {
        return this.formations;
    }

    public int capacity() {
        return this.capacity;
    }

    public static void writeMembers(RegistryFriendlyByteBuf buf, List<MemberRef> members) {
        buf.writeVarInt(members.size());
        for (MemberRef member : members) {
            buf.writeVarInt(member.colonyId());
            buf.writeBlockPos(member.pos());
            buf.writeResourceLocation(member.dimension());
        }
    }

    public static List<MemberRef> readMembers(RegistryFriendlyByteBuf buf) {
        int size = Math.min(buf.readVarInt(), MAX_MEMBERS);
        List<MemberRef> list = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            list.add(new MemberRef(buf.readVarInt(), buf.readBlockPos(), buf.readResourceLocation()));
        }
        return List.copyOf(list);
    }
}
