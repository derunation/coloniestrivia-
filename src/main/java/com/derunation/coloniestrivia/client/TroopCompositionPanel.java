package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.guard.TroopCompositionService.Entry;
import com.derunation.coloniestrivia.network.RemoteTroopCompositionRequestMessage;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.core.colony.buildings.AbstractBuildingGuards;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.modules.settings.BoolSetting;
import dev.diorama.MapScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The centered Troop Composition middle menu opened from Recruit's AUTO button.
 *
 * <p>The page fills the horizontal space between Recruit's left and right menus and uses the shared
 * side-panel maximum height. One group represents a building type (marked with its building icon)
 * and edits apply to every selected building of that type. Its guard slots are stacked vertically,
 * each dropdown filling the middle menu's inner width, with scrolling when all groups do not fit.
 * The three group thresholds and the Hire trainees checkbox are page-wide and are applied to every
 * listed building on Confirm.</p>
 */
public final class TroopCompositionPanel {
    private static final int BG = 0xE6101024;
    private static final int BORDER = 0xFF5A5A7A;
    private static final int TEXT = 0xFFE4E4F4;
    private static final int HINT = 0xFF9A9AB0;
    private static final int SELECTED = 0xFF2E4A8A;
    private static final int HOVER = 0xFF3A3A5A;
    private static final int ROW = 0xFF1C1C32;
    private static final int DISABLED_BG = 0xFF151520;
    private static final int DISABLED_TEXT = 0xFF67677C;
    private static final int ERROR = 0xFFFF6A6A;
    private static final int ROW_HEIGHT = 22;
    private static final int OPTION_HEIGHT = 14;
    private static final int GROUP_HEADER_HEIGHT = 18;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_GAP = 2;
    private static final int SCROLL_STEP = ROW_HEIGHT;
    private static final int POPUP_LEFT_INDENT = 20;
    private static final int THRESHOLD_HEIGHT = 14;
    private static final int CHECKBOX_SIZE = 12;
    private static final int PANEL_GAP = 6;
    private static final String[] THRESHOLD_LABEL_KEYS = {
        "coloniestrivia.troop.threshold.knight",
        "coloniestrivia.troop.threshold.archer",
        "coloniestrivia.troop.threshold.druid"
    };
    private static final String[] THRESHOLD_TOOLTIP_KEYS = {
        "coloniestrivia.troop.threshold.knight.tooltip",
        "coloniestrivia.troop.threshold.archer.tooltip",
        "coloniestrivia.troop.threshold.druid.tooltip"
    };

    private record BuildingRef(int colonyId, BlockPos pos, String typeId) {
    }

    private record TypeRow(
        String typeId, Component name, ItemStack icon, int maxSlots, List<String> allowedJobs
    ) {
    }

    private record Layout(
        int x, int y, int w, int h, int margin, int titleY, int thresholdTitleY,
        int controlsY, int rowsTop, int rowsBottom, int confirmX, int cancelX,
        int buttonY, int buttonW, int buttonH
    ) {
    }

    private record ThresholdLayout(
        int height, int boxW, int[] labelX, int[] labelY, int[] labelW,
        int[] boxX, int[] boxY, int checkX, int checkY,
        int checkLabelX, int checkLabelW
    ) {
    }

    private record DismissDialogLayout(
        int x, int y, int w, int h, int buttonY, int buttonW, int buttonH,
        int yesX, int noX
    ) {
    }

    private static boolean open;
    private static final Set<Integer> colonyIds = new LinkedHashSet<>();
    private static final Set<Integer> loadingColonies = new HashSet<>();
    private static final Set<Integer> savingColonies = new HashSet<>();
    private static final Map<Integer, List<Entry>> loadedByColony = new HashMap<>();
    private static List<BuildingRef> buildingRefs = List.of();
    private static List<TypeRow> typeRows = List.of();
    private static final Map<String, List<String>> draft = new HashMap<>();
    private static boolean loading;
    private static boolean saving;
    private static boolean previewing;
    private static boolean awaitingDismissalChoice;
    private static int previewConflictCount;
    private static final Set<Integer> previewColonies = new HashSet<>();
    private static final Map<Integer, List<Entry>> pendingSave = new LinkedHashMap<>();
    private static boolean hireTrainees;
    private static boolean defaultHireTrainees = true;
    private static String errorKey = "";
    private static int dropdownRow = -1;
    private static int dropdownSlot = -1;
    private static int scroll;
    private static boolean draggingScrollbar;
    private static EditBox knightThresholdBox;
    private static EditBox archerThresholdBox;
    private static EditBox druidThresholdBox;
    private static EditBox editingBox;

    private TroopCompositionPanel() {
    }

    public static boolean isOpen() {
        return open;
    }

    public static void open(List<MapIcon> entries) {
        close();
        LinkedHashMap<String, TypeRow> types = new LinkedHashMap<>();
        List<BuildingRef> refs = new ArrayList<>();
        boolean allTrainees = true;
        if (entries != null) {
            for (MapIcon marker : entries) {
                if (marker == null || marker.kind() != MapIcon.Kind.HUT) {
                    continue;
                }
                IBuildingView building = IconLookup.building(marker);
                if (building == null || building.getBuildingType() == null
                    || building.getColony() == null) {
                    continue;
                }
                ResourceLocation type = building.getBuildingType().getRegistryName();
                int max = TroopCompositionService.maxSlots(type);
                List<String> allowed = TroopCompositionService.allowedJobs(type);
                if (max <= 0 || allowed.isEmpty()) {
                    continue;
                }
                int colonyId = building.getColony().getID();
                BlockPos pos = building.getPosition().immutable();
                boolean duplicate = false;
                for (BuildingRef ref : refs) {
                    if (ref.colonyId() == colonyId && ref.pos().equals(pos)) {
                        duplicate = true;
                        break;
                    }
                }
                if (duplicate) {
                    continue;
                }
                refs.add(new BuildingRef(colonyId, pos, type.toString()));
                colonyIds.add(colonyId);
                allTrainees &= readHireTrainees(building);
                if (types.containsKey(type.toString())) {
                    continue;
                }
                ItemStack icon = marker.icon().isEmpty()
                    ? ItemStack.EMPTY : marker.icon().copy();
                if (icon.isEmpty() && building.getBuildingType().getBuildingBlock() != null) {
                    icon = new ItemStack(building.getBuildingType().getBuildingBlock().asItem());
                }
                types.put(type.toString(), new TypeRow(
                    type.toString(),
                    Component.translatable(building.getBuildingDisplayName()),
                    icon, max, allowed
                ));
            }
        }
        buildingRefs = List.copyOf(refs);
        List<TypeRow> sorted = new ArrayList<>(types.values());
        sorted.sort(Comparator.comparingInt(row -> typeOrder(row.typeId())));
        typeRows = List.copyOf(sorted);
        draft.clear();
        for (TypeRow row : typeRows) {
            draft.put(row.typeId(), autoSlots(row.maxSlots()));
        }
        defaultHireTrainees = !buildingRefs.isEmpty() && allTrainees;
        hireTrainees = defaultHireTrainees;
        open = true;
        loading = !buildingRefs.isEmpty();
        saving = false;
        errorKey = "";
        dropdownRow = -1;
        dropdownSlot = -1;
        scroll = 0;
        draggingScrollbar = false;
        editingBox = null;
        ensureBoxes();
        setThresholds(0, 0, 0);
        if (loading) {
            loadingColonies.addAll(colonyIds);
            for (int id : colonyIds) {
                new RemoteTroopCompositionRequestMessage(
                    id, TroopCompositionService.ACTION_LOAD, List.of()).sendToServer();
            }
        }
    }

    public static void close() {
        open = false;
        loading = false;
        saving = false;
        previewing = false;
        awaitingDismissalChoice = false;
        previewConflictCount = 0;
        loadingColonies.clear();
        savingColonies.clear();
        previewColonies.clear();
        pendingSave.clear();
        loadedByColony.clear();
        colonyIds.clear();
        buildingRefs = List.of();
        typeRows = List.of();
        draft.clear();
        dropdownRow = -1;
        dropdownSlot = -1;
        scroll = 0;
        draggingScrollbar = false;
        editingBox = null;
        if (knightThresholdBox != null) {
            knightThresholdBox.setFocused(false);
        }
        if (archerThresholdBox != null) {
            archerThresholdBox.setFocused(false);
        }
        if (druidThresholdBox != null) {
            druidThresholdBox.setFocused(false);
        }
    }

    private static boolean readHireTrainees(IBuildingView building) {
        SettingsModuleView settings = building.getModuleViewByType(SettingsModuleView.class);
        if (settings == null) {
            return true;
        }
        BoolSetting setting = settings.getSetting(AbstractBuildingGuards.HIRE_TRAINEE);
        return setting == null || setting.getValue();
    }

    private static int typeOrder(String typeId) {
        return switch (typeId) {
            case TroopCompositionService.BARRACKS_TOWER -> 0;
            case TroopCompositionService.GUARD_TOWER -> 1;
            case TroopCompositionService.GATE_HOUSE -> 2;
            case TroopCompositionService.STABLE -> 3;
            default -> 99;
        };
    }

    private static List<String> autoSlots(int count) {
        List<String> slots = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            slots.add(TroopCompositionService.AUTO);
        }
        return slots;
    }

    private static void ensureBoxes() {
        if (knightThresholdBox != null) {
            return;
        }
        knightThresholdBox = thresholdBox();
        archerThresholdBox = thresholdBox();
        druidThresholdBox = thresholdBox();
    }

    private static EditBox thresholdBox() {
        EditBox box = new EditBox(Minecraft.getInstance().font, 0, 0, 40, THRESHOLD_HEIGHT,
            Component.translatable("coloniestrivia.troop.title"));
        box.setBordered(true);
        box.setMaxLength(3);
        box.setFilter(value -> value.matches("\\d{0,3}"));
        box.setValue("0");
        box.setHint(Component.literal("0"));
        return box;
    }

    private static void setThresholds(int knight, int archer, int druid) {
        ensureBoxes();
        knightThresholdBox.setValue(Integer.toString(knight));
        archerThresholdBox.setValue(Integer.toString(archer));
        druidThresholdBox.setValue(Integer.toString(druid));
    }

    public static void handleState(
        int stateColonyId, String error, List<Entry> entries, boolean preview, int conflictCount
    ) {
        if (!open) {
            return;
        }
        if (previewing && previewColonies.remove(stateColonyId)) {
            if (error != null && !error.isEmpty()) {
                previewing = false;
                previewColonies.clear();
                pendingSave.clear();
                previewConflictCount = 0;
                errorKey = error;
                return;
            }
            previewConflictCount += Math.max(0, conflictCount);
            if (!previewColonies.isEmpty()) {
                return;
            }
            previewing = false;
            if (previewConflictCount > 0) {
                awaitingDismissalChoice = true;
                return;
            }
            startSave(TroopCompositionService.ACTION_SAVE);
            return;
        }
        if (preview || awaitingDismissalChoice) {
            return;
        }
        if (loadingColonies.remove(stateColonyId)) {
            if (error != null && !error.isEmpty()) {
                loadingColonies.clear();
                loading = false;
                errorKey = error;
                return;
            }
            loadedByColony.put(stateColonyId,
                entries == null ? List.of() : List.copyOf(entries));
            if (loadingColonies.isEmpty()) {
                loading = false;
                applyLoadedState();
            }
            return;
        }
        if (savingColonies.remove(stateColonyId)) {
            if (error != null && !error.isEmpty()) {
                errorKey = error;
            }
            if (savingColonies.isEmpty()) {
                saving = false;
                if (errorKey == null || errorKey.isEmpty()) {
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.player != null) {
                        minecraft.player.displayClientMessage(
                            Component.translatable("coloniestrivia.troop.saved"), false);
                    }
                    close();
                }
            }
        }
    }

    private static void startSave(int action) {
        if (pendingSave.isEmpty()) {
            return;
        }
        Map<Integer, List<Entry>> groups = new LinkedHashMap<>(pendingSave);
        pendingSave.clear();
        savingColonies.clear();
        savingColonies.addAll(groups.keySet());
        previewing = false;
        awaitingDismissalChoice = false;
        previewConflictCount = 0;
        previewColonies.clear();
        saving = true;
        errorKey = "";
        for (Map.Entry<Integer, List<Entry>> group : groups.entrySet()) {
            new RemoteTroopCompositionRequestMessage(
                group.getKey(), action, group.getValue()).sendToServer();
        }
    }

    private static void chooseDismissal(boolean dismiss) {
        if (!awaitingDismissalChoice) {
            return;
        }
        awaitingDismissalChoice = false;
        startSave(dismiss ? TroopCompositionService.ACTION_SAVE_DISMISS
            : TroopCompositionService.ACTION_SAVE);
    }

    private static Entry findEntry(BuildingRef ref) {
        List<Entry> entries = loadedByColony.get(ref.colonyId());
        if (entries == null) {
            return null;
        }
        for (Entry entry : entries) {
            if (entry != null && ref.pos().equals(entry.pos())) {
                return entry;
            }
        }
        return null;
    }

    private static void applyLoadedState() {
        Entry thresholdSource = null;
        for (BuildingRef ref : buildingRefs) {
            thresholdSource = findEntry(ref);
            if (thresholdSource != null) {
                break;
            }
        }
        for (TypeRow row : typeRows) {
            Entry first = null;
            for (BuildingRef ref : buildingRefs) {
                if (!row.typeId().equals(ref.typeId())) {
                    continue;
                }
                Entry entry = findEntry(ref);
                if (entry != null) {
                    first = entry;
                    break;
                }
            }
            draft.put(row.typeId(), first == null
                ? autoSlots(row.maxSlots())
                : normalizeSlots(row, first.slots()));
        }
        if (thresholdSource != null) {
            setThresholds(thresholdSource.knightThreshold(),
                thresholdSource.archerThreshold(), thresholdSource.druidThreshold());
            hireTrainees = thresholdSource.hireTrainees();
        } else {
            setThresholds(0, 0, 0);
            hireTrainees = defaultHireTrainees;
        }
        errorKey = "";
    }

    private static List<String> normalizeSlots(TypeRow row, List<String> source) {
        List<String> slots = autoSlots(row.maxSlots());
        if (source == null) {
            return slots;
        }
        for (int i = 0; i < Math.min(slots.size(), source.size()); i++) {
            String slot = source.get(i);
            if (TroopCompositionService.AUTO.equals(slot)
                || row.allowedJobs().contains(slot)) {
                slots.set(i, slot);
            }
        }
        return slots;
    }

    private static List<String> currentSlots(TypeRow row) {
        return normalizeSlots(row, draft.get(row.typeId()));
    }

    private static TypeRow typeRow(String typeId) {
        for (TypeRow row : typeRows) {
            if (row.typeId().equals(typeId)) {
                return row;
            }
        }
        return null;
    }

    private static Layout layout(MapScreen screen) {
        int[] edges = BuildPlanner.troopCompositionSideBounds(screen);
        int left = edges[0] + PANEL_GAP;
        int right = edges[1] - PANEL_GAP;
        int x = left;
        int w = Math.max(0, right - left);
        int y = BuildPlanner.sidePanelTop();
        int h = BuildPlanner.sidePanelMaxHeight(screen);
        int margin = 8;
        int buttonW = Math.max(24, Math.min(92, (w - margin * 2 - 6) / 2));
        int buttonH = 14;
        int buttonY = y + h - 23;
        int controlsY = y + 35;
        ThresholdLayout thresholds = thresholdLayout(x + margin, controlsY,
            Math.max(0, w - margin * 2), font());
        int rowsTop = controlsY + thresholds.height() + 6;
        int rowsBottom = buttonY - 16;
        return new Layout(
            x, y, w, h, margin, y + 6, y + 22, controlsY, rowsTop, rowsBottom,
            x + margin, x + margin + buttonW + 6, buttonY, buttonW, buttonH
        );
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static ThresholdLayout thresholdLayout(
        int startX, int startY, int avail, Font font
    ) {
        int[] labelW = new int[3];
        int[] labelY = new int[3];
        int[] labelX = new int[3];
        int[] boxX = new int[3];
        int[] boxY = new int[3];
        int innerGap = 3;
        int itemGap = 6;
        int lineGap = 3;
        int boxW = Math.min(38, Math.max(18, avail - innerGap));
        int cursor = startX;
        int lineY = startY;
        boolean lineEmpty = true;
        for (int i = 0; i < 3; i++) {
            String label = Component.translatable(THRESHOLD_LABEL_KEYS[i]).getString();
            int natural = font.width(label);
            labelW[i] = Math.min(natural, Math.max(0, avail - innerGap - boxW));
            int itemWidth = labelW[i] + innerGap + boxW;
            if (!lineEmpty && cursor + itemWidth > startX + avail) {
                cursor = startX;
                lineY += THRESHOLD_HEIGHT + lineGap;
                lineEmpty = true;
            }
            labelX[i] = cursor;
            labelY[i] = lineY;
            boxX[i] = cursor + labelW[i] + innerGap;
            boxY[i] = lineY;
            cursor = boxX[i] + boxW + itemGap;
            lineEmpty = false;
        }
        String checkText = Component.translatable("coloniestrivia.troop.hire_trainees").getString();
        int checkLabelW = Math.min(font.width(checkText),
            Math.max(0, avail - CHECKBOX_SIZE - innerGap));
        int checkboxWidth = CHECKBOX_SIZE + innerGap + checkLabelW;
        if (!lineEmpty && cursor + checkboxWidth > startX + avail) {
            cursor = startX;
            lineY += THRESHOLD_HEIGHT + lineGap;
        }
        int checkX = cursor;
        int checkLabelX = checkX + CHECKBOX_SIZE + innerGap;
        return new ThresholdLayout(lineY + THRESHOLD_HEIGHT - startY, boxW,
            labelX, labelY, labelW, boxX, boxY, checkX, lineY, checkLabelX, checkLabelW);
    }

    private static ThresholdLayout thresholdLayout(Layout layout, Font font) {
        return thresholdLayout(layout.x() + layout.margin(), layout.controlsY(),
            Math.max(0, layout.w() - layout.margin() * 2), font);
    }

    private static void drawPanel(GuiGraphics graphics, Layout layout) {
        graphics.fill(layout.x(), layout.y(), layout.x() + layout.w(),
            layout.y() + layout.h(), BG);
        drawBorder(graphics, layout.x(), layout.y(), layout.w(), layout.h(), BORDER);
    }

    private static void drawBorder(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static boolean inRect(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private static int contentHeight() {
        int total = 0;
        for (TypeRow row : typeRows) {
            total += GROUP_HEADER_HEIGHT + row.maxSlots() * ROW_HEIGHT;
        }
        return total;
    }

    private static int listHeight(Layout layout) {
        return Math.max(0, layout.rowsBottom() - layout.rowsTop());
    }

    private static int maxScroll(Layout layout) {
        return Math.max(0, contentHeight() - listHeight(layout));
    }

    private static void clampScroll(Layout layout) {
        scroll = Math.max(0, Math.min(scroll, maxScroll(layout)));
    }

    private static int groupTop(Layout layout, int index) {
        int top = layout.rowsTop() - scroll;
        for (int i = 0; i < index && i < typeRows.size(); i++) {
            top += GROUP_HEADER_HEIGHT + typeRows.get(i).maxSlots() * ROW_HEIGHT;
        }
        return top;
    }

    private static boolean scrollable(Layout layout) {
        return maxScroll(layout) > 0;
    }

    private static int scrollbarSpace(Layout layout) {
        return scrollable(layout) ? SCROLLBAR_GAP + SCROLLBAR_WIDTH : 0;
    }

    private static int slotLeft(Layout layout) {
        return layout.x() + layout.margin();
    }

    private static int slotWidth(Layout layout) {
        return Math.max(1, layout.w() - layout.margin() * 2 - scrollbarSpace(layout));
    }

    private static int scrollbarTrackX(Layout layout) {
        return layout.x() + layout.w() - layout.margin() - SCROLLBAR_WIDTH;
    }

    private static int scrollThumbHeight(Layout layout) {
        int view = listHeight(layout);
        int total = Math.max(1, contentHeight());
        return Math.max(12, Math.min(view, view * view / total));
    }

    private static void scrollFromMouse(Layout layout, double mouseY) {
        int max = maxScroll(layout);
        if (max <= 0) {
            scroll = 0;
            return;
        }
        int view = listHeight(layout);
        int thumb = scrollThumbHeight(layout);
        int travel = Math.max(1, view - thumb);
        double fraction = (mouseY - layout.rowsTop() - thumb / 2.0D) / travel;
        fraction = Math.max(0.0D, Math.min(1.0D, fraction));
        scroll = (int) Math.round(fraction * max);
    }

    private static String jobLabel(String job) {
        if (TroopCompositionService.AUTO.equals(job)) {
            return Component.translatable("coloniestrivia.troop.auto").getString();
        }
        int separator = job.indexOf(':');
        String path = separator < 0 ? job : job.substring(separator + 1);
        return Component.translatable("coloniestrivia.job." + path).getString();
    }

    private static String errorText() {
        if (errorKey == null || errorKey.isEmpty()) {
            return "";
        }
        return errorKey.startsWith("coloniestrivia.")
            ? Component.translatable(errorKey).getString() : errorKey;
    }

    private static DismissDialogLayout dismissDialogLayout(MapScreen screen) {
        int w = Math.max(260, Math.min(380, screen.width - 24));
        int h = 96;
        int x = Math.max(0, (screen.width - w) / 2);
        int y = Math.max(0, (screen.height - h) / 2);
        int buttonW = Math.min(72, Math.max(48, (w - 24) / 4));
        int gap = 10;
        int total = buttonW * 2 + gap;
        int yesX = x + (w - total) / 2;
        int buttonY = y + h - 24;
        return new DismissDialogLayout(x, y, w, h, buttonY, buttonW, 14,
            yesX, yesX + buttonW + gap);
    }

    private static void renderDismissDialog(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY
    ) {
        DismissDialogLayout dialog = dismissDialogLayout(screen);
        Font font = font();
        graphics.fill(0, 0, screen.width, screen.height, 0x88000000);
        graphics.fill(dialog.x(), dialog.y(),
            dialog.x() + dialog.w(), dialog.y() + dialog.h(), BG);
        drawBorder(graphics, dialog.x(), dialog.y(), dialog.w(), dialog.h(), BORDER);
        int cx = dialog.x() + dialog.w() / 2;
        graphics.drawCenteredString(font,
            Component.translatable("coloniestrivia.troop.conflict.title"),
            cx, dialog.y() + 8, TEXT);
        String question = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.conflict.question").getString(),
            dialog.w() - 16);
        graphics.drawCenteredString(font, Component.literal(question),
            cx, dialog.y() + 24, TEXT);
        graphics.drawCenteredString(font,
            Component.translatable("coloniestrivia.troop.conflict.count", previewConflictCount),
            cx, dialog.y() + 38, TEXT);
        String note = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.conflict.note").getString(),
            dialog.w() - 16);
        graphics.drawCenteredString(font, Component.literal(note),
            cx, dialog.y() + 52, HINT);
        boolean yesHovered = inRect(mouseX, mouseY, dialog.yesX(), dialog.buttonY(),
            dialog.buttonW(), dialog.buttonH());
        boolean noHovered = inRect(mouseX, mouseY, dialog.noX(), dialog.buttonY(),
            dialog.buttonW(), dialog.buttonH());
        graphics.fill(dialog.yesX(), dialog.buttonY(), dialog.yesX() + dialog.buttonW(),
            dialog.buttonY() + dialog.buttonH(), yesHovered ? HOVER : SELECTED);
        drawBorder(graphics, dialog.yesX(), dialog.buttonY(), dialog.buttonW(),
            dialog.buttonH(), BORDER);
        graphics.fill(dialog.noX(), dialog.buttonY(), dialog.noX() + dialog.buttonW(),
            dialog.buttonY() + dialog.buttonH(), noHovered ? HOVER : ROW);
        drawBorder(graphics, dialog.noX(), dialog.buttonY(), dialog.buttonW(),
            dialog.buttonH(), BORDER);
        String yes = Component.translatable("coloniestrivia.troop.conflict.yes").getString();
        String no = Component.translatable("coloniestrivia.troop.conflict.no").getString();
        graphics.drawString(font, yes,
            dialog.yesX() + (dialog.buttonW() - font.width(yes)) / 2,
            dialog.buttonY() + 3, TEXT, false);
        graphics.drawString(font, no,
            dialog.noX() + (dialog.buttonW() - font.width(no)) / 2,
            dialog.buttonY() + 3, TEXT, false);
    }

    public static void render(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick
    ) {
        if (!open) {
            return;
        }
        Font font = font();
        Layout layout = layout(screen);
        drawPanel(graphics, layout);
        String title = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.title").getString(),
            Math.max(0, layout.w() - layout.margin() * 2));
        graphics.drawCenteredString(font, Component.literal(title),
            layout.x() + layout.w() / 2, layout.titleY(), TEXT);
        String thresholdTitle = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.threshold.title").getString(),
            Math.max(0, layout.w() - layout.margin() * 2));
        graphics.drawString(font, thresholdTitle,
            layout.x() + layout.margin(), layout.thresholdTitleY(), HINT, false);

        ThresholdLayout th = thresholdLayout(layout, font);
        EditBox[] boxes = {knightThresholdBox, archerThresholdBox, druidThresholdBox};
        for (int i = 0; i < 3; i++) {
            if (th.labelW()[i] > 0) {
                String label = font.plainSubstrByWidth(
                    Component.translatable(THRESHOLD_LABEL_KEYS[i]).getString(),
                    th.labelW()[i]);
                graphics.drawString(font, label, th.labelX()[i], th.labelY()[i] + 3,
                    TEXT, false);
            }
            EditBox box = boxes[i];
            box.setX(th.boxX()[i]);
            box.setY(th.boxY()[i]);
            box.setWidth(th.boxW());
            box.setHeight(THRESHOLD_HEIGHT);
            box.setFocused(box == editingBox);
            box.render(graphics, mouseX, mouseY, partialTick);
        }
        int checkTop = th.checkY() + 1;
        graphics.fill(th.checkX(), checkTop, th.checkX() + CHECKBOX_SIZE,
            checkTop + CHECKBOX_SIZE, ROW);
        drawBorder(graphics, th.checkX(), checkTop, CHECKBOX_SIZE, CHECKBOX_SIZE, BORDER);
        if (hireTrainees) {
            graphics.drawString(font, "✓", th.checkX() + 2, checkTop + 2, TEXT, false);
        }
        if (th.checkLabelW() > 0) {
            String checkText = font.plainSubstrByWidth(
                Component.translatable("coloniestrivia.troop.hire_trainees").getString(),
                th.checkLabelW());
            graphics.drawString(font, checkText, th.checkLabelX(), th.checkY() + 3,
                TEXT, false);
        }
        if (!awaitingDismissalChoice && dropdownRow < 0) {
            for (int i = 0; i < 3; i++) {
                if (inRect(mouseX, mouseY, th.boxX()[i], th.boxY()[i], th.boxW(),
                    THRESHOLD_HEIGHT)) {
                    screen.setTooltipForNextRenderPass(
                        Component.translatable(THRESHOLD_TOOLTIP_KEYS[i]));
                }
            }
        }

        String error = errorText();
        if (!error.isEmpty()) {
            graphics.drawString(font,
                font.plainSubstrByWidth(error, layout.w() - layout.margin() * 2),
                layout.x() + layout.margin(), layout.rowsBottom() + 4, ERROR, false);
        }

        if (loading) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.loading"),
                layout.x() + layout.w() / 2, layout.rowsTop() + 20, HINT);
        } else if (typeRows.isEmpty()) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.empty"),
                layout.x() + layout.w() / 2, layout.rowsTop() + 20, HINT);
        } else {
            clampScroll(layout);
            int slotX = slotLeft(layout);
            int slotW = slotWidth(layout);
            boolean clip = layout.w() > 2 && layout.rowsBottom() > layout.rowsTop();
            if (clip) {
                graphics.enableScissor(layout.x() + 1, layout.rowsTop(),
                    layout.x() + layout.w() - 1, layout.rowsBottom());
            }
            for (int i = 0; i < typeRows.size(); i++) {
                TypeRow row = typeRows.get(i);
                int groupTop = groupTop(layout, i);
                int iconY = groupTop + (GROUP_HEADER_HEIGHT - 16) / 2;
                if (!row.icon().isEmpty()) {
                    graphics.renderItem(row.icon(), slotX, iconY);
                }
                if (!awaitingDismissalChoice && dropdownRow < 0
                    && inRect(mouseX, mouseY, slotX, iconY, 16, 16)
                    && mouseY >= layout.rowsTop() && mouseY < layout.rowsBottom()) {
                    screen.setTooltipForNextRenderPass(row.name());
                }
                List<String> slots = currentSlots(row);
                for (int slot = 0; slot < row.maxSlots(); slot++) {
                    int by = groupTop + GROUP_HEADER_HEIGHT + slot * ROW_HEIGHT + 3;
                    boolean dropdown = dropdownRow == i && dropdownSlot == slot;
                    boolean hovered = inRect(mouseX, mouseY, slotX, by, slotW, 16);
                    graphics.fill(slotX, by, slotX + slotW, by + 16,
                        dropdown ? SELECTED : hovered ? HOVER : ROW);
                    drawBorder(graphics, slotX, by, slotW, 16, BORDER);
                    String value = font.plainSubstrByWidth(
                        jobLabel(slots.get(slot)), Math.max(0, slotW - 4));
                    graphics.drawString(font, value, slotX + 2, by + 4, TEXT, false);
                }
            }
            if (clip) {
                graphics.disableScissor();
            }
            if (scrollable(layout)) {
                int trackX = scrollbarTrackX(layout);
                graphics.fill(trackX, layout.rowsTop(), trackX + SCROLLBAR_WIDTH,
                    layout.rowsBottom(), ROW);
                int view = listHeight(layout);
                int thumbH = scrollThumbHeight(layout);
                int thumbY = layout.rowsTop() + (int) Math.round(
                    (view - thumbH) * (scroll / (double) maxScroll(layout)));
                graphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH,
                    thumbY + thumbH, HINT);
            }
        }

        boolean confirmEnabled = !loading && !saving && !previewing
            && !awaitingDismissalChoice && !typeRows.isEmpty();
        boolean confirmHovered = confirmEnabled && inRect(
            mouseX, mouseY, layout.confirmX(), layout.buttonY(),
            layout.buttonW(), layout.buttonH());
        boolean cancelHovered = inRect(
            mouseX, mouseY, layout.cancelX(), layout.buttonY(),
            layout.buttonW(), layout.buttonH());
        graphics.fill(layout.confirmX(), layout.buttonY(),
            layout.confirmX() + layout.buttonW(), layout.buttonY() + layout.buttonH(),
            confirmEnabled ? confirmHovered ? HOVER : SELECTED : DISABLED_BG);
        drawBorder(graphics, layout.confirmX(), layout.buttonY(),
            layout.buttonW(), layout.buttonH(), confirmEnabled ? BORDER : DISABLED_TEXT);
        graphics.fill(layout.cancelX(), layout.buttonY(),
            layout.cancelX() + layout.buttonW(), layout.buttonY() + layout.buttonH(),
            cancelHovered ? HOVER : ROW);
        drawBorder(graphics, layout.cancelX(), layout.buttonY(),
            layout.buttonW(), layout.buttonH(), BORDER);
        String confirm = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.confirm").getString(),
            layout.buttonW() - 4);
        String cancel = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.cancel").getString(),
            layout.buttonW() - 4);
        graphics.drawString(font, confirm,
            layout.confirmX() + (layout.buttonW() - font.width(confirm)) / 2,
            layout.buttonY() + 3, confirmEnabled ? TEXT : DISABLED_TEXT, false);
        graphics.drawString(font, cancel,
            layout.cancelX() + (layout.buttonW() - font.width(cancel)) / 2,
            layout.buttonY() + 3, TEXT, false);

        if (saving) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.saving"),
                layout.x() + layout.w() / 2, layout.rowsTop() + 20, HINT);
        }
        if (previewing) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.previewing"),
                layout.x() + layout.w() / 2, layout.rowsTop() + 20, HINT);
        }
        renderDropdown(screen, graphics, layout, mouseX, mouseY);
        if (awaitingDismissalChoice) {
            renderDismissDialog(screen, graphics, mouseX, mouseY);
        }
        graphics.flush();
    }

    private static List<String> optionsFor(int rowIndex) {
        List<String> options = new ArrayList<>();
        options.add(TroopCompositionService.AUTO);
        options.addAll(typeRows.get(rowIndex).allowedJobs());
        return options;
    }

    private static int[] dropdownBounds(MapScreen screen, int rowIndex, int slot) {
        Layout layout = layout(screen);
        clampScroll(layout);
        int bx = slotLeft(layout) + POPUP_LEFT_INDENT;
        int anchorY = groupTop(layout, rowIndex) + GROUP_HEADER_HEIGHT
            + slot * ROW_HEIGHT + 3;
        int by = anchorY + 16;
        Font font = font();
        int width = 80;
        for (String option : optionsFor(rowIndex)) {
            width = Math.max(width, font.width(jobLabel(option)) + 12);
        }
        width = Math.min(width, screen.width - 8);
        int height = optionsFor(rowIndex).size() * OPTION_HEIGHT + 4;
        int x = Math.max(4, Math.min(bx, screen.width - width - 4));
        int y = by;
        if (y + height > screen.height - 4) {
            y = anchorY - height;
        }
        return new int[]{x, y, width, height};
    }

    private static void renderDropdown(
        MapScreen screen, GuiGraphics graphics, Layout layout, int mouseX, int mouseY
    ) {
        if (dropdownRow < 0 || dropdownRow >= typeRows.size() || dropdownSlot < 0) {
            return;
        }
        int[] bounds = dropdownBounds(screen, dropdownRow, dropdownSlot);
        graphics.fill(bounds[0], bounds[1], bounds[0] + bounds[2], bounds[1] + bounds[3], BG);
        drawBorder(graphics, bounds[0], bounds[1], bounds[2], bounds[3], BORDER);
        List<String> options = optionsFor(dropdownRow);
        Font font = font();
        for (int i = 0; i < options.size(); i++) {
            int oy = bounds[1] + 2 + i * OPTION_HEIGHT;
            boolean hovered = inRect(mouseX, mouseY, bounds[0] + 1, oy, bounds[2] - 2,
                OPTION_HEIGHT);
            if (hovered) {
                graphics.fill(bounds[0] + 1, oy, bounds[0] + bounds[2] - 1,
                    oy + OPTION_HEIGHT, HOVER);
            }
            graphics.drawString(font, font.plainSubstrByWidth(jobLabel(options.get(i)),
                bounds[2] - 8), bounds[0] + 4, oy + 3, TEXT, false);
        }
    }

    public static boolean mouseClicked(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!open) {
            return false;
        }
        Layout layout = layout(screen);
        clampScroll(layout);
        if (awaitingDismissalChoice) {
            if (button == 0) {
                DismissDialogLayout dialog = dismissDialogLayout(screen);
                if (inRect(mouseX, mouseY, dialog.yesX(), dialog.buttonY(),
                    dialog.buttonW(), dialog.buttonH())) {
                    chooseDismissal(true);
                } else if (inRect(mouseX, mouseY, dialog.noX(), dialog.buttonY(),
                    dialog.buttonW(), dialog.buttonH())) {
                    chooseDismissal(false);
                }
            }
            return true;
        }
        if (button != 0) {
            return true;
        }
        if (dropdownRow >= 0) {
            int[] bounds = dropdownBounds(screen, dropdownRow, dropdownSlot);
            List<String> options = optionsFor(dropdownRow);
            for (int i = 0; i < options.size(); i++) {
                int oy = bounds[1] + 2 + i * OPTION_HEIGHT;
                if (inRect(mouseX, mouseY, bounds[0], oy, bounds[2], OPTION_HEIGHT)) {
                    TypeRow row = typeRows.get(dropdownRow);
                    draft.put(row.typeId(), setSlot(currentSlots(row), dropdownSlot,
                        options.get(i)));
                    break;
                }
            }
            dropdownRow = -1;
            dropdownSlot = -1;
            return true;
        }
        if (inRect(mouseX, mouseY, layout.cancelX(), layout.buttonY(),
            layout.buttonW(), layout.buttonH())) {
            close();
            return true;
        }
        if (!loading && !saving && !previewing && inRect(mouseX, mouseY, layout.confirmX(),
            layout.buttonY(), layout.buttonW(), layout.buttonH())) {
            confirm();
            return true;
        }
        if (loading || saving || previewing) {
            return true;
        }
        ThresholdLayout th = thresholdLayout(layout, font());
        if (inRect(mouseX, mouseY, th.checkX(), th.checkY(), CHECKBOX_SIZE, THRESHOLD_HEIGHT)
            || (th.checkLabelW() > 0 && inRect(mouseX, mouseY, th.checkLabelX(),
                th.checkY(), th.checkLabelW(), THRESHOLD_HEIGHT))) {
            editingBox = null;
            for (EditBox box : new EditBox[]{
                knightThresholdBox, archerThresholdBox, druidThresholdBox}) {
                box.setFocused(false);
            }
            hireTrainees = !hireTrainees;
            return true;
        }
        EditBox[] boxes = {knightThresholdBox, archerThresholdBox, druidThresholdBox};
        for (int i = 0; i < 3; i++) {
            if (inRect(mouseX, mouseY, th.boxX()[i], th.boxY()[i], th.boxW(),
                THRESHOLD_HEIGHT)) {
                editingBox = boxes[i];
                for (EditBox box : boxes) {
                    box.setFocused(box == editingBox);
                }
                boxes[i].mouseClicked(mouseX, mouseY, button);
                return true;
            }
        }
        editingBox = null;
        for (EditBox box : boxes) {
            box.setFocused(false);
        }
        if (scrollable(layout) && inRect(mouseX, mouseY,
            scrollbarTrackX(layout) - 2, layout.rowsTop(),
            SCROLLBAR_WIDTH + 4, listHeight(layout))) {
            draggingScrollbar = true;
            scrollFromMouse(layout, mouseY);
            return true;
        }
        int listX = layout.x() + layout.margin();
        int listW = layout.w() - layout.margin() * 2;
        if (listW > 0 && mouseX >= listX && mouseX < listX + listW
            && mouseY >= layout.rowsTop() && mouseY < layout.rowsBottom()) {
            int slotX = slotLeft(layout);
            int slotW = slotWidth(layout);
            for (int i = 0; i < typeRows.size(); i++) {
                TypeRow row = typeRows.get(i);
                int groupTop = groupTop(layout, i);
                for (int slot = 0; slot < row.maxSlots(); slot++) {
                    int by = groupTop + GROUP_HEADER_HEIGHT + slot * ROW_HEIGHT + 3;
                    if (inRect(mouseX, mouseY, slotX, by, slotW, 16)) {
                        dropdownRow = i;
                        dropdownSlot = slot;
                        return true;
                    }
                }
            }
        }
        return true;
    }

    /** Dragging the composition scrollbar; all drags are consumed while the page is open. */
    public static boolean mouseDragged(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!open) {
            return false;
        }
        if (draggingScrollbar && button == 0) {
            Layout layout = layout(screen);
            clampScroll(layout);
            scrollFromMouse(layout, mouseY);
        }
        return true;
    }

    public static boolean mouseReleased(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!open) {
            return false;
        }
        if (draggingScrollbar && button == 0) {
            Layout layout = layout(screen);
            clampScroll(layout);
            scrollFromMouse(layout, mouseY);
            draggingScrollbar = false;
        }
        return true;
    }

    private static List<String> setSlot(List<String> slots, int slot, String value) {
        List<String> copy = new ArrayList<>(slots);
        if (slot >= 0 && slot < copy.size()) {
            copy.set(slot, value);
        }
        return copy;
    }

    private static int parseThreshold(EditBox box) {
        String value = box == null ? "" : box.getValue().trim();
        if (value.isEmpty()) {
            return 0;
        }
        try {
            return Math.max(0, Math.min(999, Integer.parseInt(value)));
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    private static void confirm() {
        if (buildingRefs.isEmpty()) {
            return;
        }
        int knight = parseThreshold(knightThresholdBox);
        int archer = parseThreshold(archerThresholdBox);
        int druid = parseThreshold(druidThresholdBox);
        if (knight < 0 || archer < 0 || druid < 0) {
            errorKey = "coloniestrivia.troop.error.invalid";
            return;
        }
        Map<Integer, List<Entry>> byColony = new LinkedHashMap<>();
        for (BuildingRef ref : buildingRefs) {
            TypeRow row = typeRow(ref.typeId());
            if (row == null) {
                continue;
            }
            byColony.computeIfAbsent(ref.colonyId(), id -> new ArrayList<>())
                .add(new Entry(ref.pos(), currentSlots(row), knight, archer, druid,
                    hireTrainees));
        }
        if (byColony.isEmpty()) {
            return;
        }
        pendingSave.clear();
        pendingSave.putAll(byColony);
        previewColonies.clear();
        previewColonies.addAll(byColony.keySet());
        previewConflictCount = 0;
        previewing = true;
        awaitingDismissalChoice = false;
        saving = false;
        errorKey = "";
        editingBox = null;
        for (EditBox box : new EditBox[]{
            knightThresholdBox, archerThresholdBox, druidThresholdBox}) {
            box.setFocused(false);
        }
        for (Map.Entry<Integer, List<Entry>> group : byColony.entrySet()) {
            new RemoteTroopCompositionRequestMessage(
                group.getKey(), TroopCompositionService.ACTION_PREVIEW, group.getValue())
                .sendToServer();
        }
    }

    public static boolean mouseScrolled(
        MapScreen screen, double mouseX, double mouseY, double scrollY
    ) {
        if (!open) {
            return false;
        }
        if (awaitingDismissalChoice || previewing) {
            return true;
        }
        Layout layout = layout(screen);
        clampScroll(layout);
        if (!loading && scrollY != 0.0D && inRect(mouseX, mouseY,
            layout.x(), layout.rowsTop(), layout.w(), listHeight(layout))) {
            int max = maxScroll(layout);
            if (max > 0) {
                scroll = Math.max(0, Math.min(max,
                    scroll + (scrollY > 0.0D ? -SCROLL_STEP : SCROLL_STEP)));
                dropdownRow = -1;
                dropdownSlot = -1;
            }
        }
        return true;
    }

    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (!open) {
            return false;
        }
        if (awaitingDismissalChoice) {
            if (key == 256) {
                awaitingDismissalChoice = false;
                previewConflictCount = 0;
                pendingSave.clear();
            }
            return true;
        }
        if (key == 256) {
            if (dropdownRow >= 0) {
                dropdownRow = -1;
                dropdownSlot = -1;
            } else {
                close();
            }
            return true;
        }
        if (editingBox != null) {
            editingBox.keyPressed(key, scanCode, modifiers);
        }
        return true;
    }

    public static boolean handleCharTyped(char character, int modifiers) {
        if (!open) {
            return false;
        }
        if (editingBox != null && Character.isDigit(character)) {
            editingBox.charTyped(character, modifiers);
        }
        return true;
    }
}
