package com.derunation.coloniestrivia.guard;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.mixin.WorkerBuildingModuleAccessor;
import com.derunation.coloniestrivia.network.RemoteTroopCompositionStateMessage;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.HiringMode;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.buildings.modules.GuardBuildingModule;
import com.minecolonies.core.colony.buildings.modules.SettingsModule;
import com.minecolonies.core.colony.buildings.modules.settings.BoolSetting;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Server-side "Troop Composition" rules and automatic hiring for guard buildings.
 *
 * <p>Each building stores one entry per permanent guard slot, in the order of the building's
 * maximum-level capacity. A slot is either a guard job id or {@link #AUTO}. Specific slots are
 * maintained by this mod; AUTO slots are left to MineColonies' native automatic hiring. Slots
 * beyond the building's current capacity are remembered but ignored until an upgrade makes them
 * available.</p>
 */
public final class TroopCompositionService {
    public static final ResourceLocation RESEARCH_ID =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/troop_composition");
    /** Whether the page and its automatic hiring effects require completing the research. */
    public static final boolean GATING_ENABLED = true;

    public static final String AUTO = "AUTO";
    public static final int ACTION_LOAD = 0;
    public static final int ACTION_PREVIEW = 1;
    public static final int ACTION_SAVE = 2;
    public static final int ACTION_SAVE_DISMISS = 3;
    public static final String GROUP_KNIGHT = "knight";
    public static final String GROUP_ARCHER = "archer";
    public static final String GROUP_DRUID = "druid";

    public static final String JOB_KNIGHT = "minecolonies:knight";
    public static final String JOB_RANGER = "minecolonies:ranger";
    public static final String JOB_DRUID = "minecolonies:druid";
    public static final String JOB_MARKSMAN = "minecolonies:marksman";
    public static final String JOB_HUSCARL = "minecolonies:huscarl";
    public static final String JOB_CAVALRY = "minecolonies:cavalry";

    public static final String BARRACKS_TOWER = "minecolonies:barrackstower";
    public static final String GUARD_TOWER = "minecolonies:guardtower";
    public static final String GATE_HOUSE = "minecolonies:gatehouse";
    public static final String STABLE = "minecolonies:stable";

    private static final List<String> KNIGHT_GROUP_JOBS =
        List.of(JOB_KNIGHT, JOB_HUSCARL, JOB_CAVALRY);
    private static final List<String> ARCHER_GROUP_JOBS = List.of(JOB_RANGER, JOB_MARKSMAN);
    private static final List<String> DRUID_GROUP_JOBS = List.of(JOB_DRUID);
    private static final List<String> ALL_GUARD_JOBS = List.of(
        JOB_KNIGHT, JOB_RANGER, JOB_DRUID, JOB_MARKSMAN, JOB_HUSCARL, JOB_CAVALRY
    );
    private static final Map<String, List<String>> ALLOWED_JOBS = Map.of(
        BARRACKS_TOWER, List.of(JOB_KNIGHT, JOB_RANGER, JOB_DRUID, JOB_MARKSMAN, JOB_HUSCARL),
        GUARD_TOWER, List.of(JOB_KNIGHT, JOB_RANGER, JOB_MARKSMAN, JOB_HUSCARL),
        GATE_HOUSE, List.of(JOB_KNIGHT, JOB_RANGER),
        STABLE, List.of(JOB_CAVALRY)
    );
    /** Permanent slot counts at the building's maximum level in MineColonies 1.21.1. */
    private static final Map<String, Integer> MAX_SLOTS = Map.of(
        BARRACKS_TOWER, 5,
        GUARD_TOWER, 1,
        GATE_HOUSE, 2,
        STABLE, 5
    );

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<BuildingKey, Rule> RULES = new HashMap<>();
    private static Path storagePath;

    public record Rule(
        String buildingType, List<String> slots, int knightThreshold, int archerThreshold,
        int druidThreshold, boolean hireTrainees
    ) {
        public Rule {
            buildingType = buildingType == null ? "" : buildingType;
            slots = slots == null ? List.of() : List.copyOf(slots);
            knightThreshold = clampThreshold(knightThreshold);
            archerThreshold = clampThreshold(archerThreshold);
            druidThreshold = clampThreshold(druidThreshold);
        }
    }

    /** Wire payload for one building's composition. */
    public record Entry(
        BlockPos pos, List<String> slots, int knightThreshold, int archerThreshold,
        int druidThreshold, boolean hireTrainees
    ) {
        public Entry {
            pos = pos == null ? BlockPos.ZERO : pos.immutable();
            slots = slots == null ? List.of() : List.copyOf(slots);
        }
    }

    private record BuildingKey(int colonyId, ResourceLocation dimension, BlockPos pos) {
    }

    private static final class StoredRoot {
        private List<StoredEntry> entries = new ArrayList<>();
    }

    private static final class StoredEntry {
        private int colonyId;
        private String dimension;
        private String buildingType;
        private int x;
        private int y;
        private int z;
        private int knightThreshold;
        private int archerThreshold;
        private int druidThreshold;
        private boolean hireTrainees;
        private List<String> slots = new ArrayList<>();
    }

    private TroopCompositionService() {
    }

    public static List<String> allowedJobs(ResourceLocation buildingType) {
        return buildingType == null ? List.of()
            : ALLOWED_JOBS.getOrDefault(buildingType.toString(), List.of());
    }

    public static int maxSlots(ResourceLocation buildingType) {
        return buildingType == null ? 0
            : MAX_SLOTS.getOrDefault(buildingType.toString(), 0);
    }

    public static String groupForJob(String jobKey) {
        if (KNIGHT_GROUP_JOBS.contains(jobKey)) {
            return GROUP_KNIGHT;
        }
        if (ARCHER_GROUP_JOBS.contains(jobKey)) {
            return GROUP_ARCHER;
        }
        return DRUID_GROUP_JOBS.contains(jobKey) ? GROUP_DRUID : "";
    }

    public static int thresholdFor(Rule rule, String group) {
        return switch (group) {
            case GROUP_KNIGHT -> rule.knightThreshold();
            case GROUP_ARCHER -> rule.archerThreshold();
            case GROUP_DRUID -> rule.druidThreshold();
            default -> 0;
        };
    }

    private static Skill skillForGroup(String group) {
        return switch (group) {
            case GROUP_KNIGHT -> Skill.Adaptability;
            case GROUP_ARCHER -> Skill.Agility;
            case GROUP_DRUID -> Skill.Mana;
            default -> null;
        };
    }

    private static int clampThreshold(int value) {
        return Math.max(0, Math.min(999, value));
    }

    public static void load(MinecraftServer server) {
        RULES.clear();
        if (server == null) {
            storagePath = null;
            return;
        }
        storagePath = server.getWorldPath(LevelResource.ROOT)
            .resolve("coloniestrivia-troop-composition.json");
        if (!Files.isRegularFile(storagePath)) {
            return;
        }
        try {
            StoredRoot root = GSON.fromJson(
                Files.readString(storagePath, StandardCharsets.UTF_8), StoredRoot.class);
            if (root == null || root.entries == null) {
                return;
            }
            for (StoredEntry entry : root.entries) {
                if (entry == null || entry.dimension == null || entry.buildingType == null) {
                    continue;
                }
                ResourceLocation dimension = ResourceLocation.tryParse(entry.dimension);
                ResourceLocation type = ResourceLocation.tryParse(entry.buildingType);
                if (dimension == null || type == null || maxSlots(type) <= 0) {
                    continue;
                }
                List<String> slots = sanitizeSlots(type, entry.slots);
                if (slots == null) {
                    continue;
                }
                RULES.put(
                    new BuildingKey(entry.colonyId, dimension, new BlockPos(entry.x, entry.y, entry.z)),
                    new Rule(type.toString(), slots, entry.knightThreshold, entry.archerThreshold,
                        entry.druidThreshold, entry.hireTrainees)
                );
            }
        } catch (Exception exception) {
            ColoniesTrivia.LOGGER.error(
                "Failed to load troop composition rules from {}", storagePath, exception);
        }
    }

    public static void clear() {
        RULES.clear();
        storagePath = null;
    }

    private static void save() {
        if (storagePath == null) {
            return;
        }
        StoredRoot root = new StoredRoot();
        for (Map.Entry<BuildingKey, Rule> stored : RULES.entrySet()) {
            BuildingKey key = stored.getKey();
            Rule rule = stored.getValue();
            StoredEntry entry = new StoredEntry();
            entry.colonyId = key.colonyId();
            entry.dimension = key.dimension().toString();
            entry.buildingType = rule.buildingType();
            entry.x = key.pos().getX();
            entry.y = key.pos().getY();
            entry.z = key.pos().getZ();
            entry.knightThreshold = rule.knightThreshold();
            entry.archerThreshold = rule.archerThreshold();
            entry.druidThreshold = rule.druidThreshold();
            entry.hireTrainees = rule.hireTrainees();
            entry.slots = new ArrayList<>(rule.slots());
            root.entries.add(entry);
        }
        try {
            Files.createDirectories(storagePath.getParent());
            Files.writeString(storagePath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            ColoniesTrivia.LOGGER.error(
                "Failed to save troop composition rules to {}", storagePath, exception);
        }
    }

    private static boolean canManage(ServerPlayer player, IColony colony) {
        return player != null && colony.getPermissions() != null
            && colony.getPermissions().isColonyMember(player)
            && colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS);
    }

    /** Research gate shared by page requests, automatic hiring and map overview sync. */
    public static boolean researchComplete(IColony colony) {
        if (!GATING_ENABLED) {
            return true;
        }
        if (colony == null || colony.getResearchManager() == null) {
            return false;
        }
        var researchTree = colony.getResearchManager().getResearchTree();
        return researchTree != null && researchTree.isComplete(RESEARCH_ID);
    }

    private static List<String> sanitizeSlots(ResourceLocation type, List<String> slots) {
        int max = maxSlots(type);
        if (max <= 0 || slots == null || slots.size() != max) {
            return null;
        }
        List<String> allowed = allowedJobs(type);
        List<String> clean = new ArrayList<>(max);
        for (String slot : slots) {
            if (slot == null) {
                return null;
            }
            if (!AUTO.equals(slot) && !allowed.contains(slot)) {
                return null;
            }
            clean.add(slot);
        }
        return clean;
    }

    /** Handles load, conflict-preview and save requests from the troop composition page. */
    public static void handleClientMessage(
        ServerPlayer player, int colonyId, int action, List<Entry> entries
    ) {
        if (player == null || player.getServer() == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByWorld(
            colonyId, player.serverLevel());
        boolean preview = action == ACTION_PREVIEW;
        if (colony == null) {
            sendState(player, colonyId, "coloniestrivia.troop.error.invalid", preview, 0);
            return;
        }
        if (!canManage(player, colony)) {
            sendState(player, colonyId, "coloniestrivia.troop.error.permission", preview, 0);
            return;
        }
        if (!researchComplete(colony)) {
            sendState(player, colonyId, "coloniestrivia.troop.error.research", preview, 0);
            return;
        }
        if (action == ACTION_LOAD) {
            sendState(player, colonyId, "", false, 0);
            return;
        }
        if (action != ACTION_PREVIEW && action != ACTION_SAVE
            && action != ACTION_SAVE_DISMISS) {
            sendState(player, colonyId, "coloniestrivia.troop.error.invalid", false, 0);
            return;
        }
        List<Map.Entry<IBuilding, Rule>> updates = validateEntries(colony, entries);
        if (updates == null) {
            sendState(player, colonyId, "coloniestrivia.troop.error.invalid", preview, 0);
            return;
        }
        if (action == ACTION_PREVIEW) {
            int conflictCount = 0;
            for (Map.Entry<IBuilding, Rule> update : updates) {
                conflictCount += conflictingCitizens(update.getKey(), update.getValue()).size();
            }
            sendState(player, colonyId, "", true, conflictCount);
            return;
        }
        List<ICitizenData> conflicts = new ArrayList<>();
        if (action == ACTION_SAVE_DISMISS) {
            for (Map.Entry<IBuilding, Rule> update : updates) {
                conflicts.addAll(conflictingCitizens(update.getKey(), update.getValue()));
            }
        }
        ResourceLocation dimension = colony.getDimension().location();
        for (Map.Entry<IBuilding, Rule> update : updates) {
            IBuilding building = update.getKey();
            Rule rule = update.getValue();
            RULES.put(new BuildingKey(colonyId, dimension, building.getPosition()), rule);
            applyToBuilding(building, rule, player);
        }
        save();
        for (ICitizenData citizen : conflicts) {
            if (citizen != null) {
                citizen.setJob(null);
            }
        }
        sendState(player, colonyId, "", false, 0);
        broadcastColonyOverview(player, colony);
    }

    private static List<Map.Entry<IBuilding, Rule>> validateEntries(
        IColony colony, List<Entry> entries
    ) {
        if (entries == null || entries.size() > 256) {
            return null;
        }
        List<Map.Entry<IBuilding, Rule>> updates = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry == null) {
                return null;
            }
            IBuilding building = colony.getServerBuildingManager().getBuilding(entry.pos());
            if (building == null || building.getBuildingType() == null) {
                return null;
            }
            ResourceLocation type = building.getBuildingType().getRegistryName();
            List<String> slots = sanitizeSlots(type, entry.slots());
            if (slots == null) {
                return null;
            }
            updates.add(Map.entry(building, new Rule(
                type.toString(), slots, entry.knightThreshold(), entry.archerThreshold(),
                entry.druidThreshold(), entry.hireTrainees()
            )));
        }
        return updates;
    }

    /**
     * Guards which cannot remain under this rule: specific job slots keep up to their planned
     * number of matching guards first, AUTO slots keep any remaining allowed guards, and every
     * other guard conflicts. Dismissing them releases their guard job.
     */
    private static List<ICitizenData> conflictingCitizens(IBuilding building, Rule rule) {
        ResourceLocation type = ResourceLocation.tryParse(rule.buildingType());
        List<String> allowed = allowedJobs(type);
        int capacity = currentGuardCapacity(building);
        int activeSlots = Math.min(capacity, rule.slots().size());
        if (capacity <= 0 || activeSlots <= 0) {
            return List.of();
        }
        Map<String, Integer> needed = new HashMap<>();
        int autoSlots = 0;
        for (int i = 0; i < activeSlots; i++) {
            String slot = rule.slots().get(i);
            if (AUTO.equals(slot)) {
                autoSlots++;
            } else {
                needed.merge(slot, 1, Integer::sum);
            }
        }
        List<GuardMember> guards = new ArrayList<>();
        for (GuardBuildingModule module : building.getModulesByType(GuardBuildingModule.class)) {
            String job = jobKey(module);
            for (ICitizenData citizen : module.getAssignedCitizen()) {
                if (citizen != null) {
                    guards.add(new GuardMember(citizen, job));
                }
            }
        }
        Set<ICitizenData> keep = Collections.newSetFromMap(new IdentityHashMap<>());
        Map<String, Integer> keptByJob = new HashMap<>();
        List<GuardMember> leftovers = new ArrayList<>();
        for (GuardMember guard : guards) {
            int wanted = needed.getOrDefault(guard.job(), 0);
            if (allowed.contains(guard.job())
                && keptByJob.getOrDefault(guard.job(), 0) < wanted) {
                keep.add(guard.citizen());
                keptByJob.merge(guard.job(), 1, Integer::sum);
            } else {
                leftovers.add(guard);
            }
        }
        int autoRemaining = autoSlots;
        for (GuardMember guard : leftovers) {
            if (autoRemaining > 0 && allowed.contains(guard.job())) {
                keep.add(guard.citizen());
                autoRemaining--;
            }
        }
        List<ICitizenData> conflicts = new ArrayList<>();
        for (GuardMember guard : guards) {
            if (!keep.contains(guard.citizen())) {
                conflicts.add(guard.citizen());
            }
        }
        return conflicts;
    }

    private record GuardMember(ICitizenData citizen, String job) {
    }

    private static List<Entry> entriesForColony(IColony colony) {
        List<Entry> entries = new ArrayList<>();
        if (colony == null || !researchComplete(colony)) {
            return entries;
        }
        ResourceLocation dimension = colony.getDimension().location();
        for (Map.Entry<BuildingKey, Rule> stored : RULES.entrySet()) {
            BuildingKey key = stored.getKey();
            if (key.colonyId() != colony.getID() || !key.dimension().equals(dimension)) {
                continue;
            }
            IBuilding building = colony.getServerBuildingManager().getBuilding(key.pos());
            if (building == null) {
                continue;
            }
            Rule rule = stored.getValue();
            boolean hireTrainees = readHireTrainees(building).orElse(rule.hireTrainees());
            entries.add(new Entry(key.pos(), rule.slots(), rule.knightThreshold(),
                rule.archerThreshold(), rule.druidThreshold(), hireTrainees));
        }
        return entries;
    }

    private static void sendState(
        ServerPlayer player, int colonyId, String error, boolean preview, int conflictCount
    ) {
        IColony colony = IColonyManager.getInstance().getColonyByWorld(
            colonyId, player.serverLevel());
        List<Entry> entries = entriesForColony(colony);
        new RemoteTroopCompositionStateMessage(
            colonyId, error == null ? "" : error, conflictCount, preview, false, entries)
            .sendToPlayer(player);
    }

    private record ColonyDimension(int colonyId, ResourceLocation dimension) {
    }

    /** Sends the saved rules of every colony that has any to a joining player's map cache. */
    public static void syncOverview(ServerPlayer player) {
        if (player == null || player.getServer() == null) {
            return;
        }
        Set<ColonyDimension> colonies = new LinkedHashSet<>();
        for (BuildingKey key : RULES.keySet()) {
            colonies.add(new ColonyDimension(key.colonyId(), key.dimension()));
        }
        for (ColonyDimension target : colonies) {
            IColony colony = IColonyManager.getInstance().getColonyByDimension(
                target.colonyId(), ResourceKey.create(Registries.DIMENSION, target.dimension()));
            if (colony == null) {
                continue;
            }
            new RemoteTroopCompositionStateMessage(colony.getID(), "", 0, false, true,
                entriesForColony(colony)).sendToPlayer(player);
        }
    }

    /** Refreshes the map cache of the other online players after a composition save. */
    private static void broadcastColonyOverview(ServerPlayer requester, IColony colony) {
        if (requester == null || requester.getServer() == null || colony == null) {
            return;
        }
        List<Entry> entries = entriesForColony(colony);
        for (ServerPlayer target : requester.getServer().getPlayerList().getPlayers()) {
            if (target == requester) {
                continue;
            }
            new RemoteTroopCompositionStateMessage(colony.getID(), "", 0, false, true, entries)
                .sendToPlayer(target);
        }
    }

    private static void applyToBuilding(IBuilding building, Rule rule, ServerPlayer player) {
        for (GuardBuildingModule module : building.getModulesByType(GuardBuildingModule.class)) {
            module.setHiringMode(HiringMode.AUTO);
            module.markDirty();
        }
        for (SettingsModule settings : building.getModulesByType(SettingsModule.class)) {
            BoolSetting setting = settings.getSetting(AbstractBuildingGuards.HIRE_TRAINEE);
            if (setting != null && setting.getValue() != rule.hireTrainees()) {
                setting.trigger();
                settings.markDirty();
            }
        }
        building.markDirty();
    }

    private static Optional<Boolean> readHireTrainees(IBuilding building) {
        for (SettingsModule settings : building.getModulesByType(SettingsModule.class)) {
            BoolSetting setting = settings.getSetting(AbstractBuildingGuards.HIRE_TRAINEE);
            if (setting != null) {
                return Optional.of(setting.getValue());
            }
        }
        return Optional.empty();
    }

    private static boolean researchUnlocked(GuardBuildingModule module, IColony colony) {
        ResourceLocation requirement =
            ((WorkerBuildingModuleAccessor) (Object) module).coloniestrivia$researchRequirement();
        return requirement == null
            || colony.getResearchManager().getResearchEffects()
                .getEffectStrength(requirement) > 0.0D;
    }

    private static int currentGuardCapacity(IBuilding building) {
        int capacity = 0;
        for (GuardBuildingModule module : building.getModulesByType(GuardBuildingModule.class)) {
            capacity = Math.max(capacity, module.getModuleMax());
        }
        return capacity;
    }

    private static String jobKey(GuardBuildingModule module) {
        return module.getJobEntry() == null ? ""
            : module.getJobEntry().getKey().toString();
    }

    public static boolean beforeGuardModuleTick(GuardBuildingModule module, IColony colony) {
        if (module == null || colony == null || !researchComplete(colony)) {
            return false;
        }
        IBuilding building = module.getBuilding();
        if (building == null || building.getBuildingType() == null) {
            return false;
        }
        ResourceLocation type = building.getBuildingType().getRegistryName();
        Rule rule = RULES.get(new BuildingKey(
            colony.getID(), colony.getDimension().location(), building.getPosition()));
        if (rule == null || !rule.buildingType().equals(type.toString())) {
            return false;
        }
        int capacity = currentGuardCapacity(building);
        if (capacity <= 0) {
            return false;
        }
        Map<String, Integer> current = new HashMap<>();
        int total = 0;
        for (GuardBuildingModule guard : building.getModulesByType(GuardBuildingModule.class)) {
            int count = guard.getAssignedCitizen().size();
            current.merge(jobKey(guard), count, Integer::sum);
            total += count;
        }
        int vacancies = capacity - total;
        if (vacancies <= 0) {
            return false;
        }
        int activeSlots = Math.min(capacity, rule.slots().size());
        Map<String, Integer> targets = new HashMap<>();
        for (int i = 0; i < activeSlots; i++) {
            String slot = rule.slots().get(i);
            if (!AUTO.equals(slot)) {
                targets.merge(slot, 1, Integer::sum);
            }
        }
        int totalDeficit = 0;
        for (Map.Entry<String, Integer> target : targets.entrySet()) {
            totalDeficit += Math.max(0,
                target.getValue() - current.getOrDefault(target.getKey(), 0));
        }
        String job = jobKey(module);
        int deficit = Math.max(0,
            targets.getOrDefault(job, 0) - current.getOrDefault(job, 0));
        if (deficit > 0) {
            if (researchUnlocked(module, colony)) {
                boolean allowTrainees = readHireTrainees(building).orElse(rule.hireTrainees());
                ICitizenData candidate = bestCandidate(
                    colony, groupForJob(job), thresholdFor(rule, groupForJob(job)), allowTrainees);
                if (candidate != null) {
                    candidate.setJob(null);
                    module.assignCitizen(candidate);
                }
            }
            return true;
        }
        // A vacancy not reserved for a specific target belongs to an AUTO slot. Let the native
        // guard auto-hire run for this module; otherwise block it so it cannot take a reserved spot.
        return vacancies <= totalDeficit;
    }

    private static ICitizenData bestCandidate(
        IColony colony, String group, int threshold, boolean allowTrainees
    ) {
        Skill skill = skillForGroup(group);
        if (skill == null) {
            return null;
        }
        ICitizenData best = null;
        int bestSkill = -1;
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (citizen == null || citizen.isChild()) {
                continue;
            }
            int level = citizen.getCitizenSkillHandler().getLevel(skill);
            if (level < threshold) {
                continue;
            }
            if (!isEligibleCandidate(citizen, group, allowTrainees)) {
                continue;
            }
            if (level > bestSkill) {
                best = citizen;
                bestSkill = level;
            }
        }
        return best;
    }

    private static boolean isEligibleCandidate(
        ICitizenData citizen, String targetGroup, boolean allowTrainees
    ) {
        if (citizen.isChild()) {
            return false;
        }
        IJob<?> job = citizen.getJob();
        String jobKey = job == null || job.getJobRegistryEntry() == null ? ""
            : job.getJobRegistryEntry().getKey().toString();
        if (citizen.getWorkBuilding() == null) {
            return true;
        }
        if (ModJobs.STUDENT_ID.toString().equals(jobKey)) {
            return true;
        }
        if (!allowTrainees) {
            return false;
        }
        if (ModJobs.KNIGHT_TRAINING_ID.toString().equals(jobKey)) {
            return GROUP_KNIGHT.equals(targetGroup);
        }
        if (ModJobs.ARCHER_TRAINING_ID.toString().equals(jobKey)) {
            return GROUP_ARCHER.equals(targetGroup);
        }
        return false;
    }
}
