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
 * <p>The page occupies the middle column between Recruit's left and right menus and uses the same
 * center-column geometry as the Logistics sub-mode. One row represents a building type and edits
 * apply to every selected building of that type. Each row has a slot dropdown for every permanent
 * guard slot of that type. The three group thresholds and the Hire trainees checkbox are page-wide
 * and are applied to every listed building on Confirm.</p>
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
    private static final int ICON_COLUMN = 22;
    private static final int SLOT_GAP = 4;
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
        int controlsY, int rowsTop, int confirmX, int cancelX, int buttonY,
        int buttonW, int buttonH, int slotStartX, int slotW
    ) {
    }

    private record ThresholdLayout(
        int boxY, int boxW, int[] labelX, int[] labelW, int[] boxX,
        int checkX, int checkLabelX, int checkLabelW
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
    private static boolean hireTrainees;
    private static boolean defaultHireTrainees = true;
    private static String errorKey = "";
    private static int dropdownRow = -1;
    private static int dropdownSlot = -1;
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
        editingBox = null;
        ensureBoxes();
        setThresholds(0, 0, 0);
        if (loading) {
            loadingColonies.addAll(colonyIds);
            for (int id : colonyIds) {
                new RemoteTroopCompositionRequestMessage(id, false, List.of()).sendToServer();
            }
        }
    }

    public static void close() {
        open = false;
        loading = false;
        saving = false;
        loadingColonies.clear();
        savingColonies.clear();
        loadedByColony.clear();
        colonyIds.clear();
        buildingRefs = List.of();
        typeRows = List.of();
        draft.clear();
        dropdownRow = -1;
        dropdownSlot = -1;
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

    public static void handleState(int stateColonyId, String error, List<Entry> entries) {
        if (!open) {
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
        int[] center = LogisticsPanel.centerPanelBounds(screen);
        int[] edges = BuildPlanner.troopCompositionSideBounds(screen);
        int left = edges[0] + PANEL_GAP;
        int right = edges[1] - PANEL_GAP;
        int available = Math.max(0, right - left);
        int w = Math.max(200, Math.min(center[2], available));
        int x = left + Math.max(0, (available - w) / 2);
        int y = center[1];
        int h = center[3];
        int margin = 8;
        int buttonW = Math.min(92, Math.max(54, (w - margin * 2) / 5));
        int buttonH = 14;
        int buttonY = y + h - 25;
        int slotStartX = x + margin + ICON_COLUMN + 4;
        int slotArea = x + w - margin - slotStartX;
        int slotW = Math.max(28, (slotArea - SLOT_GAP * 4) / 5);
        return new Layout(
            x, y, w, h, margin, y + 7, y + 24, y + 37, y + 60,
            x + margin, x + margin + buttonW + 6, buttonY, buttonW, buttonH,
            slotStartX, slotW
        );
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static ThresholdLayout thresholdLayout(Layout layout, Font font) {
        int[] labelW = new int[3];
        int labelTotal = 0;
        for (int i = 0; i < 3; i++) {
            labelW[i] = font.width(Component.translatable(THRESHOLD_LABEL_KEYS[i]).getString());
            labelTotal += labelW[i];
        }
        int checkLabelW = font.width(
            Component.translatable("coloniestrivia.troop.hire_trainees").getString());
        int boxW = 38;
        int innerGap = 3;
        int groupGap = 6;
        int beforeCheck = 8;
        int checkGap = 3;
        int avail = layout.w() - layout.margin() * 2;
        int fixed = 3 * (boxW + innerGap) + 2 * groupGap + beforeCheck
            + CHECKBOX_SIZE + checkGap;
        if (fixed + labelTotal + checkLabelW > avail) {
            groupGap = 4;
            beforeCheck = 6;
            fixed = 3 * (boxW + innerGap) + 2 * groupGap + beforeCheck
                + CHECKBOX_SIZE + checkGap;
        }
        if (fixed + labelTotal + checkLabelW > avail) {
            int overflow = fixed + labelTotal + checkLabelW - avail;
            boxW = Math.max(22, boxW - (overflow + 2) / 3);
            fixed = 3 * (boxW + innerGap) + 2 * groupGap + beforeCheck
                + CHECKBOX_SIZE + checkGap;
        }
        if (fixed + labelTotal + checkLabelW > avail) {
            int budget = Math.max(0, avail - fixed);
            int naturalTotal = labelTotal + checkLabelW;
            if (naturalTotal > 0) {
                for (int i = 0; i < 3; i++) {
                    labelW[i] = Math.max(0, (int) ((long) labelW[i] * budget / naturalTotal));
                }
                checkLabelW = Math.max(0, (int) ((long) checkLabelW * budget / naturalTotal));
            }
        }
        int[] labelX = new int[3];
        int[] boxX = new int[3];
        int cursor = layout.x() + layout.margin();
        for (int i = 0; i < 3; i++) {
            labelX[i] = cursor;
            cursor += labelW[i] + innerGap;
            boxX[i] = cursor;
            cursor += boxW;
            if (i < 2) {
                cursor += groupGap;
            }
        }
        cursor += beforeCheck;
        int checkX = cursor;
        int checkLabelX = checkX + CHECKBOX_SIZE + checkGap;
        checkLabelW = Math.max(0, Math.min(checkLabelW,
            layout.x() + layout.w() - layout.margin() - checkLabelX));
        return new ThresholdLayout(layout.controlsY(), boxW, labelX, labelW, boxX,
            checkX, checkLabelX, checkLabelW);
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

    private static int slotX(Layout layout, int slot) {
        return layout.slotStartX() + slot * (layout.slotW() + SLOT_GAP);
    }

    private static int rowY(Layout layout, int row) {
        return layout.rowsTop() + row * ROW_HEIGHT;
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

    public static void render(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick
    ) {
        if (!open) {
            return;
        }
        Font font = font();
        Layout layout = layout(screen);
        drawPanel(graphics, layout);
        graphics.drawCenteredString(font, Component.translatable("coloniestrivia.troop.title"),
            layout.x() + layout.w() / 2, layout.titleY(), TEXT);
        graphics.drawString(font,
            Component.translatable("coloniestrivia.troop.threshold.title").getString(),
            layout.x() + layout.margin(), layout.thresholdTitleY(), HINT, false);

        ThresholdLayout th = thresholdLayout(layout, font);
        EditBox[] boxes = {knightThresholdBox, archerThresholdBox, druidThresholdBox};
        for (int i = 0; i < 3; i++) {
            if (th.labelW()[i] > 0) {
                String label = font.plainSubstrByWidth(
                    Component.translatable(THRESHOLD_LABEL_KEYS[i]).getString(),
                    th.labelW()[i]);
                graphics.drawString(font, label, th.labelX()[i], th.boxY() + 3, TEXT, false);
            }
            EditBox box = boxes[i];
            box.setX(th.boxX()[i]);
            box.setY(th.boxY());
            box.setWidth(th.boxW());
            box.setHeight(THRESHOLD_HEIGHT);
            box.setFocused(box == editingBox);
            box.render(graphics, mouseX, mouseY, partialTick);
        }
        int checkTop = th.boxY() + 1;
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
            graphics.drawString(font, checkText, th.checkLabelX(), th.boxY() + 3, TEXT, false);
        }
        if (dropdownRow < 0) {
            for (int i = 0; i < 3; i++) {
                if (inRect(mouseX, mouseY, th.boxX()[i], th.boxY(), th.boxW(),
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
                layout.x() + layout.margin(), layout.y() + layout.h() - 42, ERROR, false);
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
            for (int i = 0; i < typeRows.size(); i++) {
                TypeRow row = typeRows.get(i);
                int rowTop = rowY(layout, i);
                int iconX = layout.x() + layout.margin();
                int iconY = rowTop + (ROW_HEIGHT - 16) / 2;
                if (!row.icon().isEmpty()) {
                    graphics.renderItem(row.icon(), iconX, iconY);
                }
                if (dropdownRow < 0 && inRect(mouseX, mouseY, iconX, rowTop,
                    ICON_COLUMN, ROW_HEIGHT)) {
                    screen.setTooltipForNextRenderPass(row.name());
                }
                List<String> slots = currentSlots(row);
                for (int slot = 0; slot < row.maxSlots(); slot++) {
                    int bx = slotX(layout, slot);
                    int by = rowTop + 3;
                    boolean dropdown = dropdownRow == i && dropdownSlot == slot;
                    boolean hovered = inRect(mouseX, mouseY, bx, by, layout.slotW(), 16);
                    graphics.fill(bx, by, bx + layout.slotW(), by + 16,
                        dropdown ? SELECTED : hovered ? HOVER : ROW);
                    drawBorder(graphics, bx, by, layout.slotW(), 16, BORDER);
                    String value = font.plainSubstrByWidth(
                        jobLabel(slots.get(slot)), layout.slotW() - 4);
                    graphics.drawString(font, value, bx + 2, by + 4, TEXT, false);
                }
            }
        }

        boolean confirmEnabled = !loading && !saving && !typeRows.isEmpty();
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
        renderDropdown(screen, graphics, layout, mouseX, mouseY);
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
        int bx = slotX(layout, slot);
        int by = rowY(layout, rowIndex) + 3 + 16;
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
            y = rowY(layout, rowIndex) + 3 - height;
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
        if (!loading && !saving && inRect(mouseX, mouseY, layout.confirmX(),
            layout.buttonY(), layout.buttonW(), layout.buttonH())) {
            confirm();
            return true;
        }
        if (loading || saving) {
            return true;
        }
        ThresholdLayout th = thresholdLayout(layout, font());
        if (inRect(mouseX, mouseY, th.checkX(), th.boxY(), CHECKBOX_SIZE, THRESHOLD_HEIGHT)
            || (th.checkLabelW() > 0 && inRect(mouseX, mouseY, th.checkLabelX(),
                th.boxY(), th.checkLabelW(), THRESHOLD_HEIGHT))) {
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
            if (inRect(mouseX, mouseY, th.boxX()[i], th.boxY(), th.boxW(),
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
        if (inRect(mouseX, mouseY, layout.x() + layout.margin(), layout.rowsTop(),
            layout.w() - 2 * layout.margin(), Math.max(0,
                layout.buttonY() - layout.rowsTop()))) {
            for (int i = 0; i < typeRows.size(); i++) {
                int rowTop = rowY(layout, i);
                if (mouseY < rowTop || mouseY >= rowTop + ROW_HEIGHT) {
                    continue;
                }
                TypeRow row = typeRows.get(i);
                for (int slot = 0; slot < row.maxSlots(); slot++) {
                    int bx = slotX(layout, slot);
                    if (inRect(mouseX, mouseY, bx, rowTop + 3, layout.slotW(), 16)) {
                        dropdownRow = i;
                        dropdownSlot = slot;
                        return true;
                    }
                }
            }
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
        savingColonies.clear();
        savingColonies.addAll(byColony.keySet());
        if (savingColonies.isEmpty()) {
            return;
        }
        saving = true;
        errorKey = "";
        for (Map.Entry<Integer, List<Entry>> group : byColony.entrySet()) {
            new RemoteTroopCompositionRequestMessage(
                group.getKey(), true, group.getValue()).sendToServer();
        }
    }

    public static boolean mouseScrolled(
        MapScreen screen, double mouseX, double mouseY, double scrollY
    ) {
        return open;
    }

    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (!open) {
            return false;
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
