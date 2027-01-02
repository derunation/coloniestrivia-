package com.derunation.coloniestrivia.logistics;

import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.derunation.coloniestrivia.logistics.LogisticsRules.Entry;
import com.derunation.coloniestrivia.logistics.LogisticsRules.SlotRule;
import com.derunation.coloniestrivia.mixin.GuardWorkerAccessor;
import com.derunation.coloniestrivia.network.RemoteLogisticsStateMessage;
import com.google.common.collect.ImmutableList;
import com.google.common.reflect.TypeToken;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.request.RequestState;
import com.minecolonies.api.colony.requestsystem.requestable.Stack;
import com.minecolonies.api.colony.requestsystem.requestable.Tool;
import com.minecolonies.api.compatibility.Compatibility;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.equipment.ModEquipmentTypes;
import com.minecolonies.api.equipment.registry.EquipmentTypeEntry;
import com.minecolonies.api.research.util.ResearchConstants;
import com.minecolonies.api.util.InventoryUtils;
import com.minecolonies.api.util.ItemStackUtils;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIFight;
import com.minecolonies.core.util.citizenutils.CitizenItemUtils;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Server-side storage and guard-AI application of the logistics equipment rules. Everything here
 * is common-side safe; only the actual AI mixins use it on the logical server.
 */
public final class LogisticsService {
    public record Rule(String mode, String item) {
        public Rule {
            mode = mode == null ? LogisticsRules.AUTO : mode;
            item = item == null ? "" : item;
        }
    }

    private record Snapshot(long tick, Map<String, Rule> rules) {
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ResourceLocation ART_OF_WAR_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/art_of_war");
    private static final ResourceLocation STANDARDIZED_ARMOR_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/standardized_armor");
    private static final ResourceLocation FIELD_MEDIC_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/field_medic");
    private static final Map<String, Map<String, Rule>> CONFIG = new ConcurrentHashMap<>();
    private static final Map<Object, Snapshot> CACHE =
        Collections.synchronizedMap(new WeakHashMap<>());
    private static Path storagePath;

    private static final class StoredRule {
        String slot;
        String mode;
        String item;
    }

    private static final class StoredEntry {
        int colonyId;
        String buildingType;
        String job;
        List<StoredRule> rules;
    }

    private static final class StoredRoot {
        List<StoredEntry> entries;
    }

    private LogisticsService() {
    }

    private static String key(int colonyId, String buildingType, String job) {
        return colonyId + "|" + buildingType + "|" + job;
    }

    public static void load(MinecraftServer server) {
        CONFIG.clear();
        CACHE.clear();
        if (server == null) {
            storagePath = null;
            return;
        }
        storagePath = server.getWorldPath(LevelResource.ROOT).resolve("coloniestrivia-logistics.json");
        if (!Files.isRegularFile(storagePath)) {
            return;
        }
        try {
            String json = Files.readString(storagePath, StandardCharsets.UTF_8);
            StoredRoot root = GSON.fromJson(json, StoredRoot.class);
            if (root == null || root.entries == null) {
                return;
            }
            for (StoredEntry entry : root.entries) {
                if (entry == null || !LogisticsRules.isKnownBuildingType(entry.buildingType)
                    || !LogisticsRules.isKnownJob(entry.buildingType, entry.job)
                    || entry.rules == null) {
                    continue;
                }
                Map<String, Rule> rules = new HashMap<>();
                for (StoredRule stored : entry.rules) {
                    if (stored == null || !LogisticsRules.isKnownSlot(stored.slot)
                        || !LogisticsRules.isKnownMode(stored.mode)
                        || LogisticsRules.AUTO.equals(stored.mode)) {
                        continue;
                    }
                    if (LogisticsRules.EXACT.equals(stored.mode)
                        && !validStoredItem(stored.slot, stored.item)) {
                        continue;
                    }
                    rules.put(stored.slot, new Rule(stored.mode,
                        LogisticsRules.EXACT.equals(stored.mode) ? stored.item : ""));
                }
                if (!rules.isEmpty()) {
                    CONFIG.put(key(entry.colonyId, entry.buildingType, entry.job), rules);
                }
            }
        } catch (Exception exception) {
            com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.error(
                "Failed to load logistics equipment rules from {}", storagePath, exception);
        }
    }

    public static void clear() {
        CONFIG.clear();
        CACHE.clear();
        storagePath = null;
    }

    private static void save() {
        if (storagePath == null) {
            return;
        }
        StoredRoot root = new StoredRoot();
        root.entries = new ArrayList<>();
        for (Map.Entry<String, Map<String, Rule>> entry : CONFIG.entrySet()) {
            String[] parts = entry.getKey().split("\\|", 3);
            if (parts.length != 3) {
                continue;
            }
            StoredEntry stored = new StoredEntry();
            try {
                stored.colonyId = Integer.parseInt(parts[0]);
            } catch (NumberFormatException ignored) {
                continue;
            }
            stored.buildingType = parts[1];
            stored.job = parts[2];
            stored.rules = new ArrayList<>();
            for (Map.Entry<String, Rule> rule : entry.getValue().entrySet()) {
                StoredRule storedRule = new StoredRule();
                storedRule.slot = rule.getKey();
                storedRule.mode = rule.getValue().mode();
                storedRule.item = rule.getValue().item();
                stored.rules.add(storedRule);
            }
            root.entries.add(stored);
        }
        try {
            Files.createDirectories(storagePath.getParent());
            Files.writeString(storagePath, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.error(
                "Failed to save logistics equipment rules to {}", storagePath, exception);
        }
    }

    /** Handles a client state request or a save of one building-type/job rule set. */
    public static void handleClientMessage(
        ServerPlayer player, int colonyId, boolean save, String buildingType, String job,
        List<SlotRule> rules
    ) {
        if (player == null || player.getServer() == null) {
            return;
        }
        IColony colony = IColonyManager.getInstance().getColonyByWorld(colonyId, player.serverLevel());
        if (colony == null || !canManage(player, colony)) {
            sendState(player, colonyId, "coloniestrivia.logistics.error.permission");
            return;
        }
        var researchTree = colony.getResearchManager() == null ? null
            : colony.getResearchManager().getResearchTree();
        if (researchTree == null || !researchTree.isComplete(ART_OF_WAR_RESEARCH)
            || !researchTree.isComplete(STANDARDIZED_ARMOR_RESEARCH)) {
            sendState(player, colonyId, "coloniestrivia.logistics.error.research");
            return;
        }
        if (save) {
            if (!LogisticsRules.isKnownBuildingType(buildingType)
                || !LogisticsRules.isKnownJob(buildingType, job)) {
                sendState(player, colonyId, "coloniestrivia.logistics.error.invalid");
                return;
            }
            String key = key(colonyId, buildingType, job);
            Map<String, Rule> old = CONFIG.getOrDefault(key, Map.of());
            Map<String, Rule> normalized = normalize(job, rules);
            Rule consumable = normalized.get(LogisticsRules.CONSUMABLE);
            if (!researchComplete(colony, FIELD_MEDIC_RESEARCH)
                && consumable != null && LogisticsRules.EXACT.equals(consumable.mode())) {
                sendState(player, colonyId, "coloniestrivia.logistics.error.field_medic");
                return;
            }
            if (normalized.isEmpty()) {
                CONFIG.remove(key);
            } else {
                CONFIG.put(key, normalized);
            }
            CACHE.clear();
            save();
            cancelAffectedRequests(colony, buildingType, job, old, normalized);
            com.derunation.coloniestrivia.ColoniesTrivia.LOGGER.info(
                "Logistics rules saved for colony {} {} {} ({} slot rules)",
                colonyId, buildingType, job, normalized.size());
        }
        sendState(player, colonyId, "");
    }

    private static boolean canManage(Player player, IColony colony) {
        return colony.getPermissions() != null
            && colony.getPermissions().isColonyMember(player)
            && colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS);
    }

    private static boolean researchComplete(IColony colony, ResourceLocation research) {
        if (colony == null || colony.getResearchManager() == null
            || colony.getResearchManager().getResearchTree() == null) {
            return false;
        }
        return colony.getResearchManager().getResearchTree().isComplete(research);
    }

    private static Map<String, Rule> normalize(String job, List<SlotRule> rules) {
        Map<String, Rule> result = new HashMap<>();
        if (rules == null) {
            return result;
        }
        for (SlotRule rule : rules) {
            if (rule == null || !LogisticsRules.isKnownSlot(rule.slot())
                || !LogisticsRules.slotsFor(job).contains(rule.slot())) {
                continue;
            }
            if (LogisticsRules.AUTO.equals(rule.mode())) {
                continue;
            }
            if (LogisticsRules.NONE.equals(rule.mode())) {
                result.put(rule.slot(), new Rule(LogisticsRules.NONE, ""));
            } else if (LogisticsRules.EXACT.equals(rule.mode())) {
                boolean valid = LogisticsRules.CONSUMABLE.equals(rule.slot())
                    ? Consumables.isValid(rule.item()) : itemFromId(rule.item()) != null;
                if (valid) {
                    result.put(rule.slot(), new Rule(LogisticsRules.EXACT, rule.item()));
                }
            }
        }
        return result;
    }

    private static boolean validStoredItem(String slot, String item) {
        return LogisticsRules.CONSUMABLE.equals(slot)
            ? Consumables.isValid(item) : itemFromId(item) != null;
    }

    private static void sendState(ServerPlayer player, int colonyId, String error) {
        IColony colony = IColonyManager.getInstance().getColonyByWorld(colonyId, player.serverLevel());
        boolean fieldMedic = researchComplete(colony, FIELD_MEDIC_RESEARCH);
        List<Entry> entries = new ArrayList<>();
        String prefix = colonyId + "|";
        for (Map.Entry<String, Map<String, Rule>> entry : CONFIG.entrySet()) {
            if (!entry.getKey().startsWith(prefix)) {
                continue;
            }
            String[] parts = entry.getKey().split("\\|", 3);
            if (parts.length != 3) {
                continue;
            }
            List<SlotRule> rules = new ArrayList<>();
            for (Map.Entry<String, Rule> rule : entry.getValue().entrySet()) {
                if (!fieldMedic && LogisticsRules.CONSUMABLE.equals(rule.getKey())) {
                    continue;
                }
                rules.add(new SlotRule(rule.getKey(), rule.getValue().mode(), rule.getValue().item()));
            }
            if (rules.isEmpty()) {
                continue;
            }
            entries.add(new Entry(parts[1], parts[2], rules));
        }
        new RemoteLogisticsStateMessage(colonyId, error == null ? "" : error, entries)
            .sendToPlayer(player);
    }

    private static void cancelAffectedRequests(
        IColony colony, String buildingType, String job, Map<String, Rule> oldRules,
        Map<String, Rule> newRules
    ) {
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (citizen == null || citizen.getJob() == null
                || citizen.getJob().getJobRegistryEntry() == null) {
                continue;
            }
            String citizenJob = citizen.getJob().getJobRegistryEntry().getKey().toString();
            IBuilding work = citizen.getWorkBuilding();
            if (!job.equals(citizenJob) || work == null || work.getBuildingType() == null
                || !buildingType.equals(work.getBuildingType().getRegistryName().toString())) {
                continue;
            }
            List<IRequest<?>> requests = new ArrayList<>(work.getOpenRequests(citizen.getId()));
            for (IRequest<?> request : requests) {
                Object requestable = request.getRequest();
                boolean cancel = false;
                if (requestable instanceof Tool tool) {
                    String slot = slotForEquipment(tool.getEquipmentType());
                    cancel = slot != null
                        && (overridden(oldRules, slot) || overridden(newRules, slot));
                } else if (requestable instanceof Stack stackRequest
                    && !stackRequest.getStack().isEmpty()) {
                    String itemId = BuiltInRegistries.ITEM.getKey(
                        stackRequest.getStack().getItem()).toString();
                    cancel = exactItem(oldRules, itemId) || exactItem(newRules, itemId);
                }
                if (cancel) {
                    colony.getRequestManager()
                        .updateRequestState(request.getId(), RequestState.CANCELLED);
                }
            }
        }
    }

    private static boolean overridden(Map<String, Rule> rules, String slot) {
        Rule rule = rules == null ? null : rules.get(slot);
        return rule != null && !LogisticsRules.AUTO.equals(rule.mode());
    }

    private static boolean exactItem(Map<String, Rule> rules, String itemId) {
        if (rules == null) {
            return false;
        }
        for (Rule rule : rules.values()) {
            if (rule != null && LogisticsRules.EXACT.equals(rule.mode())) {
                String configuredItem = Consumables.itemId(rule.item());
                if (itemId.equals(rule.item()) || itemId.equals(configuredItem)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Item itemFromId(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null) {
            return null;
        }
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(location);
        return item.orElse(null);
    }

    public static String slotForEquipment(EquipmentTypeEntry type) {
        if (type == null) {
            return null;
        }
        if (type == ModEquipmentTypes.helmet.get()) {
            return LogisticsRules.HEAD;
        }
        if (type == ModEquipmentTypes.chestplate.get()) {
            return LogisticsRules.CHEST;
        }
        if (type == ModEquipmentTypes.leggings.get()) {
            return LogisticsRules.LEGS;
        }
        if (type == ModEquipmentTypes.boots.get()) {
            return LogisticsRules.FEET;
        }
        if (type == ModEquipmentTypes.shield.get()) {
            return LogisticsRules.OFFHAND;
        }
        if (type == ModEquipmentTypes.sword.get() || type == ModEquipmentTypes.axe.get()
            || type == ModEquipmentTypes.bow.get() || type == ModEquipmentTypes.crossbow.get()
            || type == ModEquipmentTypes.spear.get() || type == CavalryEquipmentTypes.get()) {
            return LogisticsRules.MAINHAND;
        }
        return null;
    }

    /** The effective rules for this guard; invalid EXACT rules fall back to AUTO. */
    public static Map<String, Rule> effectiveRules(AbstractEntityAIFight<?, ?> ai) {
        AbstractEntityCitizen worker = workerOf(ai);
        if (worker == null) {
            return Map.of();
        }
        long tick = worker.level() == null ? 0L : worker.level().getGameTime();
        Snapshot snapshot = CACHE.get(ai);
        if (snapshot != null && tick - snapshot.tick() >= 0L && tick - snapshot.tick() < 20L) {
            return snapshot.rules();
        }
        Map<String, Rule> rules = computeEffectiveRules(ai, worker);
        CACHE.put(ai, new Snapshot(tick, rules));
        return rules;
    }

    /**
     * The exact consumable rule configured for this guard's colony/building type/job, or null
     * when no consumable is configured (or the research is not complete).
     */
    public static String consumableRule(AbstractEntityCitizen worker) {
        if (worker == null) {
            return null;
        }
        ICitizenData data = worker.getCitizenData();
        if (data == null || data.getColony() == null || data.getJob() == null
            || data.getJob().getJobRegistryEntry() == null || data.getWorkBuilding() == null
            || data.getWorkBuilding().getBuildingType() == null) {
            return null;
        }
        var researchManager = data.getColony().getResearchManager();
        var researchTree = researchManager == null ? null : researchManager.getResearchTree();
        if (researchTree == null || !researchTree.isComplete(ART_OF_WAR_RESEARCH)
            || !researchTree.isComplete(STANDARDIZED_ARMOR_RESEARCH)
            || !researchTree.isComplete(FIELD_MEDIC_RESEARCH)) {
            return null;
        }
        String buildingType = data.getWorkBuilding().getBuildingType().getRegistryName().toString();
        String job = data.getJob().getJobRegistryEntry().getKey().toString();
        if (!LogisticsRules.isKnownBuildingType(buildingType)
            || !LogisticsRules.isKnownJob(buildingType, job)) {
            return null;
        }
        Map<String, Rule> configured = CONFIG.get(key(
            data.getColony().getID(), buildingType, job));
        Rule rule = configured == null ? null : configured.get(LogisticsRules.CONSUMABLE);
        if (rule == null || !LogisticsRules.EXACT.equals(rule.mode())
            || !Consumables.isValid(rule.item())) {
            return null;
        }
        return rule.item();
    }

    private static Map<String, Rule> computeEffectiveRules(
        AbstractEntityAIFight<?, ?> ai, AbstractEntityCitizen worker
    ) {
        ICitizenData data = worker.getCitizenData();
        if (data == null || data.getColony() == null || data.getJob() == null
            || data.getJob().getJobRegistryEntry() == null
            || !(data.getWorkBuilding() instanceof AbstractBuildingGuards building)) {
            return Map.of();
        }
        var researchManager = data.getColony().getResearchManager();
        var researchTree = researchManager == null ? null : researchManager.getResearchTree();
        if (researchTree == null || !researchTree.isComplete(ART_OF_WAR_RESEARCH)
            || !researchTree.isComplete(STANDARDIZED_ARMOR_RESEARCH)) {
            return Map.of();
        }
        boolean fieldMedic = researchTree.isComplete(FIELD_MEDIC_RESEARCH);
        String buildingType = building.getBuildingType() == null ? ""
            : building.getBuildingType().getRegistryName().toString();
        String job = data.getJob().getJobRegistryEntry().getKey().toString();
        Map<String, Rule> configured = CONFIG.get(key(data.getColony().getID(), buildingType, job));
        if (configured == null || configured.isEmpty()) {
            return Map.of();
        }
        Map<String, Rule> result = new HashMap<>();
        for (Map.Entry<String, Rule> entry : configured.entrySet()) {
            String slot = entry.getKey();
            Rule rule = entry.getValue();
            if (!LogisticsRules.slotsFor(job).contains(slot)) {
                continue;
            }
            if (LogisticsRules.NONE.equals(rule.mode())) {
                result.put(slot, rule);
            } else if (LogisticsRules.EXACT.equals(rule.mode())) {
                boolean valid = LogisticsRules.CONSUMABLE.equals(slot)
                    ? fieldMedic && Consumables.isValid(rule.item())
                    : validExact(worker, building, job, slot, rule.item());
                if (valid) {
                    result.put(slot, rule);
                }
            }
        }
        return result;
    }

    private static AbstractEntityCitizen workerOf(AbstractEntityAIFight<?, ?> ai) {
        if (ai == null) {
            return null;
        }
        try {
            return ((GuardWorkerAccessor) ai).coloniestrivia$getWorker();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static boolean validExact(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, String job, String slot,
        String itemId
    ) {
        Item item = itemFromId(itemId);
        if (item == null) {
            return false;
        }
        ItemStack stack = new ItemStack(item);
        if (LogisticsRules.MAINHAND.equals(slot)) {
            return allowedMainhandForJob(job, stack)
                && equipmentLevelForJob(job, stack) <= building.getMaxEquipmentLevel();
        }
        if (LogisticsRules.OFFHAND.equals(slot)) {
            if (!LogisticsRules.JOB_KNIGHT.equals(job)
                && !LogisticsRules.JOB_CAVALRY.equals(job)) {
                return false;
            }
            return shieldUnlocked(worker) && stack.getItem() instanceof ShieldItem;
        }
        EquipmentSlot equipmentSlot = equipmentSlot(slot);
        if (equipmentSlot == null) {
            return false;
        }
        if (!(item instanceof ArmorItem armor) || armor.getEquipmentSlot() != equipmentSlot) {
            return false;
        }
        return ItemStackUtils.getArmorLevel(stack)
            <= armorUpperBound(building.getBuildingLevelEquivalent());
    }

    private static boolean shieldUnlocked(AbstractEntityCitizen worker) {
        return worker.getCitizenColonyHandler() != null
            && worker.getCitizenColonyHandler().getColonyOrRegister() != null
            && worker.getCitizenColonyHandler().getColonyOrRegister()
                .getResearchManager().getResearchEffects()
                .getEffectStrength(ResearchConstants.SHIELD_USAGE) > 0.0;
    }

    private static int armorUpperBound(int buildingLevelEquivalent) {
        return switch (buildingLevelEquivalent) {
            case 1 -> 1;
            case 2 -> 2;
            case 3 -> 3;
            case 4 -> 4;
            default -> Integer.MAX_VALUE;
        };
    }

    private static EquipmentSlot equipmentSlot(String slot) {
        return switch (slot) {
            case LogisticsRules.HEAD -> EquipmentSlot.HEAD;
            case LogisticsRules.CHEST -> EquipmentSlot.CHEST;
            case LogisticsRules.LEGS -> EquipmentSlot.LEGS;
            case LogisticsRules.FEET -> EquipmentSlot.FEET;
            default -> null;
        };
    }

    /** True when the guard's request for this equipment type must be left to logistics. */
    public static boolean suppressesRequest(
        AbstractEntityAIFight<?, ?> ai, EquipmentTypeEntry toolType
    ) {
        String slot = slotForEquipment(toolType);
        return slot != null && effectiveRules(ai).containsKey(slot);
    }

    /** The exact main-hand item for this guard, or null when AUTO / no rule. */
    public static Item exactMainhand(AbstractEntityAIFight<?, ?> ai) {
        Rule rule = effectiveRules(ai).get(LogisticsRules.MAINHAND);
        return rule != null && LogisticsRules.EXACT.equals(rule.mode())
            ? itemFromId(rule.item()) : null;
    }

    /** Applies all EXACT rules after vanilla guard equipment handling; NONE only suppresses requests. */
    public static void applyToGuard(AbstractEntityAIFight<?, ?> ai) {
        Map<String, Rule> rules = effectiveRules(ai);
        if (rules.isEmpty()) {
            return;
        }
        AbstractEntityCitizen worker = workerOf(ai);
        if (worker == null || worker.getCitizenData() == null
            || !(worker.getCitizenData().getWorkBuilding() instanceof AbstractBuildingGuards building)) {
            return;
        }
        boolean nearBuilding = worker.blockPosition().distSqr(building.getID()) <= 50.0;
        for (Map.Entry<String, Rule> entry : rules.entrySet()) {
            if (!LogisticsRules.EXACT.equals(entry.getValue().mode())) {
                continue;
            }
            Item item = itemFromId(entry.getValue().item());
            if (item == null) {
                continue;
            }
            switch (entry.getKey()) {
                case LogisticsRules.HEAD -> applyArmor(worker, building, nearBuilding,
                    EquipmentSlot.HEAD, item);
                case LogisticsRules.CHEST -> applyArmor(worker, building, nearBuilding,
                    EquipmentSlot.CHEST, item);
                case LogisticsRules.LEGS -> applyArmor(worker, building, nearBuilding,
                    EquipmentSlot.LEGS, item);
                case LogisticsRules.FEET -> applyArmor(worker, building, nearBuilding,
                    EquipmentSlot.FEET, item);
                case LogisticsRules.MAINHAND -> applyMainhand(worker, building, nearBuilding, item);
                case LogisticsRules.OFFHAND -> applyOffhand(worker, building, nearBuilding, item);
                default -> {
                }
            }
        }
    }

    private static void applyArmor(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, boolean nearBuilding,
        EquipmentSlot slot, Item item
    ) {
        var inventory = worker.getInventoryCitizen();
        if (inventory.getArmorInSlot(slot).getItem() == item) {
            return;
        }
        int inventorySlot = findItemSlot(worker, item);
        if (inventorySlot < 0 && nearBuilding) {
            pullFromBuilding(building, worker, item);
            inventorySlot = findItemSlot(worker, item);
        }
        if (inventorySlot < 0) {
            requestExact(worker, building, item, false);
            return;
        }
        if (!inventory.getArmorInSlot(slot).isEmpty()) {
            inventory.moveArmorToInventory(slot);
        }
        inventorySlot = findItemSlot(worker, item);
        if (inventorySlot >= 0) {
            inventory.transferArmorToSlot(slot, inventorySlot);
        }
    }

    private static void applyMainhand(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, boolean nearBuilding,
        Item item
    ) {
        if (worker.getItemBySlot(EquipmentSlot.MAINHAND).getItem() == item) {
            return;
        }
        int inventorySlot = findItemSlot(worker, item);
        if (inventorySlot < 0 && nearBuilding) {
            pullFromBuilding(building, worker, item);
            inventorySlot = findItemSlot(worker, item);
        }
        if (inventorySlot >= 0) {
            CitizenItemUtils.setHeldItem(worker, InteractionHand.MAIN_HAND, inventorySlot);
            return;
        }
        requestExact(worker, building, item, true);
    }

    private static void applyOffhand(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, boolean nearBuilding,
        Item item
    ) {
        if (worker.getItemBySlot(EquipmentSlot.OFFHAND).getItem() == item) {
            return;
        }
        int inventorySlot = findItemSlot(worker, item);
        if (inventorySlot < 0 && nearBuilding) {
            pullFromBuilding(building, worker, item);
            inventorySlot = findItemSlot(worker, item);
        }
        if (inventorySlot >= 0) {
            CitizenItemUtils.setHeldItem(worker, InteractionHand.OFF_HAND, inventorySlot);
            return;
        }
        requestExact(worker, building, item, false);
    }

    private static int findItemSlot(AbstractEntityCitizen worker, Item item) {
        return InventoryUtils.findFirstSlotInItemHandlerNotEmptyWith(
            worker.getInventoryCitizen(), stack -> stack.getItem() == item);
    }

    private static void pullFromBuilding(
        AbstractBuildingGuards building, AbstractEntityCitizen worker, Item item
    ) {
        Map<IItemHandler, List<Integer>> found = InventoryUtils.findAllSlotsInProviderWith(
            building, stack -> !stack.isEmpty() && stack.getItem() == item);
        for (Map.Entry<IItemHandler, List<Integer>> entry : found.entrySet()) {
            for (Integer slot : entry.getValue()) {
                if (InventoryUtils.transferItemStackIntoNextFreeSlotInItemHandler(
                    entry.getKey(), slot, worker.getInventoryCitizen())) {
                    return;
                }
            }
        }
    }

    private static void requestExact(
        AbstractEntityCitizen worker, AbstractBuildingGuards building, Item item, boolean sync
    ) {
        ICitizenData citizen = worker.getCitizenData();
        if (citizen == null) {
            return;
        }
        ImmutableList<IRequest<? extends Stack>> open = building.getOpenRequestsOfTypeFiltered(
            citizen, TypeToken.of(Stack.class),
            request -> request.getRequest().getStack().getItem() == item);
        ImmutableList<IRequest<? extends Stack>> completed =
            building.getCompletedRequestsOfTypeFiltered(
                citizen, TypeToken.of(Stack.class),
                request -> request.getRequest().getStack().getItem() == item);
        if (open.isEmpty() && completed.isEmpty()) {
            Stack request = new Stack(new ItemStack(item), false, false, ItemStackUtils.EMPTY, 1, 1);
            // Weapons use the same synchronous channel as vanilla tool requests so the guard
            // picks them up; armor/shields stay asynchronous and are equipped from the hut stock
            // on the next equipment pass.
            if (sync) {
                citizen.createRequest(request);
            } else {
                citizen.createRequestAsync(request);
            }
        }
    }

    // ---------------------------------------------------------------------
    // Client item-list classification helpers (no server state needed).
    // ---------------------------------------------------------------------

    /** Whether an item is marked two-handed by Epic Knights' WeaponType. */
    public static Boolean twoHanded(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (!item.getClass().getName().startsWith("com.magistuarmory.")) {
            return null;
        }
        try {
            Method method = item.getClass().getMethod("getTwoHanded");
            Object value = method.invoke(item);
            if (value instanceof Integer twoHanded) {
                return twoHanded > 0;
            }
        } catch (ReflectiveOperationException ignored) {
            // Fall through to the type object accessor.
        }
        try {
            java.lang.reflect.Field typeField = item.getClass().getField("type");
            Object type = typeField.get(item);
            if (type != null) {
                Method method = type.getClass().getMethod("getTwoHanded");
                Object value = method.invoke(type);
                if (value instanceof Integer twoHanded) {
                    return twoHanded > 0;
                }
            }
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
        return null;
    }

    public static boolean allowedMainhandForJob(String job, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (LogisticsRules.JOB_KNIGHT.equals(job)) {
            if (Boolean.TRUE.equals(twoHanded(stack))) {
                return false;
            }
            return ModEquipmentTypes.sword.get().checkIsEquipment(stack)
                || isSingleHandedTrident(stack);
        }
        if (LogisticsRules.JOB_HUSCARL.equals(job)) {
            if (!ItemStackUtils.doesItemServeAsWeapon(stack)) {
                return false;
            }
            Boolean epicFightTwoHand = epicFightSupportsTwoHandedStyle(stack);
            // Keep the previous Epic Knights twoHanded list and additionally accept weapons that
            // Epic Fight lets the guard operate two-handed (longsword/spear dual-use, greatsword,
            // tachi, uchigatana, etc.).
            return Boolean.TRUE.equals(epicFightTwoHand)
                || Boolean.TRUE.equals(twoHanded(stack));
        }
        if (LogisticsRules.JOB_RANGER.equals(job)) {
            return ModEquipmentTypes.bow.get().checkIsEquipment(stack);
        }
        if (LogisticsRules.JOB_MARKSMAN.equals(job)) {
            return ModEquipmentTypes.crossbow.get().checkIsEquipment(stack);
        }
        if (LogisticsRules.JOB_CAVALRY.equals(job)) {
   // The dedicated type is also used by the cavalry AI for inventory checks and Tool
   // requests, so it accepts the tag, MineColonies' spear and all Epic Fight polearm
   // categories (SPEAR and, for the cavalry-only extension, TRIDENT).
            return CavalryEquipmentTypes.get().checkIsEquipment(stack);
        }
        return false;
    }

    /**
     * Epic Fight's TRIDENT category uses TridentCapability, whose style is always ONE_HAND.
     * Vanilla tridents and the Roman Antiquity pilum/fascina compatibility items therefore belong
     * to the knight's single-hand weapon pool. Ordinary one-handed sword/pike checks are unchanged.
     */
    public static boolean isSingleHandedTrident(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return "TRIDENT".equalsIgnoreCase(epicFightWeaponCategory(stack))
            && !Boolean.TRUE.equals(twoHanded(stack));
    }

    public static boolean isAllowedForSlot(String job, String slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (LogisticsRules.MAINHAND.equals(slot)) {
            return allowedMainhandForJob(job, stack);
        }
        if (LogisticsRules.OFFHAND.equals(slot)) {
            return (LogisticsRules.JOB_KNIGHT.equals(job)
                || LogisticsRules.JOB_CAVALRY.equals(job))
                && stack.getItem() instanceof ShieldItem;
        }
        EquipmentSlot equipmentSlot = equipmentSlot(slot);
        return equipmentSlot != null && stack.getItem() instanceof ArmorItem armor
            && armor.getEquipmentSlot() == equipmentSlot;
    }

    private static int equipmentLevelForJob(String job, ItemStack stack) {
        if (LogisticsRules.JOB_CAVALRY.equals(job)) {
            return CavalryEquipmentTypes.get().getMiningLevel(stack);
        }
        return Compatibility.getItemLevel(stack);
    }

    /**
     * Epic Fight capability check for a two-hand style. Returns null when Epic Fight is absent or
     * the capability API is unavailable, so callers can fall back to Epic Knights' own twoHanded
     * flag. A non-null Boolean reflects the actual Epic Fight capability style support (including
     * dual-use weapons that can be used both one-handed and two-handed).
     */
    public static Boolean epicFightSupportsTwoHandedStyle(ItemStack stack) {
        String categoryName = epicFightWeaponCategory(stack);
        if (categoryName == null) {
            return null;
        }
        // SWORD / DAGGER use the TWO_HAND style for dual-wielding, not for operating a
        // single weapon with two hands.
        if ("SWORD".equalsIgnoreCase(categoryName)
            || "DAGGER".equalsIgnoreCase(categoryName)) {
            return Boolean.FALSE;
        }
        try {
            Object capability = epicFightItemCapability(stack);
            if (capability == null) {
                return null;
            }
            Class<?> styleType = Class.forName("yesman.epicfight.world.capabilities.item.Style");
            Class<?> styles = Class.forName(
                "yesman.epicfight.world.capabilities.item.CapabilityItem$Styles");
            Object twoHand = styles.getField("TWO_HAND").get(null);
            Object common = styles.getField("COMMON").get(null);
            Method getMoveset = capability.getClass().getMethod(
                "getMovesetForStyle", styleType);
            Object twoHandMoveset = getMoveset.invoke(capability, twoHand);
            Object commonMoveset = getMoveset.invoke(capability, common);
            // getMovesetForStyle falls back to the COMMON moveset when the requested style is
            // absent, so compare the two results instead of only checking for non-null.
            return twoHandMoveset != null && twoHandMoveset != commonMoveset;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Returns the Epic Fight weapon category name (for example SPEAR) or null when Epic Fight is
     * absent or the item has no capability. Reflection keeps Epic Fight optional at class-load
     * time; this is only called from guards/logistics code.
     */
    public static String epicFightWeaponCategory(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        try {
            Object capability = epicFightItemCapability(stack);
            if (capability == null) {
                return null;
            }
            Object category = capability.getClass().getMethod("getWeaponCategory")
                .invoke(capability);
            return category == null ? null : String.valueOf(category);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object epicFightItemCapability(ItemStack stack) throws ReflectiveOperationException {
        Class<?> capabilities = Class.forName(
            "yesman.epicfight.world.capabilities.EpicFightCapabilities");
        Method getItemCapability = capabilities.getMethod(
            "getItemCapability", ItemStack.class);
        Object result = getItemCapability.invoke(null, stack);
        if (!(result instanceof Optional<?> optional) || optional.isEmpty()) {
            return null;
        }
        return optional.get();
    }
}
