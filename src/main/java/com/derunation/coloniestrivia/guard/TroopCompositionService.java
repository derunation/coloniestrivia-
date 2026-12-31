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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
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
    /** The page is usable even without completing the research; the node exists for future gating. */
    public static final boolean GATING_ENABLED = false;

    public static final String AUTO = "AUTO";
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

    /** Handles an initial state request or a save from the troop composition page. */
    public static void handleClientMessage(
        ServerPlayer player, int colonyId, boolean save, List<Entry> entries
    ) {
        if (player == null || player.getServer() == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByWorld(
            colonyId, player.serverLevel());
        if (colony == null) {
            sendState(player, colonyId, "coloniestrivia.troop.error.invalid");
            return;
        }
        if (!canManage(player, colony)) {
            sendState(player, colonyId, "coloniestrivia.troop.error.permission");
            return;
        }
        if (save) {
            if (entries == null || entries.size() > 256) {
                sendState(player, colonyId, "coloniestrivia.troop.error.invalid");
                return;
            }
            ResourceLocation dimension = colony.getDimension().location();
            List<Map.Entry<IBuilding, Rule>> updates = new ArrayList<>();
            for (Entry entry : entries) {
                if (entry == null) {
                    sendState(player, colonyId, "coloniestrivia.troop.error.invalid");
                    return;
                }
                IBuilding building = colony.getServerBuildingManager().getBuilding(entry.pos());
                if (building == null || building.getBuildingType() == null) {
                    sendState(player, colonyId, "coloniestrivia.troop.error.invalid");
                    return;
                }
                ResourceLocation type = building.getBuildingType().getRegistryName();
                List<String> slots = sanitizeSlots(type, entry.slots());
                if (slots == null) {
                    sendState(player, colonyId, "coloniestrivia.troop.error.invalid");
                    return;
                }
                updates.add(Map.entry(building, new Rule(
                    type.toString(), slots, entry.knightThreshold(), entry.archerThreshold(),
                    entry.druidThreshold(), entry.hireTrainees()
                )));
            }
            for (Map.Entry<IBuilding, Rule> update : updates) {
                IBuilding building = update.getKey();
                Rule rule = update.getValue();
                RULES.put(
                    new BuildingKey(colonyId, dimension, building.getPosition()), rule);
                applyToBuilding(building, rule, player);
            }
            save();
        }
        sendState(player, colonyId, "");
    }

    private static void sendState(ServerPlayer player, int colonyId, String error) {
        IColony colony = IColonyManager.getInstance().getColonyByWorld(
            colonyId, player.serverLevel());
        List<Entry> entries = new ArrayList<>();
        if (colony != null) {
            ResourceLocation dimension = colony.getDimension().location();
            for (Map.Entry<BuildingKey, Rule> stored : RULES.entrySet()) {
                BuildingKey key = stored.getKey();
                if (key.colonyId() != colonyId || !key.dimension().equals(dimension)) {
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
        }
        new RemoteTroopCompositionStateMessage(
            colonyId, error == null ? "" : error, entries).sendToPlayer(player);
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
        if (module == null || colony == null) {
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
