package com.derunation.coloniestrivia.formation;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage.FormationEntry;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage.GuardEntry;
import com.derunation.coloniestrivia.network.RemoteFormationStateMessage.MemberRef;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.items.ModItems;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/** Server-side persistent formation store (one JSON file per save). */
public final class FormationService {
    public static final int ACTION_CREATE = 0;
    public static final int ACTION_RENAME = 1;
    public static final int ACTION_DELETE = 2;
    public static final int ACTION_SET_MEMBERS = 3;
    public static final int ACTION_ADD_MEMBERS = 4;

    private static final int MAX_NAME_LENGTH = 48;
    private static final int MAX_MEMBERS = 256;
    private static final ResourceLocation FORMATION_TRAINING_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/formation_training");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<Formation> FORMATIONS = new ArrayList<>();
    private static final Map<UUID, Integer> CAPACITIES = new LinkedHashMap<>();
    private static int nextId = 1;
    private static Path loadedFile;
    private static boolean capacityMigrationPending;

    private FormationService() {
    }

    public static final class Formation {
        private final int id;
        private String name;
        private List<Member> members;

        private Formation(int id, String name, List<Member> members) {
            this.id = id;
            this.name = name;
            this.members = new ArrayList<>(members);
        }
    }

    private record Member(int colonyId, String dimension, BlockPos pos) {
    }

    private static final Comparator<String> GUARD_PATH_ORDER = Comparator.comparingInt(FormationService::guardRank);

    public static void reset() {
        FORMATIONS.clear();
        CAPACITIES.clear();
        nextId = 1;
        loadedFile = null;
        capacityMigrationPending = false;
    }

    public static void sync(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ensureLoaded(player.server);
        if (capacityMigrationPending && !CAPACITIES.containsKey(player.getUUID())) {
            CAPACITIES.put(player.getUUID(), FORMATIONS.size());
            capacityMigrationPending = false;
            save(player.server);
        }
        new RemoteFormationStateMessage(snapshot(player.server), capacityOf(player)).sendToPlayer(player);
    }

    public static void handleAction(
        ServerPlayer player, int action, int formationId, String name, List<MemberRef> memberRefs
    ) {
        if (player == null) {
            return;
        }
        MinecraftServer server = player.server;
        ensureLoaded(server);
        switch (action) {
            case ACTION_CREATE -> create(player);
            case ACTION_RENAME -> rename(server, formationId, name);
            case ACTION_DELETE -> delete(server, formationId);
            case ACTION_SET_MEMBERS -> setMembers(player, formationId, memberRefs, false);
            case ACTION_ADD_MEMBERS -> setMembers(player, formationId, memberRefs, true);
            default -> {
            }
        }
        sync(player);
    }

    private static void create(ServerPlayer player) {
        int capacity = capacityOf(player);
        if (player.isCreative()) {
            int needed = FORMATIONS.size() + 1;
            if (needed > capacity) {
                CAPACITIES.put(player.getUUID(), needed);
            }
        } else if (FORMATIONS.size() >= capacity) {
            if (!consumeBanner(player)) {
                return;
            }
            CAPACITIES.put(player.getUUID(), capacity + 1);
        }
        int id = nextFreeId();
        nextId = Math.max(nextId, id + 1);
        FORMATIONS.add(new Formation(id, "编队" + id, List.of()));
        FORMATIONS.sort(Comparator.comparingInt(formation -> formation.id));
        save(player.server);
    }

    private static int capacityOf(ServerPlayer player) {
        int capacity = CAPACITIES.getOrDefault(player.getUUID(), 0);
        // Formation Training is a colony research. Its two rally banners are represented by two
        // free formation slots for every manager of a colony that has completed it; previously
        // purchased slots above two are kept.
        if (capacity < 2 && hasFormationTraining(player)) {
            CAPACITIES.put(player.getUUID(), 2);
            save(player.server);
            return 2;
        }
        return capacity;
    }

    private static boolean hasFormationTraining(ServerPlayer player) {
        for (ServerLevel level : player.server.getAllLevels()) {
            for (IColony colony : IColonyManager.getInstance().getColonies(level)) {
                if (colony == null || colony.getPermissions() == null
                    || !colony.getPermissions().isColonyMember(player)
                    || !colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS)) {
                    continue;
                }
                var researchManager = colony.getResearchManager();
                var researchTree = researchManager == null ? null : researchManager.getResearchTree();
                if (researchTree != null && researchTree.isComplete(FORMATION_TRAINING_RESEARCH)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int nextFreeId() {
        Set<Integer> used = new LinkedHashSet<>();
        for (Formation formation : FORMATIONS) {
            used.add(formation.id);
        }
        int id = 1;
        while (used.contains(id)) {
            id++;
        }
        return id;
    }

    private static void rename(MinecraftServer server, int formationId, String name) {
        Formation formation = find(formationId);
        if (formation == null || name == null) {
            return;
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH) {
            return;
        }
        formation.name = trimmed;
        save(server);
    }

    private static void delete(MinecraftServer server, int formationId) {
        Formation formation = find(formationId);
        if (formation == null) {
            return;
        }
        FORMATIONS.remove(formation);
        save(server);
    }

    private static void setMembers(
        ServerPlayer player, int formationId, List<MemberRef> refs, boolean append
    ) {
        Formation formation = find(formationId);
        if (formation == null) {
            return;
        }
        List<Member> validated = validateMembers(player, refs);
        if (append) {
            LinkedHashSet<Member> union = new LinkedHashSet<>(formation.members);
            union.addAll(validated);
            formation.members = new ArrayList<>(union);
        } else {
            formation.members = new ArrayList<>(validated);
        }
        // Exclusive membership: the most recent formation a guard building is written into owns it.
        // Remove those members from every other formation (including stale duplicates).
        Set<Member> owned = new LinkedHashSet<>(formation.members);
        for (Formation other : FORMATIONS) {
            if (other != formation) {
                other.members.removeIf(owned::contains);
            }
        }
        save(player.server);
    }

    private static List<Member> validateMembers(ServerPlayer player, List<MemberRef> refs) {
        List<Member> result = new ArrayList<>();
        if (refs == null) {
            return result;
        }
        Set<Member> seen = new LinkedHashSet<>();
        for (MemberRef ref : refs) {
            if (ref == null || seen.size() >= MAX_MEMBERS) {
                continue;
            }
            ServerLevel level = levelOf(player.server, ref.dimension());
            if (level == null || ref.pos() == null) {
                continue;
            }
            IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(level, ref.pos());
            if (colony == null || colony.getID() != ref.colonyId()
                || !colony.getPermissions().hasPermission(player, Action.RALLY_GUARDS)) {
                continue;
            }
            IBuilding building = colony.getServerBuildingManager().getBuilding(ref.pos());
            if (!(building instanceof AbstractBuildingGuards)) {
                continue;
            }
            Member member = new Member(colony.getID(), ref.dimension().toString(), ref.pos().immutable());
            if (seen.add(member)) {
                result.add(member);
            }
        }
        return result;
    }

    private static ServerLevel levelOf(MinecraftServer server, ResourceLocation dimension) {
        if (dimension == null) {
            return null;
        }
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
    }

    private static boolean consumeBanner(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.is(ModItems.bannerRallyGuards)) {
                stack.shrink(1);
                inventory.setChanged();
                return true;
            }
        }
        return false;
    }

    private static Formation find(int id) {
        for (Formation formation : FORMATIONS) {
            if (formation.id == id) {
                return formation;
            }
        }
        return null;
    }

    private static List<FormationEntry> snapshot(MinecraftServer server) {
        List<FormationEntry> result = new ArrayList<>();
        for (Formation formation : FORMATIONS) {
            List<MemberRef> members = new ArrayList<>();
            for (Member member : formation.members) {
                members.add(new MemberRef(member.colonyId, member.pos,
                    ResourceLocation.parse(member.dimension)));
            }
            result.add(new FormationEntry(formation.id, formation.name,
                guardsOf(server, formation), List.copyOf(members)));
        }
        return result;
    }

    private static List<GuardEntry> guardsOf(MinecraftServer server, Formation formation) {
        Map<String, GuardEntry> guards = new LinkedHashMap<>();
        for (Member member : formation.members) {
            ResourceLocation dimension;
            try {
                dimension = ResourceLocation.parse(member.dimension);
            } catch (RuntimeException exception) {
                continue;
            }
            ServerLevel level = levelOf(server, dimension);
            if (level == null) {
                continue;
            }
            IColony colony = IColonyManager.getInstance().getColonyByPosFromWorld(level, member.pos);
            if (colony == null) {
                continue;
            }
            IBuilding building = colony.getServerBuildingManager().getBuilding(member.pos);
            if (building == null) {
                continue;
            }
            for (ICitizenData citizen : building.getAllAssignedCitizen()) {
                if (citizen == null) {
                    continue;
                }
                IJob<?> job = citizen.getJob();
                if (job == null || job.getJobRegistryEntry() == null) {
                    continue;
                }
                ResourceLocation jobKey = job.getJobRegistryEntry().getKey();
                if (guardRank(jobKey) < 0) {
                    continue;
                }
                guards.putIfAbsent(colony.getID() + ":" + citizen.getId(),
                    new GuardEntry(citizen.getName(), jobKey.getPath(),
                        colony.getID(), citizen.getId(), dimension));
            }
        }
        List<GuardEntry> list = new ArrayList<>(guards.values());
        list.sort(Comparator.comparingInt((GuardEntry guard) -> guardRank(guard.jobPath()))
            .thenComparing(GuardEntry::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    /**
     * Returns the live guards of each formation, grouped per formation. The store is loaded on
     * demand so server-side formation combat effects still work after a restart even if no player
     * has opened the formation UI yet.
     */
    public static List<List<AbstractEntityCitizen>> liveGuardGroups(MinecraftServer server) {
        if (server == null) {
            return List.of();
        }
        ensureLoaded(server);
        List<List<AbstractEntityCitizen>> groups = new ArrayList<>();
        for (Formation formation : FORMATIONS) {
            LinkedHashSet<AbstractEntityCitizen> guards = new LinkedHashSet<>();
            for (Member member : formation.members) {
                ResourceLocation dimension;
                try {
                    dimension = ResourceLocation.parse(member.dimension);
                } catch (RuntimeException exception) {
                    continue;
                }
                ServerLevel level = levelOf(server, dimension);
                if (level == null) {
                    continue;
                }
                IColony colony = IColonyManager.getInstance()
                    .getColonyByPosFromWorld(level, member.pos);
                if (colony == null) {
                    continue;
                }
                IBuilding building = colony.getServerBuildingManager().getBuilding(member.pos);
                if (!(building instanceof AbstractBuildingGuards)) {
                    continue;
                }
                for (ICitizenData citizen : building.getAllAssignedCitizen()) {
                    if (citizen == null) {
                        continue;
                    }
                    IJob<?> job = citizen.getJob();
                    if (job == null || job.getJobRegistryEntry() == null
                        || guardRank(job.getJobRegistryEntry().getKey()) > 5) {
                        continue;
                    }
                    citizen.getEntity().ifPresent(guards::add);
                }
            }
            if (!guards.isEmpty()) {
                groups.add(new ArrayList<>(guards));
            }
        }
        return groups;
    }

    private static int guardRank(String path) {
        if (path == null) {
            return 99;
        }
        return switch (path) {
            case "knight" -> 0;
            case "huscarl" -> 1;
            case "ranger" -> 2;
            case "druid" -> 3;
            case "marksman" -> 4;
            case "cavalry" -> 5;
            default -> 99;
        };
    }

    private static int guardRank(ResourceLocation key) {
        return key == null ? 99 : guardRank(key.getPath());
    }

    private static void ensureLoaded(MinecraftServer server) {
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("coloniestrivia-formations.json");
        if (file.equals(loadedFile)) {
            return;
        }
        loadedFile = file;
        FORMATIONS.clear();
        CAPACITIES.clear();
        nextId = 1;
        capacityMigrationPending = false;
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (root.has("nextId")) {
                nextId = Math.max(1, root.get("nextId").getAsInt());
            }
            JsonArray array = root.getAsJsonArray("formations");
            if (array != null) {
                for (JsonElement element : array) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject object = element.getAsJsonObject();
                    int id = object.get("id").getAsInt();
                    String name = object.get("name").getAsString();
                    List<Member> members = new ArrayList<>();
                    JsonArray memberArray = object.getAsJsonArray("members");
                    if (memberArray != null) {
                        for (JsonElement memberElement : memberArray) {
                            if (!memberElement.isJsonObject()) {
                                continue;
                            }
                            JsonObject member = memberElement.getAsJsonObject();
                            members.add(new Member(
                                member.get("colonyId").getAsInt(),
                                member.get("dimension").getAsString(),
                                new BlockPos(member.get("x").getAsInt(),
                                    member.get("y").getAsInt(), member.get("z").getAsInt())
                            ));
                        }
                    }
                    FORMATIONS.add(new Formation(id, name, members));
                    nextId = Math.max(nextId, id + 1);
                }
            }
            FORMATIONS.sort(Comparator.comparingInt(formation -> formation.id));
            JsonObject capacities = root.getAsJsonObject("capacities");
            if (capacities != null) {
                for (var entry : capacities.entrySet()) {
                    try {
                        CAPACITIES.put(UUID.fromString(entry.getKey()), entry.getValue().getAsInt());
                    } catch (RuntimeException ignored) {
                    }
                }
            } else if (!FORMATIONS.isEmpty()) {
                // 0.3.8 had no per-player capacity map; treat the first player touching the save
                // (the singleplayer owner) as having capacity for the formations already present.
                capacityMigrationPending = true;
            }
            // Repair legacy saves that could store one guard building in several formations.
            // Higher-numbered (later/edited) formations keep the building.
            Set<Member> claimed = new LinkedHashSet<>();
            boolean cleaned = false;
            for (int i = FORMATIONS.size() - 1; i >= 0; i--) {
                cleaned |= FORMATIONS.get(i).members.removeIf(member -> !claimed.add(member));
            }
            if (cleaned) {
                save(server);
            }
        } catch (IOException | RuntimeException exception) {
            ColoniesTrivia.LOGGER.warn("Could not read formations from {}", file, exception);
            FORMATIONS.clear();
            CAPACITIES.clear();
            nextId = 1;
        }
    }

    private static void save(MinecraftServer server) {
        if (loadedFile == null) {
            return;
        }
        JsonObject root = new JsonObject();
        root.addProperty("nextId", nextId);
        JsonObject capacities = new JsonObject();
        for (Map.Entry<UUID, Integer> entry : CAPACITIES.entrySet()) {
            capacities.addProperty(entry.getKey().toString(), entry.getValue());
        }
        root.add("capacities", capacities);
        JsonArray array = new JsonArray();
        for (Formation formation : FORMATIONS) {
            JsonObject object = new JsonObject();
            object.addProperty("id", formation.id);
            object.addProperty("name", formation.name);
            JsonArray members = new JsonArray();
            for (Member member : formation.members) {
                JsonObject memberObject = new JsonObject();
                memberObject.addProperty("colonyId", member.colonyId);
                memberObject.addProperty("dimension", member.dimension);
                memberObject.addProperty("x", member.pos.getX());
                memberObject.addProperty("y", member.pos.getY());
                memberObject.addProperty("z", member.pos.getZ());
                members.add(memberObject);
            }
            object.add("members", members);
            array.add(object);
        }
        root.add("formations", array);
        try {
            Path parent = loadedFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(loadedFile, GSON.toJson(root));
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.warn("Could not save formations to {}", loadedFile, exception);
        }
    }
}
