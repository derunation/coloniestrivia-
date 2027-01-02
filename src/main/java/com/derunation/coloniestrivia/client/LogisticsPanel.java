package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.combat.CavalryEquipmentTypes;
import com.derunation.coloniestrivia.logistics.Consumables;
import com.derunation.coloniestrivia.logistics.LogisticsRules;
import com.derunation.coloniestrivia.logistics.LogisticsRules.Entry;
import com.derunation.coloniestrivia.logistics.LogisticsRules.SlotRule;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.derunation.coloniestrivia.network.RemoteLogisticsRequestMessage;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.ModBuildings;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.equipment.ModEquipmentTypes;
import com.minecolonies.api.equipment.registry.EquipmentTypeEntry;
import com.minecolonies.api.util.ItemStackUtils;
import dev.diorama.MapScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Three-column logistics equipment panel.
 *
 * <p>Left: building-type icons (actual MineColonies hut items) and the job list, both multi-select
 * with a two-way compatibility filter. Centre: shared armour slots plus one set of weapon/shield
 * slots for every selected job, and the exact-item picker. Right: a reserved placeholder for future
 * enchantment/decoration modules.</p>
 */
public final class LogisticsPanel {
    private static final int MARGIN = 6;
    private static final int GAP = 6;
    private static final int PANEL_Y = 44;
    private static final int ROW_HEIGHT = 18;
    private static final int SLOT_ROW_HEIGHT = 22;
    private static final int SLOT_ROW_STEP = 23;
    private static final int JOB_ROW_HEIGHT = 16;
    private static final int BG = 0xE6101024;
    private static final int BORDER = 0xFF5A5A7A;
    private static final int TEXT = 0xFFE4E4F4;
    private static final int HINT = 0xFF9A9AB0;
    private static final int SELECTED = 0xFF2E4A8A;
    private static final int HOVER = 0xFF3A3A5A;
    private static final int ROW = 0xFF1C1C32;
    private static final int DISABLED_BG = 0xFF151520;
    private static final int DISABLED_TEXT = 0xFF67677C;
    private static final int EXACT = 0xFFFFD27A;
    private static final int MIXED_COLOR = 0xFFFF9A6A;
    private static final int ACCENT = 0xFF7FA0E0;
    private static final int ERROR = 0xFFFF6A6A;
    private static final String MIXED = "MIXED";

    private static int colonyId = -1;
    private static String error = "";
    private static Map<String, Map<String, Map<String, SlotRule>>> RULES = new HashMap<>();
    /** Last server-confirmed rules; Cancel restores RULES from this snapshot. */
    private static Map<String, Map<String, Map<String, SlotRule>>> APPLIED = new HashMap<>();
    /** Both sides are multi-select. Compatibility is pruned only when their intersection changes. */
    private static final Set<String> selectedTypes = new LinkedHashSet<>();
    private static final Set<String> selectedJobs = new LinkedHashSet<>();
    private static String selectedSlotId;
    private static EditBox searchBox;
    private static int page;
    private static int slotScroll;
    private static String cacheKey = "";
    private static List<Item> cachedItems = List.of();
    private static String filteredKey = "";
    private static List<Item> filteredItems = List.of();
    private static ItemStack hoveredStack;
    private static String hoveredBuildingType;
    private static String hoveredJob;
    private static int hoveredTier = -1;
    private static int hoveredTierBlocked;
    private static final SlotRule AUTO_RULE = new SlotRule("", LogisticsRules.AUTO, "");
    private static final SlotRule MIXED_RULE = new SlotRule("", MIXED, "");

    private LogisticsPanel() {
    }

    private record Layout(
        int leftX, int centerX, int rightX, int y, int height,
        int leftW, int centerW, int rightW, int gap
    ) {
    }

    private record CenterMetrics(
        int x, int y, int w, int h, int contentTop, int slotW, int itemX, int itemW,
        int optionY, int searchY, int listTop, int bottomY, int rows,
        int slotVisibleRows, int slotBottom
    ) {
    }

    private record Target(String buildingType, String job) {
    }

    private record SlotEntry(
        String id, String label, String ruleSlot, String job, List<Target> targets
    ) {
    }

    private record ItemDisplayRow(
        boolean header, int tier, ItemStack stack, int blocked, String ruleValue
    ) {
    }

    // ------------------------------------------------------------------
    // Lifecycle and multi-selection
    // ------------------------------------------------------------------

    public static void onEnter() {
        clearSearch();
        page = 0;
        slotScroll = 0;
        selectedSlotId = null;
        hoveredStack = null;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            colonyId = -1;
            return;
        }
        IColonyView colony = findColony(minecraft);
        if (colony == null) {
            colonyId = -1;
            error = "coloniestrivia.logistics.need_colony";
            return;
        }
        error = "";
        if (colony.getID() != colonyId) {
            RULES.clear();
            APPLIED.clear();
            selectedTypes.clear();
            selectedJobs.clear();
        }
        RULES = copyRules(APPLIED);
        colonyId = colony.getID();
        if (selectedTypes.isEmpty() && selectedJobs.isEmpty()) {
            selectedTypes.add(LogisticsRules.GUARD_TOWER);
            selectedJobs.add(LogisticsRules.JOB_KNIGHT);
        }
        normalizeSelection();
        new RemoteLogisticsRequestMessage(colonyId, false, "", "", List.of()).sendToServer();
    }

    public static void onExit() {
        RULES = copyRules(APPLIED);
        if (searchBox != null) {
            searchBox.setFocused(false);
        }
        hoveredStack = null;
        hoveredBuildingType = null;
        hoveredJob = null;
        hoveredTier = -1;
        hoveredTierBlocked = 0;
    }

    private static boolean manageable(IColonyView colony, Player player) {
        return colony != null && colony.getPermissions() != null
            && colony.getPermissions().isColonyMember(player)
            && colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS);
    }

    private static IColonyView findColony(Minecraft minecraft) {
        IColonyView here = IColonyManager.getInstance()
            .getColonyView(minecraft.level, minecraft.player.blockPosition());
        if (manageable(here, minecraft.player)
            && ResearchAccess.isResearchComplete(here, ResearchAccess.ART_OF_WAR)
            && ResearchAccess.isResearchComplete(here, ResearchAccess.STANDARDIZED_ARMOR)) {
            return here;
        }
        for (IColonyView candidate : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (manageable(candidate, minecraft.player)
                && ResearchAccess.isResearchComplete(candidate, ResearchAccess.ART_OF_WAR)
                && ResearchAccess.isResearchComplete(candidate, ResearchAccess.STANDARDIZED_ARMOR)) {
                return candidate;
            }
        }
        return null;
    }

    private static IColonyView colonyView() {
        Minecraft minecraft = Minecraft.getInstance();
        if (colonyId < 0 || minecraft.level == null) {
            return null;
        }
        return IColonyManager.getInstance().getColonyView(colonyId, minecraft.level.dimension());
    }

    private static void normalizeSelection() {
        selectedTypes.removeIf(type -> !LogisticsRules.isKnownBuildingType(type));
        selectedJobs.removeIf(job -> !LogisticsRules.ALL_JOBS.contains(job));
        pruneSelections();
    }

    /**
     * Drops jobs not supported by any selected building and buildings not supporting any remaining
     * job. When either side is empty the compatibility filter is inactive.
     */
    private static void pruneSelections() {
        if (selectedTypes.isEmpty() || selectedJobs.isEmpty()) {
            return;
        }
        boolean changed;
        do {
            changed = false;
            for (Iterator<String> iterator = selectedJobs.iterator(); iterator.hasNext(); ) {
                String job = iterator.next();
                boolean supported = false;
                for (String type : selectedTypes) {
                    if (LogisticsRules.jobsFor(type).contains(job)) {
                        supported = true;
                        break;
                    }
                }
                if (!supported) {
                    iterator.remove();
                    changed = true;
                }
            }
            for (Iterator<String> iterator = selectedTypes.iterator(); iterator.hasNext(); ) {
                String type = iterator.next();
                boolean supported = false;
                for (String job : selectedJobs) {
                    if (LogisticsRules.jobsFor(type).contains(job)) {
                        supported = true;
                        break;
                    }
                }
                if (!supported) {
                    iterator.remove();
                    changed = true;
                }
            }
        } while (changed && !selectedTypes.isEmpty() && !selectedJobs.isEmpty());
    }

    private static boolean bothSelected() {
        return !selectedTypes.isEmpty() && !selectedJobs.isEmpty();
    }

    private static boolean buildingAllowed(String buildingType) {
        if (selectedJobs.isEmpty()) {
            return true;
        }
        for (String job : selectedJobs) {
            if (LogisticsRules.jobsFor(buildingType).contains(job)) {
                return true;
            }
        }
        return false;
    }

    private static boolean jobAllowed(String job) {
        if (selectedTypes.isEmpty()) {
            return true;
        }
        for (String type : selectedTypes) {
            if (LogisticsRules.jobsFor(type).contains(job)) {
                return true;
            }
        }
        return false;
    }

    private static void resetSlotState() {
        selectedSlotId = null;
        slotScroll = 0;
        clearSearch();
        page = 0;
        cacheKey = "";
        filteredKey = "";
        hoveredStack = null;
    }

    private static void selectBuilding(String buildingType) {
        if (!buildingAllowed(buildingType)) {
            // A grey entry clears both sides and becomes the only selection on its side.
            selectedTypes.clear();
            selectedJobs.clear();
            selectedTypes.add(buildingType);
        } else if (selectedTypes.remove(buildingType)) {
            pruneSelections();
        } else {
            selectedTypes.add(buildingType);
        }
        resetSlotState();
    }

    private static void selectJob(String job) {
        if (!jobAllowed(job)) {
            selectedJobs.clear();
            selectedTypes.clear();
            selectedJobs.add(job);
        } else if (selectedJobs.remove(job)) {
            pruneSelections();
        } else {
            selectedJobs.add(job);
        }
        resetSlotState();
    }

    // ------------------------------------------------------------------
    // Slot model (shared armour + per-job weapon slots)
    // ------------------------------------------------------------------

    private static List<String> orderedSelectedTypes() {
        List<String> result = new ArrayList<>();
        for (String type : LogisticsRules.BUILDING_TYPES) {
            if (selectedTypes.contains(type)) {
                result.add(type);
            }
        }
        return result;
    }

    private static List<String> orderedSelectedJobs() {
        List<String> result = new ArrayList<>();
        for (String job : LogisticsRules.ALL_JOBS) {
            if (selectedJobs.contains(job)) {
                result.add(job);
            }
        }
        return result;
    }

    private static List<String> weaponSlotsFor(String job) {
        List<String> result = new ArrayList<>();
        for (String slot : LogisticsRules.slotsFor(job)) {
            if (LogisticsRules.MAINHAND.equals(slot) || LogisticsRules.OFFHAND.equals(slot)) {
                result.add(slot);
            }
        }
        return result;
    }

    private static List<SlotEntry> slotEntries() {
        List<SlotEntry> result = new ArrayList<>();
        if (!bothSelected()) {
            return result;
        }
        List<String> types = orderedSelectedTypes();
        List<String> jobs = orderedSelectedJobs();
        List<Target> armorTargets = new ArrayList<>();
        for (String type : types) {
            for (String job : jobs) {
                if (LogisticsRules.jobsFor(type).contains(job)) {
                    armorTargets.add(new Target(type, job));
                }
            }
        }
        if (armorTargets.isEmpty()) {
            return result;
        }
        for (String slot : List.of(LogisticsRules.HEAD, LogisticsRules.CHEST,
            LogisticsRules.LEGS, LogisticsRules.FEET)) {
            result.add(new SlotEntry("ARMOR:" + slot,
                Component.translatable("coloniestrivia.logistics.slot." + slot).getString(),
                slot, null, armorTargets));
        }
        for (String job : jobs) {
            List<Target> targets = new ArrayList<>();
            for (String type : types) {
                if (LogisticsRules.jobsFor(type).contains(job)) {
                    targets.add(new Target(type, job));
                }
            }
            if (targets.isEmpty()) {
                continue;
            }
            String jobName = Component.translatable(
                "coloniestrivia.logistics.job." + LogisticsRules.shortJobName(job)).getString();
            for (String slot : weaponSlotsFor(job)) {
                String key = LogisticsRules.MAINHAND.equals(slot)
                    ? "coloniestrivia.logistics.slot.job_weapon"
                    : "coloniestrivia.logistics.slot.job_shield";
                result.add(new SlotEntry(
                    "JOB:" + job + ":" + slot,
                    Component.translatable(key, jobName).getString(),
                    slot, job, targets));
            }
        }
        IColonyView colony = colonyView();
        if (colony != null
            && ResearchAccess.isResearchComplete(colony, ResearchAccess.FIELD_MEDIC)) {
            result.add(new SlotEntry("CONSUMABLE",
                Component.translatable("coloniestrivia.logistics.slot.CONSUMABLE").getString(),
                LogisticsRules.CONSUMABLE, null, armorTargets));
        }
        return result;
    }

    private static void ensureSlotSelection(List<SlotEntry> entries) {
        if (entries.isEmpty()) {
            selectedSlotId = null;
            return;
        }
        boolean found = false;
        for (SlotEntry entry : entries) {
            if (entry.id().equals(selectedSlotId)) {
                found = true;
                break;
            }
        }
        if (!found) {
            selectedSlotId = entries.get(0).id();
            slotScroll = 0;
            cacheKey = "";
            filteredKey = "";
        }
    }

    private static SlotEntry selectedSlotEntry(List<SlotEntry> entries) {
        for (SlotEntry entry : entries) {
            if (entry.id().equals(selectedSlotId)) {
                return entry;
            }
        }
        return null;
    }

    private static SlotEntry selectedSlotEntry() {
        List<SlotEntry> entries = slotEntries();
        ensureSlotSelection(entries);
        return selectedSlotEntry(entries);
    }

    private static SlotRule currentRuleForEntry(SlotEntry entry) {
        SlotRule current = null;
        for (Target target : entry.targets()) {
            SlotRule rule = ruleFor(target.buildingType(), target.job(), entry.ruleSlot());
            SlotRule normalized = rule == null ? AUTO_RULE : rule;
            if (current == null) {
                current = normalized;
            } else if (!sameRule(current, normalized)) {
                return MIXED_RULE;
            }
        }
        return current == null ? AUTO_RULE : current;
    }

    private static boolean sameRule(SlotRule first, SlotRule second) {
        return Objects.equals(first.mode(), second.mode())
            && Objects.equals(first.item(), second.item());
    }

    private static void applyRuleToEntry(SlotEntry entry, String mode, String item) {
        if (entry == null) {
            return;
        }
        for (Target target : entry.targets()) {
            Map<String, SlotRule> slots = RULES
                .computeIfAbsent(target.buildingType(), ignored -> new HashMap<>())
                .computeIfAbsent(target.job(), ignored -> new HashMap<>());
            if (LogisticsRules.AUTO.equals(mode)) {
                slots.remove(entry.ruleSlot());
            } else {
                slots.put(entry.ruleSlot(), new SlotRule(entry.ruleSlot(), mode, item));
            }
        }
        pruneEmptyRules(RULES);
    }

    private static void pruneEmptyRules(
        Map<String, Map<String, Map<String, SlotRule>>> source
    ) {
        for (Iterator<Map.Entry<String, Map<String, Map<String, SlotRule>>>> typeIterator =
             source.entrySet().iterator(); typeIterator.hasNext(); ) {
            Map.Entry<String, Map<String, Map<String, SlotRule>>> typeEntry = typeIterator.next();
            for (Iterator<Map.Entry<String, Map<String, SlotRule>>> jobIterator =
                 typeEntry.getValue().entrySet().iterator(); jobIterator.hasNext(); ) {
                Map.Entry<String, Map<String, SlotRule>> jobEntry = jobIterator.next();
                if (jobEntry.getValue().isEmpty()) {
                    jobIterator.remove();
                }
            }
            if (typeEntry.getValue().isEmpty()) {
                typeIterator.remove();
            }
        }
    }

    private static Map<String, SlotRule> pairRules(
        Map<String, Map<String, Map<String, SlotRule>>> source, String buildingType, String job
    ) {
        Map<String, Map<String, SlotRule>> byJob = source.get(buildingType);
        if (byJob == null) {
            return Map.of();
        }
        Map<String, SlotRule> rules = byJob.get(job);
        return rules == null ? Map.of() : rules;
    }

    private static void collectPairs(
        Map<String, Map<String, Map<String, SlotRule>>> source, Set<String> pairs
    ) {
        for (Map.Entry<String, Map<String, Map<String, SlotRule>>> type : source.entrySet()) {
            for (String job : type.getValue().keySet()) {
                pairs.add(type.getKey() + "|" + job);
            }
        }
    }

    private static void confirmDraft() {
        Set<String> pairs = new LinkedHashSet<>();
        collectPairs(APPLIED, pairs);
        collectPairs(RULES, pairs);
        for (String pair : pairs) {
            int divider = pair.indexOf('|');
            String buildingType = pair.substring(0, divider);
            String job = pair.substring(divider + 1);
            if (!Objects.equals(pairRules(RULES, buildingType, job),
                pairRules(APPLIED, buildingType, job))) {
                sendPairSave(buildingType, job);
            }
        }
    }

    private static void cancelDraft() {
        RULES = copyRules(APPLIED);
        cacheKey = "";
        filteredKey = "";
    }

    private static void sendPairSave(String buildingType, String job) {
        List<SlotRule> rules = new ArrayList<>();
        for (String candidate : LogisticsRules.SLOTS) {
            SlotRule rule = ruleFor(buildingType, job, candidate);
            if (rule != null && !LogisticsRules.AUTO.equals(rule.mode())) {
                rules.add(rule);
            }
        }
        new RemoteLogisticsRequestMessage(colonyId, true, buildingType, job, rules).sendToServer();
    }

    // ------------------------------------------------------------------
    // Server state
    // ------------------------------------------------------------------

    public static void handleState(int stateColonyId, String stateError, List<Entry> entries) {
        if (stateColonyId != colonyId) {
            return;
        }
        error = stateError == null ? "" : stateError;
        if (!error.isEmpty()) {
            return;
        }
        boolean wasDirty = isDirty();
        Map<String, Map<String, Map<String, SlotRule>>> parsed = new HashMap<>();
        for (Entry entry : entries) {
            Map<String, Map<String, SlotRule>> byJob = parsed.computeIfAbsent(
                entry.buildingType(), ignored -> new HashMap<>());
            Map<String, SlotRule> slots = new HashMap<>();
            for (SlotRule rule : entry.rules()) {
                slots.put(rule.slot(), rule);
            }
            byJob.put(entry.job(), slots);
        }
        APPLIED = parsed;
        if (!wasDirty) {
            RULES = copyRules(APPLIED);
            cacheKey = "";
            filteredKey = "";
        }
    }

    private static Map<String, Map<String, Map<String, SlotRule>>> copyRules(
        Map<String, Map<String, Map<String, SlotRule>>> source
    ) {
        Map<String, Map<String, Map<String, SlotRule>>> result = new HashMap<>();
        for (Map.Entry<String, Map<String, Map<String, SlotRule>>> typeEntry : source.entrySet()) {
            Map<String, Map<String, SlotRule>> byJob = new HashMap<>();
            for (Map.Entry<String, Map<String, SlotRule>> jobEntry : typeEntry.getValue().entrySet()) {
                byJob.put(jobEntry.getKey(), new HashMap<>(jobEntry.getValue()));
            }
            result.put(typeEntry.getKey(), byJob);
        }
        return result;
    }

    private static boolean isDirty() {
        return !RULES.equals(APPLIED);
    }

    private static SlotRule ruleFor(String buildingType, String job, String slot) {
        if (buildingType == null || job == null) {
            return null;
        }
        Map<String, Map<String, SlotRule>> byJob = RULES.get(buildingType);
        if (byJob == null) {
            return null;
        }
        Map<String, SlotRule> slots = byJob.get(job);
        return slots == null ? null : slots.get(slot);
    }

    private static ItemStack itemStack(String itemId) {
        if (itemId == null || itemId.isEmpty()) {
            return null;
        }
        ItemStack consumable = Consumables.stackForRule(itemId);
        if (consumable != null) {
            return consumable;
        }
        var location = net.minecraft.resources.ResourceLocation.tryParse(itemId);
        if (location == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.getOptional(location)
            .map(item -> new ItemStack(item)).orElse(null);
    }

    // ------------------------------------------------------------------
    // Layout helpers
    // ------------------------------------------------------------------

    private static Layout layout(MapScreen screen) {
        int y = PANEL_Y;
        int height = Math.max(120, BuildPlanner.sidePanelMaxHeight(screen));
        int total = Math.max(200, screen.width - MARGIN * 2 - GAP * 2);
        int side = Math.max(100, Math.min(280, total / 5));
        if (total - side * 2 < 260) {
            side = Math.max(100, (total - 260) / 2);
        }
        int center = Math.max(140, total - side * 2);
        int leftX = MARGIN;
        int centerX = leftX + side + GAP;
        int rightX = centerX + center + GAP;
        return new Layout(leftX, centerX, rightX, y, height, side, center, side, GAP);
    }

    private static CenterMetrics centerMetrics(Layout layout) {
        int x = layout.centerX;
        int y = layout.y;
        int w = layout.centerW;
        int slotW = Math.max(72, (int) ((w - 18) * 0.38));
        int itemW = w - 18 - slotW;
        if (itemW < 96) {
            itemW = Math.max(56, Math.min(120, w - 18 - 72));
            slotW = Math.max(60, w - 18 - itemW);
        }
        int itemX = x + 6 + slotW + 6;
        int contentTop = y + 22;
        int optionY = contentTop;
        int searchY = optionY + 16;
        int listTop = searchY + 18;
        int bottomY = y + layout.height - 18;
        int rows = Math.max(1, (bottomY - listTop - 2) / ROW_HEIGHT);
        int slotBottom = y + layout.height - 24;
        int slotVisibleRows = Math.max(1, (slotBottom - contentTop - 2) / SLOT_ROW_STEP);
        return new CenterMetrics(x, y, w, layout.height, contentTop, slotW, itemX, itemW,
            optionY, searchY, listTop, bottomY, rows, slotVisibleRows, slotBottom);
    }

    private static int leftIconsTop(Layout layout) {
        return layout.y + 20;
    }

    private static int leftIconSize(Layout layout) {
        int available = layout.leftW - 12 - 9;
        return Math.max(14, Math.min(22, available / 4));
    }

    private static int leftJobsTop(Layout layout) {
        return leftIconsTop(layout) + leftIconSize(layout) + 8;
    }

    private static boolean inRect(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private static int actionButtonY(Layout layout) {
        return layout.y + layout.height - 18;
    }

    private static int actionButtonWidth(CenterMetrics cm) {
        return Math.max(28, Math.min(56, (cm.slotW - 8) / 2));
    }

    public static boolean isOver(MapScreen screen, double mouseX, double mouseY) {
        Layout layout = layout(screen);
        if (mouseY < layout.y || mouseY >= layout.y + layout.height) {
            return false;
        }
        return inRect(mouseX, mouseY, layout.leftX, layout.y, layout.leftW, layout.height)
            || inRect(mouseX, mouseY, layout.centerX, layout.y, layout.centerW, layout.height)
            || inRect(mouseX, mouseY, layout.rightX, layout.y, layout.rightW, layout.height);
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    public static void render(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick
    ) {
        hoveredStack = null;
        hoveredBuildingType = null;
        hoveredJob = null;
        hoveredTier = -1;
        hoveredTierBlocked = 0;
        Layout layout = layout(screen);
        Font font = Minecraft.getInstance().font;
        drawPanel(graphics, layout.leftX, layout.y, layout.leftW, layout.height);
        drawPanel(graphics, layout.centerX, layout.y, layout.centerW, layout.height);
        drawPanel(graphics, layout.rightX, layout.y, layout.rightW, layout.height);
        if (colonyId < 0) {
            String message = Component.translatable("coloniestrivia.logistics.need_colony").getString();
            drawWrapped(graphics, font, message, layout.centerX + 8, layout.y + 10,
                layout.centerW - 16, HINT);
            graphics.flush();
            return;
        }
        IColonyView colony = colonyView();
        int[] buildingCounts = new int[LogisticsRules.BUILDING_TYPES.size()];
        int[] jobCounts = new int[LogisticsRules.ALL_JOBS.size()];
        if (colony != null) {
            computeCounts(colony, buildingCounts, jobCounts);
        }
        renderLeft(screen, graphics, font, layout, mouseX, mouseY, buildingCounts, jobCounts);
        renderCenter(screen, graphics, font, layout, mouseX, mouseY, partialTick);
        renderRight(graphics, font, layout);
        if (hoveredBuildingType != null) {
            Component name = Component.translatable(
                "coloniestrivia.logistics.type." + LogisticsRules.shortJobName(hoveredBuildingType));
            int count = buildingCountFor(hoveredBuildingType, buildingCounts);
            screen.setTooltipForNextRenderPass(Component.literal(count + " " + name.getString()));
        } else if (hoveredJob != null) {
            Component name = Component.translatable(
                "coloniestrivia.logistics.job." + LogisticsRules.shortJobName(hoveredJob));
            int index = LogisticsRules.ALL_JOBS.indexOf(hoveredJob);
            int count = index >= 0 ? jobCounts[index] : 0;
            screen.setTooltipForNextRenderPass(Component.literal(count + " " + name.getString()));
        } else if (hoveredStack != null) {
            showItemTooltip(screen, hoveredStack);
        } else if (hoveredTier >= 0 && hoveredTierBlocked > 0) {
            screen.setTooltipForNextRenderPass(Component.translatable(
                "coloniestrivia.logistics.tier.tooltip", hoveredTierBlocked));
        }
        graphics.flush();
    }

    private static void showItemTooltip(MapScreen screen, ItemStack stack) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        List<net.minecraft.util.FormattedCharSequence> lines = stack.getTooltipLines(
            Item.TooltipContext.of(minecraft.level),
            minecraft.player,
            TooltipFlag.Default.NORMAL
        ).stream().map(Component::getVisualOrderText).toList();
        screen.setTooltipForNextRenderPass(lines);
    }

    private static int buildingCountFor(String type, int[] counts) {
        int index = LogisticsRules.BUILDING_TYPES.indexOf(type);
        return index >= 0 && index < counts.length ? counts[index] : 0;
    }

    private static void computeCounts(IColonyView colony, int[] buildingCounts, int[] jobCounts) {
        if (colony.getClientBuildingManager() != null) {
            for (IBuildingView building : colony.getClientBuildingManager().getBuildings().values()) {
                if (building == null || building.getBuildingType() == null) {
                    continue;
                }
                int index = LogisticsRules.BUILDING_TYPES.indexOf(
                    building.getBuildingType().getRegistryName().toString());
                if (index >= 0) {
                    buildingCounts[index]++;
                }
            }
        }
        Map<Integer, ICitizenDataView> citizens = colony.getCitizens();
        if (citizens == null) {
            return;
        }
        for (ICitizenDataView citizen : citizens.values()) {
            if (citizen == null || citizen.getJob() == null) {
                continue;
            }
            int jobIndex = -1;
            for (int i = 0; i < LogisticsRules.ALL_JOBS.size(); i++) {
                if (citizen.getJob().equals(jobTranslationKey(LogisticsRules.ALL_JOBS.get(i)))) {
                    jobIndex = i;
                    break;
                }
            }
            if (jobIndex < 0) {
                continue;
            }
            if (!selectedTypes.isEmpty()) {
                if (citizen.getWorkBuilding() == null) {
                    continue;
                }
                IBuildingView work = colony.getClientBuildingManager() == null ? null
                    : colony.getClientBuildingManager().getBuilding(citizen.getWorkBuilding());
                if (work == null || work.getBuildingType() == null
                    || !selectedTypes.contains(work.getBuildingType().getRegistryName().toString())) {
                    continue;
                }
            }
            jobCounts[jobIndex]++;
        }
    }

    private static void renderLeft(
        MapScreen screen, GuiGraphics graphics, Font font, Layout layout, int mouseX, int mouseY,
        int[] buildingCounts, int[] jobCounts
    ) {
        int x = layout.leftX;
        int y = layout.y;
        int w = layout.leftW;
        int cx = x + 6;
        graphics.drawString(font, Component.translatable("coloniestrivia.logistics.title"),
            cx, y + 6, TEXT, false);

        int iconSize = leftIconSize(layout);
        int iconsTop = leftIconsTop(layout);
        int iconGap = 3;
        int iconOffset = (iconSize - 16) / 2 + 1;
        for (int i = 0; i < LogisticsRules.BUILDING_TYPES.size(); i++) {
            String type = LogisticsRules.BUILDING_TYPES.get(i);
            int bx = cx + i * (iconSize + iconGap);
            boolean allowed = buildingAllowed(type);
            boolean selected = selectedTypes.contains(type);
            boolean hovered = inRect(mouseX, mouseY, bx, iconsTop, iconSize, iconSize);
            if (hovered) {
                hoveredBuildingType = type;
            }
            graphics.fill(bx, iconsTop, bx + iconSize, iconsTop + iconSize,
                selected ? SELECTED : hovered ? HOVER : ROW);
            ItemStack stack = buildingStack(type);
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, bx + iconOffset, iconsTop + iconOffset);
            }
            if (!allowed) {
                graphics.fill(bx + 1, iconsTop + 1, bx + iconSize - 1, iconsTop + iconSize - 1,
                    0x99000000);
            }
            drawBorder(graphics, bx, iconsTop, iconSize, iconSize,
                selected ? ACCENT : allowed ? BORDER : 0xFF3A3A48);
        }

        int jobsTop = leftJobsTop(layout);
        for (int i = 0; i < LogisticsRules.ALL_JOBS.size(); i++) {
            String job = LogisticsRules.ALL_JOBS.get(i);
            int rowY = jobsTop + i * (JOB_ROW_HEIGHT + 1);
            boolean allowed = jobAllowed(job);
            boolean selected = selectedJobs.contains(job);
            boolean hovered = inRect(mouseX, mouseY, cx, rowY, w - 12, JOB_ROW_HEIGHT);
            if (hovered) {
                hoveredJob = job;
            }
            graphics.fill(cx, rowY, x + w - 6, rowY + JOB_ROW_HEIGHT,
                selected ? SELECTED : hovered ? HOVER : allowed ? ROW : DISABLED_BG);
            if (selected) {
                graphics.fill(cx, rowY, cx + 2, rowY + JOB_ROW_HEIGHT, ACCENT);
            }
            String name = Component.translatable(
                "coloniestrivia.logistics.job." + LogisticsRules.shortJobName(job)).getString();
            graphics.drawString(font, font.plainSubstrByWidth(name, w - 18),
                cx + 6, rowY + 4, allowed ? (selected ? TEXT : 0xFFCFCFE0) : DISABLED_TEXT, false);
        }
    }

    private static String joinedBuildingNames() {
        List<String> names = new ArrayList<>();
        for (String type : orderedSelectedTypes()) {
            names.add(Component.translatable("coloniestrivia.logistics.type."
                + LogisticsRules.shortJobName(type)).getString());
        }
        return names.isEmpty() ? Component.translatable("coloniestrivia.logistics.unset").getString()
            : String.join(Component.translatable(
                "coloniestrivia.logistics.name_separator").getString(), names);
    }

    private static String joinedJobNames() {
        List<String> names = new ArrayList<>();
        for (String job : orderedSelectedJobs()) {
            names.add(Component.translatable("coloniestrivia.logistics.job."
                + LogisticsRules.shortJobName(job)).getString());
        }
        return names.isEmpty() ? Component.translatable("coloniestrivia.logistics.unset").getString()
            : String.join(Component.translatable(
                "coloniestrivia.logistics.name_separator").getString(), names);
    }

    private static void renderCenter(
        MapScreen screen, GuiGraphics graphics, Font font, Layout layout, int mouseX, int mouseY,
        float partialTick
    ) {
        int x = layout.centerX;
        int y = layout.y;
        int w = layout.centerW;
        String title = joinedBuildingNames() + "·" + joinedJobNames() + "·"
            + Component.translatable("coloniestrivia.logistics.default_equipment").getString();
        graphics.drawString(font, font.plainSubstrByWidth(title, w - 16),
            x + 8, y + 6, TEXT, false);

        CenterMetrics cm = centerMetrics(layout);
        List<SlotEntry> entries = slotEntries();
        ensureSlotSelection(entries);
        if (entries.isEmpty()) {
            String key = selectedTypes.isEmpty() && selectedJobs.isEmpty()
                ? "coloniestrivia.logistics.no_selection"
                : selectedTypes.isEmpty()
                    ? "coloniestrivia.logistics.need_building"
                    : selectedJobs.isEmpty()
                        ? "coloniestrivia.logistics.need_job"
                        : "coloniestrivia.logistics.no_compatible";
            Component message = Component.translatable(key);
            String text = font.plainSubstrByWidth(message.getString(), w - 20);
            graphics.drawString(font, text, x + (w - font.width(text)) / 2,
                y + layout.height / 2 - 4, HINT, false);
            drawActionButtons(graphics, font, layout, cm, mouseX, mouseY);
            drawError(graphics, font, layout);
            return;
        }
        SlotEntry selectedEntry = selectedSlotEntry(entries);
        int maxScroll = Math.max(0, entries.size() - cm.slotVisibleRows);
        if (slotScroll > maxScroll) {
            slotScroll = maxScroll;
        }
        if (slotScroll < 0) {
            slotScroll = 0;
        }

        for (int row = 0; row < cm.slotVisibleRows; row++) {
            int index = slotScroll + row;
            if (index >= entries.size()) {
                break;
            }
            SlotEntry entry = entries.get(index);
            int rowY = cm.contentTop + row * SLOT_ROW_STEP;
            boolean selected = entry.id().equals(selectedSlotId);
            boolean hovered = inRect(mouseX, mouseY, x + 6, rowY, cm.slotW, SLOT_ROW_HEIGHT);
            graphics.fill(x + 6, rowY, x + 6 + cm.slotW, rowY + SLOT_ROW_HEIGHT,
                selected ? 0xFF243B5E : hovered ? HOVER : ROW);
            if (selected) {
                graphics.fill(x + 6, rowY, x + 8, rowY + SLOT_ROW_HEIGHT, ACCENT);
            }
            drawSlotText(graphics, font, x + 10, rowY, cm.slotW - 12, entry);
        }
        if (entries.size() > cm.slotVisibleRows) {
            int trackX = x + 6 + cm.slotW - 4;
            int trackHeight = cm.slotBottom - cm.contentTop;
            int thumbHeight = Math.max(8, trackHeight * cm.slotVisibleRows / entries.size());
            int thumbY = cm.contentTop + (trackHeight - thumbHeight) * slotScroll
                / Math.max(1, maxScroll);
            graphics.fill(trackX, cm.contentTop, trackX + 3, cm.slotBottom, 0xFF303044);
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, 0xFFB2B2D0);
        }

        SlotRule current = selectedEntry == null ? AUTO_RULE : currentRuleForEntry(selectedEntry);
        int optionWidth = Math.max(24, (cm.itemW - 4) / 2);
        drawModeButton(graphics, font, cm.itemX, cm.optionY, optionWidth,
            Component.translatable("coloniestrivia.logistics.mode.auto_short"),
            current != null && LogisticsRules.AUTO.equals(current.mode()), mouseX, mouseY);
        drawModeButton(graphics, font, cm.itemX + optionWidth + 4, cm.optionY, optionWidth,
            Component.translatable("coloniestrivia.logistics.mode.none_short"),
            current != null && LogisticsRules.NONE.equals(current.mode()), mouseX, mouseY);

        EditBox box = searchBox();
        box.setPosition(cm.itemX, cm.searchY);
        box.setWidth(Math.max(20, cm.itemW));
        box.setHeight(14);
        box.setFocused(true);
        box.render(graphics, mouseX, mouseY, partialTick);

        ensureFiltered();
        IColonyView colony = colonyView();
        List<ItemDisplayRow> displayRows = buildDisplayRows(selectedEntry, colony);
        int pageCount = pageCount(cm.rows, displayRows.size());
        clampPage(pageCount);
        if (displayRows.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(
                Component.translatable("coloniestrivia.logistics.no_items").getString(),
                cm.itemW - 6), cm.itemX + 3, cm.listTop + 4, HINT, false);
        }
        String exactItem = current != null && LogisticsRules.EXACT.equals(current.mode())
            ? current.item() : null;
        int start = page * cm.rows;
        for (int row = 0; row < cm.rows; row++) {
            int index = start + row;
            if (index >= displayRows.size()) {
                break;
            }
            ItemDisplayRow displayRow = displayRows.get(index);
            int rowY = cm.listTop + row * ROW_HEIGHT;
            boolean hovered = inRect(mouseX, mouseY, cm.itemX, rowY, cm.itemW, ROW_HEIGHT);
            if (displayRow.header()) {
                if (hovered) {
                    hoveredTier = displayRow.tier();
                    hoveredTierBlocked = displayRow.blocked();
                }
                String label = Component.translatable(
                    "coloniestrivia.logistics.tier." + displayRow.tier()).getString();
                graphics.drawString(font, label, cm.itemX + 3, rowY + 5,
                    displayRow.blocked() == 0 ? 0xFFFFFFFF : 0xFFFF5555, false);
                continue;
            }
            ItemStack stack = displayRow.stack();
            boolean exact = exactItem != null && exactItem.equals(displayRow.ruleValue());
            if (exact) {
                graphics.fill(cm.itemX, rowY, cm.itemX + cm.itemW, rowY + ROW_HEIGHT,
                    0xFF253C5C);
            } else if (hovered) {
                graphics.fill(cm.itemX, rowY, cm.itemX + cm.itemW, rowY + ROW_HEIGHT, HOVER);
            }
            if (hovered) {
                hoveredStack = stack;
            }
            graphics.renderItem(stack, cm.itemX + 3, rowY + 1);
            String name = stack.getHoverName().getString();
            String tag = "";
            int tagWidth = tag.isEmpty() ? 0 : font.width(tag) + 4;
            graphics.drawString(font, font.plainSubstrByWidth(name,
                    cm.itemW - 26 - tagWidth), cm.itemX + 22, rowY + 5,
                exact ? 0xFFFFF4D0 : TEXT, false);
            if (!tag.isEmpty()) {
                int tagX = cm.itemX + cm.itemW - font.width(tag) - 2;
                graphics.drawString(font, tag, tagX, rowY + 5, 0xFF8FD3FF, false);
            }
            if (exact) {
                drawBorder(graphics, cm.itemX, rowY, cm.itemW, ROW_HEIGHT, ACCENT);
            }
        }
        if (pageCount > 1) {
            drawPager(graphics, font, cm, pageCount, mouseX, mouseY);
        }
        drawActionButtons(graphics, font, layout, cm, mouseX, mouseY);
        drawError(graphics, font, layout);
    }

    private static void drawActionButtons(
        GuiGraphics graphics, Font font, Layout layout, CenterMetrics cm,
        int mouseX, int mouseY
    ) {
        int buttonY = actionButtonY(layout);
        int width = actionButtonWidth(cm);
        int confirmX = layout.centerX + 6;
        int cancelX = confirmX + width + 4;
        boolean dirty = isDirty();
        boolean confirmHovered = inRect(mouseX, mouseY, confirmX, buttonY, width, 14);
        boolean cancelHovered = inRect(mouseX, mouseY, cancelX, buttonY, width, 14);
        graphics.fill(confirmX, buttonY, confirmX + width, buttonY + 14,
            dirty ? SELECTED : confirmHovered ? HOVER : ROW);
        graphics.fill(cancelX, buttonY, cancelX + width, buttonY + 14,
            cancelHovered ? HOVER : ROW);
        drawBorder(graphics, confirmX, buttonY, width, 14, dirty ? ACCENT : BORDER);
        drawBorder(graphics, cancelX, buttonY, width, 14, BORDER);
        String confirm = font.plainSubstrByWidth(Component.translatable(
            "coloniestrivia.logistics.confirm").getString(), width - 4);
        String cancel = font.plainSubstrByWidth(Component.translatable(
            "coloniestrivia.logistics.cancel").getString(), width - 4);
        graphics.drawString(font, confirm,
            confirmX + (width - font.width(confirm)) / 2, buttonY + 3,
            dirty ? TEXT : HINT, false);
        graphics.drawString(font, cancel,
            cancelX + (width - font.width(cancel)) / 2, buttonY + 3, TEXT, false);
    }

    private static void renderRight(GuiGraphics graphics, Font font, Layout layout) {
        int x = layout.rightX;
        int y = layout.y;
        int w = layout.rightW;
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.logistics.future.title").getString(), w - 12),
            x + 6, y + 4, TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.logistics.future.subtitle").getString(), w - 12),
            x + 6, y + 13, HINT, false);
        int boxY = y + 34;
        graphics.fill(x + 6, boxY, x + w - 6, boxY + 70, 0xFF141426);
        drawBorder(graphics, x + 6, boxY, w - 12, 70, BORDER);
        drawWrapped(graphics, font, Component.translatable(
            "coloniestrivia.logistics.future.body").getString(), x + 11, boxY + 7, w - 22, HINT);
    }

    private static void drawSlotText(
        GuiGraphics graphics, Font font, int x, int rowY, int width, SlotEntry entry
    ) {
        graphics.drawString(font, font.plainSubstrByWidth(entry.label(), width),
            x, rowY + 3, TEXT, false);
        SlotRule rule = currentRuleForEntry(entry);
        String value;
        int color;
        if (MIXED.equals(rule.mode())) {
            value = Component.translatable("coloniestrivia.logistics.mixed").getString();
            color = MIXED_COLOR;
        } else if (rule == null || LogisticsRules.AUTO.equals(rule.mode())) {
            value = Component.translatable("coloniestrivia.logistics.mode.auto_short").getString();
            color = HINT;
        } else if (LogisticsRules.NONE.equals(rule.mode())) {
            value = Component.translatable("coloniestrivia.logistics.mode.none_short").getString();
            color = 0xFFFFC857;
        } else {
            ItemStack stack = itemStack(rule.item());
            value = stack == null ? LogisticsRules.shortItemName(rule.item())
                : stack.getHoverName().getString();
            color = EXACT;
        }
        graphics.drawString(font, font.plainSubstrByWidth(value, width),
            x, rowY + 12, color, false);
    }

    private static void drawModeButton(
        GuiGraphics graphics, Font font, int x, int y, int width, Component label,
        boolean selected, int mouseX, int mouseY
    ) {
        boolean hovered = inRect(mouseX, mouseY, x, y, width, 14);
        graphics.fill(x, y, x + width, y + 14, selected ? SELECTED : hovered ? HOVER : ROW);
        drawBorder(graphics, x, y, width, 14, selected ? ACCENT : BORDER);
        String text = font.plainSubstrByWidth(label.getString(), width - 4);
        graphics.drawString(font, text, x + (width - font.width(text)) / 2, y + 3,
            selected ? TEXT : HINT, false);
    }

    private static void drawPager(
        GuiGraphics graphics, Font font, CenterMetrics cm, int pageCount,
        int mouseX, int mouseY
    ) {
        int y = cm.bottomY;
        boolean prevHovered = inRect(mouseX, mouseY, cm.itemX + 2, y, 18, 14);
        boolean nextHovered = inRect(mouseX, mouseY, cm.itemX + cm.itemW - 20, y, 18, 14);
        graphics.fill(cm.itemX + 2, y, cm.itemX + 20, y + 14, prevHovered ? HOVER : ROW);
        graphics.fill(cm.itemX + cm.itemW - 20, y, cm.itemX + cm.itemW - 2, y + 14,
            nextHovered ? HOVER : ROW);
        drawBorder(graphics, cm.itemX + 2, y, 18, 14, BORDER);
        drawBorder(graphics, cm.itemX + cm.itemW - 20, y, 18, 14, BORDER);
        String prev = "<";
        String next = ">";
        graphics.drawString(font, prev, cm.itemX + 11 - font.width(prev) / 2, y + 3, TEXT, false);
        graphics.drawString(font, next, cm.itemX + cm.itemW - 11 - font.width(next) / 2,
            y + 3, TEXT, false);
        String indicator = (page + 1) + "/" + pageCount;
        graphics.drawString(font, indicator,
            cm.itemX + (cm.itemW - font.width(indicator)) / 2, y + 3, HINT, false);
    }

    private static void drawPanel(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, BG);
        drawBorder(graphics, x, y, w, h, BORDER);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawError(GuiGraphics graphics, Font font, Layout layout) {
        if (!error.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(
                Component.translatable(error).getString(), layout.centerW - 16),
                layout.centerX + 8, layout.y + layout.height - 30, ERROR, false);
        }
    }

    private static void drawWrapped(
        GuiGraphics graphics, Font font, String text, int x, int y, int width, int color
    ) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                lines.add(line.toString());
                line.setLength(0);
                continue;
            }
            if (font.width(line.toString() + c) > width && line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(c);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), x, y + i * 10, color, false);
        }
    }

    // ------------------------------------------------------------------
    // Icons, names and item list caches
    // ------------------------------------------------------------------

    private static ItemStack buildingStack(String buildingType) {
        BuildingEntry entry = switch (buildingType) {
            case LogisticsRules.GUARD_TOWER -> ModBuildings.guardTower.get();
            case LogisticsRules.BARRACKS_TOWER -> ModBuildings.barracksTower.get();
            case LogisticsRules.GATE_HOUSE -> ModBuildings.gateHouse.get();
            case LogisticsRules.STABLE -> ModBuildings.stable.get();
            default -> null;
        };
        return entry == null || entry.getBuildingBlock() == null ? ItemStack.EMPTY
            : new ItemStack(entry.getBuildingBlock().asItem());
    }

    private static String jobTranslationKey(String jobId) {
        JobEntry entry = switch (jobId) {
            case LogisticsRules.JOB_KNIGHT -> ModJobs.knight.get();
            case LogisticsRules.JOB_HUSCARL -> ModJobs.huscarl.get();
            case LogisticsRules.JOB_RANGER -> ModJobs.archer.get();
            case LogisticsRules.JOB_MARKSMAN -> ModJobs.marksman.get();
            case LogisticsRules.JOB_DRUID -> ModJobs.druid.get();
            case LogisticsRules.JOB_CAVALRY -> ModJobs.cavalry.get();
            default -> null;
        };
        return entry == null ? "" : entry.getTranslationKey();
    }

    private static String weaponTag(ItemStack stack) {
        Boolean twoHanded = LogisticsService.twoHanded(stack);
        if (twoHanded == null) {
            return "";
        }
        return Component.translatable(twoHanded
            ? "coloniestrivia.logistics.two_handed"
            : "coloniestrivia.logistics.one_handed").getString();
    }

    private static boolean isArmorSlot(String ruleSlot) {
        return LogisticsRules.HEAD.equals(ruleSlot) || LogisticsRules.CHEST.equals(ruleSlot)
            || LogisticsRules.LEGS.equals(ruleSlot) || LogisticsRules.FEET.equals(ruleSlot);
    }

    private static EquipmentSlot equipmentSlotFor(String ruleSlot) {
        return switch (ruleSlot) {
            case LogisticsRules.HEAD -> EquipmentSlot.HEAD;
            case LogisticsRules.CHEST -> EquipmentSlot.CHEST;
            case LogisticsRules.LEGS -> EquipmentSlot.LEGS;
            case LogisticsRules.FEET -> EquipmentSlot.FEET;
            case LogisticsRules.OFFHAND -> EquipmentSlot.OFFHAND;
            default -> EquipmentSlot.MAINHAND;
        };
    }

    private static EquipmentTypeEntry equipmentTypeFor(SlotEntry entry) {
        return switch (entry.ruleSlot()) {
            case LogisticsRules.HEAD -> ModEquipmentTypes.helmet.get();
            case LogisticsRules.CHEST -> ModEquipmentTypes.chestplate.get();
            case LogisticsRules.LEGS -> ModEquipmentTypes.leggings.get();
            case LogisticsRules.FEET -> ModEquipmentTypes.boots.get();
            case LogisticsRules.OFFHAND -> ModEquipmentTypes.shield.get();
            case LogisticsRules.MAINHAND -> {
                String job = entry.job();
                if (LogisticsRules.JOB_RANGER.equals(job)) {
                    yield ModEquipmentTypes.bow.get();
                }
                if (LogisticsRules.JOB_MARKSMAN.equals(job)) {
                    yield ModEquipmentTypes.crossbow.get();
                }
                if (LogisticsRules.JOB_CAVALRY.equals(job)) {
                    yield CavalryEquipmentTypes.get();
                }
                yield ModEquipmentTypes.sword.get();
            }
            default -> null;
        };
    }

    private static int equipmentLevel(SlotEntry entry, ItemStack stack) {
        EquipmentTypeEntry type = equipmentTypeFor(entry);
        int level = type == null ? -1 : type.getMiningLevel(stack);
        if (level < 0 && isArmorSlot(entry.ruleSlot())) {
            level = ItemStackUtils.getArmorLevel(stack);
        }
        return level;
    }

    private static String gradeTag(SlotEntry entry, ItemStack stack) {
        int level = equipmentLevel(entry, stack);
        return level < 0 ? "T?" : "T" + level;
    }

    /** MineColonies grade wording for the item's real equipment level, or empty if unknown. */
    private static String gradeName(SlotEntry entry, ItemStack stack) {
        int level = equipmentLevel(entry, stack);
        if (level < 0) {
            return "";
        }
        if (isArmorSlot(entry.ruleSlot())) {
            if (level <= 1) {
                return Component.translatable("com.minecolonies.coremod.armorlevel.0").getString()
                    + "/" + Component.translatable(
                    "com.minecolonies.coremod.armorlevel.1").getString();
            }
            int key = Math.min(4, level - 1);
            return Component.translatable("com.minecolonies.coremod.armorlevel." + key).getString();
        }
        return ItemStackUtils.swapToolGrade(level).getString();
    }

    private static double attributeAmount(
        ItemStack stack, Holder<Attribute> attribute, EquipmentSlot slot
    ) {
        double[] value = {0.0D};
        stack.forEachModifier(slot, (attr, modifier) -> {
            if (attr.value() == attribute.value()
                && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                value[0] += modifier.amount();
            }
        });
        return value[0];
    }

    private static double sortValue(SlotEntry entry, ItemStack stack) {
        if (isArmorSlot(entry.ruleSlot())) {
            EquipmentSlot slot = equipmentSlotFor(entry.ruleSlot());
            return attributeAmount(stack, Attributes.ARMOR, slot)
                + attributeAmount(stack, Attributes.ARMOR_TOUGHNESS, slot) * 4.0D;
        }
        if (LogisticsRules.MAINHAND.equals(entry.ruleSlot())) {
            double attack = attributeAmount(stack, Attributes.ATTACK_DAMAGE, EquipmentSlot.MAINHAND);
            if (attack > 0.0D) {
                return attack;
            }
        }
        return equipmentLevel(entry, stack);
    }

    private static int tierFor(SlotEntry entry, ItemStack stack) {
        int level = equipmentLevel(entry, stack);
        if (level < 0) {
            // Requirement: unclassifiable weapons are grouped as Tier 0.
            return 0;
        }
        return Math.min(5, level);
    }

    private static int buildingLevelEquivalent(IBuildingView building) {
        if (building == null || building.getBuildingType() == null) {
            return 0;
        }
        if (building.getBuildingType() == ModBuildings.gateHouse.get()) {
            return switch (building.getBuildingLevel()) {
                case 1 -> 1;
                case 2 -> 3;
                case 3 -> 5;
                default -> 0;
            };
        }
        return building.getBuildingLevel();
    }

    private static int maxArmorLevel(IBuildingView building) {
        int equivalent = buildingLevelEquivalent(building);
        return switch (equivalent) {
            case 1 -> 1;
            case 2 -> 2;
            case 3 -> 3;
            case 4 -> 4;
            default -> equivalent >= 5 ? Integer.MAX_VALUE : 0;
        };
    }

    private static int maxWeaponLevel(IBuildingView building) {
        if (building == null || building.getBuildingType() == null) {
            return 0;
        }
        if (building.getBuildingType() == ModBuildings.gateHouse.get()) {
            if (building.getBuildingLevel() >= building.getBuildingMaxLevel()) {
                return Integer.MAX_VALUE;
            }
            return Math.max(1, buildingLevelEquivalent(building));
        }
        if (building.getBuildingLevel() >= building.getBuildingMaxLevel()) {
            return Integer.MAX_VALUE;
        }
        return Math.max(1, building.getBuildingLevel());
    }

    private static int blockedBuildingCount(
        SlotEntry entry, int tier, IColonyView colony
    ) {
        if (entry == null || colony == null || colony.getClientBuildingManager() == null) {
            return 0;
        }
        Set<String> relevantTypes = new LinkedHashSet<>();
        for (Target target : entry.targets()) {
            relevantTypes.add(target.buildingType());
        }
        boolean armor = isArmorSlot(entry.ruleSlot());
        int blocked = 0;
        for (IBuildingView building
            : colony.getClientBuildingManager().getBuildings().values()) {
            if (building == null || building.getBuildingType() == null) {
                continue;
            }
            if (!relevantTypes.contains(
                building.getBuildingType().getRegistryName().toString())) {
                continue;
            }
            int max = armor ? maxArmorLevel(building) : maxWeaponLevel(building);
            if (tier > max) {
                blocked++;
            }
        }
        return blocked;
    }

    private static List<ItemDisplayRow> buildDisplayRows(
        SlotEntry entry, IColonyView colony
    ) {
        List<ItemDisplayRow> rows = new ArrayList<>();
        if (entry == null) {
            return rows;
        }
        if (LogisticsRules.CONSUMABLE.equals(entry.ruleSlot())) {
            String query = searchQuery().trim().toLowerCase(Locale.ROOT);
            for (Consumables.Option option : Consumables.options()) {
                ItemStack stack = option.stack();
                String name = stack.getHoverName().getString();
                if (!query.isEmpty()
                    && !PinyinSearch.matches(name, option.potionId(), query)) {
                    continue;
                }
                rows.add(new ItemDisplayRow(false, 0, stack, 0, option.rule()));
            }
            return rows;
        }
        Map<Integer, List<Item>> byTier = new HashMap<>();
        for (Item item : filteredItems) {
            int tier = tierFor(entry, new ItemStack(item));
            byTier.computeIfAbsent(tier, ignored -> new ArrayList<>()).add(item);
        }
        for (int tier = 5; tier >= 0; tier--) {
            List<Item> items = byTier.get(tier);
            if (items == null || items.isEmpty()) {
                continue;
            }
            int blocked = blockedBuildingCount(entry, tier, colony);
            rows.add(new ItemDisplayRow(true, tier, null, blocked, null));
            items.sort((first, second) -> {
                ItemStack firstStack = new ItemStack(first);
                ItemStack secondStack = new ItemStack(second);
                int result = Double.compare(
                    sortValue(entry, secondStack), sortValue(entry, firstStack));
                if (result != 0) {
                    return result;
                }
                result = Integer.compare(
                    equipmentLevel(entry, secondStack), equipmentLevel(entry, firstStack));
                if (result != 0) {
                    return result;
                }
                return BuiltInRegistries.ITEM.getKey(first).toString()
                    .compareTo(BuiltInRegistries.ITEM.getKey(second).toString());
            });
            for (Item item : items) {
                rows.add(new ItemDisplayRow(false, tier, new ItemStack(item), blocked,
                    BuiltInRegistries.ITEM.getKey(item).toString()));
            }
        }
        return rows;
    }

    private static EditBox searchBox() {
        if (searchBox == null) {
            searchBox = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 14,
                Component.translatable("coloniestrivia.logistics.search"));
            searchBox.setBordered(true);
            searchBox.setMaxLength(64);
            searchBox.setHint(Component.translatable("coloniestrivia.logistics.search.hint"));
            searchBox.setResponder(value -> {
                page = 0;
                filteredKey = "";
            });
        }
        return searchBox;
    }

    private static String searchQuery() {
        return searchBox == null ? "" : searchBox.getValue();
    }

    private static void clearSearch() {
        if (searchBox != null) {
            searchBox.setValue("");
        }
    }

    private static void ensureItems() {
        List<SlotEntry> entries = slotEntries();
        ensureSlotSelection(entries);
        SlotEntry entry = selectedSlotEntry(entries);
        String key = selectedSlotId + "|" + (entry == null ? "" : entry.job())
            + "|" + (entry == null ? "" : entry.ruleSlot());
        if (key.equals(cacheKey)) {
            return;
        }
        cacheKey = key;
        if (entry == null) {
            cachedItems = List.of();
            filteredKey = "";
            return;
        }
        if (LogisticsRules.CONSUMABLE.equals(entry.ruleSlot())) {
            cachedItems = List.of();
            filteredItems = List.of();
            filteredKey = "";
            return;
        }
        String filterJob = entry.job();
        if (filterJob == null) {
            filterJob = selectedJobs.isEmpty() ? LogisticsRules.JOB_KNIGHT
                : selectedJobs.iterator().next();
        }
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (RomanAntiquityHiddenItems.isHidden(item)) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty()) {
                continue;
            }
            if (LogisticsService.isAllowedForSlot(filterJob, entry.ruleSlot(), stack)) {
                items.add(item);
            }
        }
        items.sort((first, second) -> {
            ItemStack firstStack = new ItemStack(first);
            ItemStack secondStack = new ItemStack(second);
            int result = Double.compare(
                sortValue(entry, firstStack), sortValue(entry, secondStack));
            if (result != 0) {
                return result;
            }
            result = Integer.compare(
                equipmentLevel(entry, firstStack), equipmentLevel(entry, secondStack));
            if (result != 0) {
                return result;
            }
            return BuiltInRegistries.ITEM.getKey(first).toString()
                .compareTo(BuiltInRegistries.ITEM.getKey(second).toString());
        });
        cachedItems = items;
        filteredKey = "";
    }

    private static void ensureFiltered() {
        ensureItems();
        String key = cacheKey + "|" + searchQuery();
        if (key.equals(filteredKey)) {
            return;
        }
        filteredKey = key;
        String query = searchQuery().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            filteredItems = cachedItems;
            return;
        }
        List<Item> result = new ArrayList<>();
        for (Item item : cachedItems) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString().toLowerCase(Locale.ROOT);
            String name = new ItemStack(item).getHoverName().getString();
            if (PinyinSearch.matches(name, id, query)) {
                result.add(item);
            }
        }
        filteredItems = result;
    }

    private static int pageCount(int rows, int totalRows) {
        return Math.max(1, (totalRows + rows - 1) / rows);
    }

    private static void clampPage(int pageCount) {
        if (page >= pageCount) {
            page = pageCount - 1;
        }
        if (page < 0) {
            page = 0;
        }
    }

    // ------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------

    public static boolean handleCharTyped(char character, int modifiers) {
        if (!bothSelected() || selectedSlotId == null || Character.isISOControl(character)) {
            return false;
        }
        searchBox().charTyped(character, modifiers);
        return true;
    }

    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (!bothSelected() || selectedSlotId == null) {
            return false;
        }
        if (key == 256) {
            // Escape is owned by BuildPlanner so it can exit Logistics mode.
            return false;
        }
        searchBox().keyPressed(key, scanCode, modifiers);
        // While a slot is selected the panel owns keyboard letters for its search box, so
        // MapScreen hotkeys (inventory, etc.) must not close the map mid-typing.
        return true;
    }

    public static boolean mouseScrolled(
        MapScreen screen, double mouseX, double mouseY, double scrollY
    ) {
        Layout layout = layout(screen);
        if (!isOver(screen, mouseX, mouseY)) {
            return false;
        }
        if (bothSelected()) {
            CenterMetrics cm = centerMetrics(layout);
            List<SlotEntry> entries = slotEntries();
            ensureSlotSelection(entries);
            if (inRect(mouseX, mouseY, layout.centerX + 6, cm.contentTop, cm.slotW,
                Math.max(0, cm.slotBottom - cm.contentTop))) {
                int maxScroll = Math.max(0, entries.size() - cm.slotVisibleRows);
                if (scrollY != 0.0D) {
                    slotScroll = Math.max(0, Math.min(maxScroll,
                        slotScroll + (scrollY > 0.0D ? -1 : 1)));
                }
                return true;
            }
            SlotEntry scrollEntry = selectedSlotEntry(entries);
            if (scrollEntry != null
                && inRect(mouseX, mouseY, cm.itemX, cm.listTop, cm.itemW,
                    Math.max(0, cm.bottomY - cm.listTop))) {
                ensureFiltered();
                List<ItemDisplayRow> displayRows = buildDisplayRows(
                    scrollEntry, colonyView());
                int count = pageCount(cm.rows, displayRows.size());
                if (scrollY != 0.0D) {
                    page = Math.max(0, Math.min(count - 1,
                        page + (scrollY > 0.0D ? -1 : 1)));
                }
            }
        }
        return true;
    }

    public static boolean mouseClicked(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        Layout layout = layout(screen);
        if (!isOver(screen, mouseX, mouseY)) {
            return false;
        }
        if (button != 0) {
            return true;
        }
        if (colonyId < 0) {
            return true;
        }
        if (inRect(mouseX, mouseY, layout.leftX, layout.y, layout.leftW, layout.height)) {
            int cx = layout.leftX + 6;
            int iconSize = leftIconSize(layout);
            int iconsTop = leftIconsTop(layout);
            for (int i = 0; i < LogisticsRules.BUILDING_TYPES.size(); i++) {
                int bx = cx + i * (iconSize + 3);
                if (inRect(mouseX, mouseY, bx, iconsTop, iconSize, iconSize)) {
                    selectBuilding(LogisticsRules.BUILDING_TYPES.get(i));
                    return true;
                }
            }
            int jobsTop = leftJobsTop(layout);
            for (int i = 0; i < LogisticsRules.ALL_JOBS.size(); i++) {
                int rowY = jobsTop + i * (JOB_ROW_HEIGHT + 1);
                if (inRect(mouseX, mouseY, cx, rowY, layout.leftW - 12, JOB_ROW_HEIGHT)) {
                    selectJob(LogisticsRules.ALL_JOBS.get(i));
                    return true;
                }
            }
            return true;
        }
        if (inRect(mouseX, mouseY, layout.centerX, layout.y, layout.centerW, layout.height)) {
            CenterMetrics cm = centerMetrics(layout);
            int buttonWidth = actionButtonWidth(cm);
            int buttonY = actionButtonY(layout);
            if (inRect(mouseX, mouseY, layout.centerX + 6, buttonY, buttonWidth, 14)) {
                confirmDraft();
                return true;
            }
            if (inRect(mouseX, mouseY, layout.centerX + 6 + buttonWidth + 4, buttonY,
                buttonWidth, 14)) {
                cancelDraft();
                return true;
            }
            if (!bothSelected()) {
                return true;
            }
            List<SlotEntry> entries = slotEntries();
            ensureSlotSelection(entries);
            SlotEntry selectedEntry = selectedSlotEntry(entries);
            if (selectedEntry == null) {
                return true;
            }
            if (inRect(mouseX, mouseY, layout.centerX + 6, cm.contentTop, cm.slotW,
                Math.max(0, cm.slotBottom - cm.contentTop))) {
                int row = (int) ((mouseY - cm.contentTop) / SLOT_ROW_STEP);
                int index = slotScroll + row;
                if (row >= 0 && row < cm.slotVisibleRows && index >= 0
                    && index < entries.size()) {
                    String id = entries.get(index).id();
                    if (!id.equals(selectedSlotId)) {
                        selectedSlotId = id;
                        clearSearch();
                        page = 0;
                        cacheKey = "";
                        filteredKey = "";
                    }
                }
                return true;
            }
            int optionWidth = Math.max(24, (cm.itemW - 4) / 2);
            if (inRect(mouseX, mouseY, cm.itemX, cm.optionY, optionWidth, 14)) {
                applyRuleToEntry(selectedEntry, LogisticsRules.AUTO, "");
                return true;
            }
            if (inRect(mouseX, mouseY, cm.itemX + optionWidth + 4, cm.optionY,
                optionWidth, 14)) {
                applyRuleToEntry(selectedEntry, LogisticsRules.NONE, "");
                return true;
            }
            if (inRect(mouseX, mouseY, cm.itemX, cm.searchY, cm.itemW, 14)) {
                EditBox box = searchBox();
                box.mouseClicked(mouseX, mouseY, button);
                box.setFocused(true);
                return true;
            }
            ensureFiltered();
            List<ItemDisplayRow> displayRows = buildDisplayRows(
                selectedEntry, colonyView());
            int count = pageCount(cm.rows, displayRows.size());
            if (count > 1 && mouseY >= cm.bottomY && mouseY < cm.bottomY + 14) {
                if (inRect(mouseX, mouseY, cm.itemX + 2, cm.bottomY, 18, 14)) {
                    page = Math.max(0, page - 1);
                    return true;
                }
                if (inRect(mouseX, mouseY, cm.itemX + cm.itemW - 20, cm.bottomY, 18, 14)) {
                    page = Math.min(count - 1, page + 1);
                    return true;
                }
            }
            if (mouseY >= cm.listTop && mouseY < cm.bottomY
                && mouseX >= cm.itemX && mouseX < cm.itemX + cm.itemW) {
                int row = (int) ((mouseY - cm.listTop) / ROW_HEIGHT);
                int index = page * cm.rows + row;
                if (row >= 0 && row < cm.rows && index >= 0
                    && index < displayRows.size() && !displayRows.get(index).header()) {
                    ItemDisplayRow displayRow = displayRows.get(index);
                    applyRuleToEntry(selectedEntry, LogisticsRules.EXACT,
                        displayRow.ruleValue());
                }
            }
            return true;
        }
        return true;
    }
}
