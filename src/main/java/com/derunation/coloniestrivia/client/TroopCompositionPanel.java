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

/**
 * The centered Troop Composition page opened from Recruit's AUTO button.
 *
 * <p>Every listed guard building has a fixed number of dropdowns equal to its maximum-level guard
 * capacity. Each dropdown selects a guard job or Auto. The three group thresholds and the
 * Hire trainees checkbox are page-wide and are applied to every listed building on Confirm.</p>
 */
public final class TroopCompositionPanel {
    private static final int BG = 0xF0101024;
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

    private record BuildingRow(
        int colonyId, BlockPos pos, String typeId, Component name, int maxSlots,
        List<String> allowedJobs, boolean currentHireTrainees
    ) {
    }

    private record Layout(
        int x, int y, int w, int h, int margin, int leftW, int slotW,
        int titleY, int thresholdLabelY, int fieldY, int checkY, int headerY,
        int rowsTop, int rowsBottom, int confirmX, int cancelX, int buttonY,
        int buttonW, int buttonH, int scrollbarX
    ) {
    }

    private static boolean open;
    private static final Set<Integer> colonyIds = new LinkedHashSet<>();
    private static final Set<Integer> loadingColonies = new HashSet<>();
    private static final Set<Integer> savingColonies = new HashSet<>();
    private static final Map<Integer, List<Entry>> loadedByColony = new HashMap<>();
    private static List<BuildingRow> buildings = List.of();
    private static final Map<BlockPos, List<String>> draft = new HashMap<>();
    private static boolean loading;
    private static boolean saving;
    private static boolean hireTrainees;
    private static boolean defaultHireTrainees = true;
    private static String errorKey = "";
    private static int scroll;
    private static int dropdownBuilding = -1;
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
        LinkedHashMap<BlockPos, BuildingRow> rows = new LinkedHashMap<>();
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
                boolean currentTrainees = readHireTrainees(building);
                rows.putIfAbsent(building.getPosition(), new BuildingRow(
                    building.getColony().getID(), building.getPosition().immutable(), type.toString(),
                    Component.translatable(building.getBuildingDisplayName()), max,
                    allowed, currentTrainees
                ));
            }
        }
        buildings = List.copyOf(rows.values());
        for (BuildingRow row : buildings) {
            colonyIds.add(row.colonyId());
        }
        draft.clear();
        for (BuildingRow row : buildings) {
            draft.put(row.pos(), autoSlots(row.maxSlots()));
        }
        defaultHireTrainees = !buildings.isEmpty()
            && buildings.stream().allMatch(BuildingRow::currentHireTrainees);
        hireTrainees = defaultHireTrainees;
        open = true;
        loading = !colonyIds.isEmpty() && !buildings.isEmpty();
        saving = false;
        errorKey = "";
        scroll = 0;
        dropdownBuilding = -1;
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
        dropdownBuilding = -1;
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
        knightThresholdBox = thresholdBox("coloniestrivia.troop.threshold.knight");
        archerThresholdBox = thresholdBox("coloniestrivia.troop.threshold.archer");
        druidThresholdBox = thresholdBox("coloniestrivia.troop.threshold.druid");
    }

    private static EditBox thresholdBox(String hintKey) {
        EditBox box = new EditBox(Minecraft.getInstance().font, 0, 0, 44, 14,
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

    private static void applyLoadedState() {
        boolean found = false;
        int knight = 0;
        int archer = 0;
        int druid = 0;
        boolean savedTrainees = false;
        for (BuildingRow row : buildings) {
            Entry entry = findEntry(row);
            if (entry != null) {
                draft.put(row.pos(), normalizeSlots(row, entry.slots()));
                if (!found) {
                    knight = entry.knightThreshold();
                    archer = entry.archerThreshold();
                    druid = entry.druidThreshold();
                    savedTrainees = entry.hireTrainees();
                    found = true;
                }
            } else {
                draft.put(row.pos(), autoSlots(row.maxSlots()));
            }
        }
        if (found) {
            setThresholds(knight, archer, druid);
            hireTrainees = savedTrainees;
        } else {
            setThresholds(0, 0, 0);
            hireTrainees = defaultHireTrainees;
        }
        errorKey = "";
    }

    private static Entry findEntry(BuildingRow row) {
        List<Entry> entries = loadedByColony.get(row.colonyId());
        if (entries == null) {
            return null;
        }
        for (Entry entry : entries) {
            if (entry != null && row.pos().equals(entry.pos())) {
                return entry;
            }
        }
        return null;
    }

    private static List<String> normalizeSlots(BuildingRow row, List<String> source) {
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

    private static List<String> currentSlots(BuildingRow row) {
        return normalizeSlots(row, draft.get(row.pos()));
    }

    private static Layout layout(MapScreen screen) {
        int w = Math.max(420, Math.min(720, screen.width - 24));
        int h = Math.max(260, Math.min(560, screen.height - 36));
        int x = (screen.width - w) / 2;
        int y = (screen.height - h) / 2;
        int margin = 14;
        int leftW = Math.min(190, Math.max(105, w / 4));
        int gap = 4;
        int slotArea = w - margin * 2 - leftW - 8;
        int slotW = Math.max(44, (slotArea - gap * 4) / 5);
        int buttonW = Math.min(92, Math.max(54, (w - margin * 2) / 5));
        int buttonY = y + h - 25;
        return new Layout(
            x, y, w, h, margin, leftW, slotW,
            y + 8, y + 26, y + 38, y + 58, y + 78,
            y + 92, buttonY - 8, x + margin, x + margin + buttonW + 6,
            buttonY, buttonW, 14, x + w - margin - 3
        );
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    private static void drawPanel(GuiGraphics graphics, Layout layout) {
        graphics.fill(layout.x, layout.y, layout.x + layout.w, layout.y + layout.h, BG);
        drawBorder(graphics, layout.x, layout.y, layout.w, layout.h, BORDER);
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
        return layout.x + layout.margin + layout.leftW + 8
            + slot * (layout.slotW + 4);
    }

    private static int rowY(Layout layout, int row) {
        return layout.rowsTop + row * ROW_HEIGHT - scroll;
    }

    private static int maxScroll(Layout layout) {
        int viewHeight = Math.max(1, layout.rowsBottom - layout.rowsTop);
        return Math.max(0, buildings.size() * ROW_HEIGHT - viewHeight);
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
        graphics.fill(0, 0, screen.width, screen.height, 0x88000000);
        drawPanel(graphics, layout);
        graphics.drawCenteredString(font, Component.translatable("coloniestrivia.troop.title"),
            layout.x + layout.w / 2, layout.titleY, TEXT);

        EditBox[] boxes = {knightThresholdBox, archerThresholdBox, druidThresholdBox};
        String[] labels = {
            "coloniestrivia.troop.threshold.knight",
            "coloniestrivia.troop.threshold.archer",
            "coloniestrivia.troop.threshold.druid"
        };
        int colW = (layout.w - 2 * layout.margin) / 3;
        for (int i = 0; i < 3; i++) {
            int bx = layout.x + layout.margin + i * colW;
            String label = font.plainSubstrByWidth(
                Component.translatable(labels[i]).getString(), colW - 6);
            graphics.drawString(font, label, bx, layout.thresholdLabelY, HINT, false);
            boxes[i].setPosition(bx, layout.fieldY);
            boxes[i].setWidth(Math.min(52, colW - 6));
            boxes[i].setHeight(14);
            boxes[i].setFocused(boxes[i] == editingBox);
            boxes[i].render(graphics, mouseX, mouseY, partialTick);
        }

        int checkBoxSize = 12;
        graphics.fill(layout.x + layout.margin, layout.checkY,
            layout.x + layout.margin + checkBoxSize, layout.checkY + checkBoxSize, ROW);
        drawBorder(graphics, layout.x + layout.margin, layout.checkY,
            checkBoxSize, checkBoxSize, BORDER);
        if (hireTrainees) {
            graphics.drawString(font, "✓",
                layout.x + layout.margin + 2, layout.checkY + 2, TEXT, false);
        }
        graphics.drawString(font,
            font.plainSubstrByWidth(
                Component.translatable("coloniestrivia.troop.hire_trainees").getString(),
                layout.w - layout.margin * 2 - 20),
            layout.x + layout.margin + 18, layout.checkY + 2, TEXT, false);

        String error = errorText();
        if (!error.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(error, layout.w - layout.margin * 2),
                layout.x + layout.margin, layout.y + layout.h - 42, ERROR, false);
        }

        if (loading) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.loading"),
                layout.x + layout.w / 2, layout.rowsTop + 20, HINT);
        } else if (buildings.isEmpty()) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.empty"),
                layout.x + layout.w / 2, layout.rowsTop + 20, HINT);
        } else {
            graphics.drawString(font, Component.translatable("coloniestrivia.troop.building").getString(),
                layout.x + layout.margin, layout.headerY, HINT, false);
            for (int slot = 0; slot < 5; slot++) {
                graphics.drawString(font,
                    Component.translatable("coloniestrivia.troop.slot", slot + 1).getString(),
                    slotX(layout, slot) + 2, layout.headerY, HINT, false);
            }
            graphics.enableScissor(layout.x + 1, layout.rowsTop,
                layout.x + layout.w - 1, layout.rowsBottom);
            for (int i = 0; i < buildings.size(); i++) {
                int rowTop = rowY(layout, i);
                if (rowTop + ROW_HEIGHT <= layout.rowsTop || rowTop >= layout.rowsBottom) {
                    continue;
                }
                BuildingRow row = buildings.get(i);
                String name = font.plainSubstrByWidth(
                    row.name().getString(), layout.leftW - 6);
                graphics.drawString(font, name, layout.x + layout.margin, rowTop + 6,
                    TEXT, false);
                List<String> slots = currentSlots(row);
                for (int slot = 0; slot < row.maxSlots(); slot++) {
                    int bx = slotX(layout, slot);
                    int by = rowTop + 3;
                    boolean dropdown = dropdownBuilding == i && dropdownSlot == slot;
                    boolean hovered = inRect(mouseX, mouseY, bx, by, layout.slotW, 16);
                    graphics.fill(bx, by, bx + layout.slotW, by + 16,
                        dropdown ? SELECTED : hovered ? HOVER : ROW);
                    drawBorder(graphics, bx, by, layout.slotW, 16, BORDER);
                    String value = font.plainSubstrByWidth(
                        jobLabel(slots.get(slot)), layout.slotW - 4);
                    graphics.drawString(font, value, bx + 2, by + 4, TEXT, false);
                }
            }
            graphics.disableScissor();
            int viewHeight = Math.max(1, layout.rowsBottom - layout.rowsTop);
            if (maxScroll(layout) > 0) {
                int trackX = layout.scrollbarX;
                graphics.fill(trackX, layout.rowsTop, trackX + 3, layout.rowsBottom, ROW);
                int thumbHeight = Math.max(12, viewHeight * viewHeight
                    / (buildings.size() * ROW_HEIGHT));
                int thumbY = layout.rowsTop + (int) Math.round(
                    (viewHeight - thumbHeight) * (scroll / (double) maxScroll(layout)));
                graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbHeight, HINT);
            }
        }

        boolean confirmEnabled = !loading && !saving && !buildings.isEmpty();
        boolean confirmHovered = confirmEnabled && inRect(
            mouseX, mouseY, layout.confirmX, layout.buttonY, layout.buttonW, layout.buttonH);
        boolean cancelHovered = inRect(
            mouseX, mouseY, layout.cancelX, layout.buttonY, layout.buttonW, layout.buttonH);
        graphics.fill(layout.confirmX, layout.buttonY,
            layout.confirmX + layout.buttonW, layout.buttonY + layout.buttonH,
            confirmEnabled ? confirmHovered ? HOVER : SELECTED : DISABLED_BG);
        drawBorder(graphics, layout.confirmX, layout.buttonY,
            layout.buttonW, layout.buttonH, confirmEnabled ? BORDER : DISABLED_TEXT);
        graphics.fill(layout.cancelX, layout.buttonY,
            layout.cancelX + layout.buttonW, layout.buttonY + layout.buttonH,
            cancelHovered ? HOVER : ROW);
        drawBorder(graphics, layout.cancelX, layout.buttonY,
            layout.buttonW, layout.buttonH, BORDER);
        String confirm = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.confirm").getString(),
            layout.buttonW - 4);
        String cancel = font.plainSubstrByWidth(
            Component.translatable("coloniestrivia.troop.cancel").getString(),
            layout.buttonW - 4);
        graphics.drawString(font, confirm,
            layout.confirmX + (layout.buttonW - font.width(confirm)) / 2,
            layout.buttonY + 3, confirmEnabled ? TEXT : DISABLED_TEXT, false);
        graphics.drawString(font, cancel,
            layout.cancelX + (layout.buttonW - font.width(cancel)) / 2,
            layout.buttonY + 3, TEXT, false);

        if (saving) {
            graphics.drawCenteredString(font,
                Component.translatable("coloniestrivia.troop.saving"),
                layout.x + layout.w / 2, layout.rowsTop + 20, HINT);
        }
        renderDropdown(screen, graphics, layout, mouseX, mouseY);
        graphics.flush();
    }

    private static List<String> optionsFor(int rowIndex) {
        List<String> options = new ArrayList<>();
        options.add(TroopCompositionService.AUTO);
        options.addAll(buildings.get(rowIndex).allowedJobs());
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
        if (dropdownBuilding < 0 || dropdownBuilding >= buildings.size()
            || dropdownSlot < 0) {
            return;
        }
        int[] bounds = dropdownBounds(screen, dropdownBuilding, dropdownSlot);
        graphics.fill(bounds[0], bounds[1], bounds[0] + bounds[2], bounds[1] + bounds[3], BG);
        drawBorder(graphics, bounds[0], bounds[1], bounds[2], bounds[3], BORDER);
        List<String> options = optionsFor(dropdownBuilding);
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
        if (dropdownBuilding >= 0) {
            int[] bounds = dropdownBounds(screen, dropdownBuilding, dropdownSlot);
            List<String> options = optionsFor(dropdownBuilding);
            for (int i = 0; i < options.size(); i++) {
                int oy = bounds[1] + 2 + i * OPTION_HEIGHT;
                if (inRect(mouseX, mouseY, bounds[0], oy, bounds[2], OPTION_HEIGHT)) {
                    draft.put(buildings.get(dropdownBuilding).pos(),
                        setSlot(currentSlots(buildings.get(dropdownBuilding)),
                            dropdownSlot, options.get(i)));
                    break;
                }
            }
            dropdownBuilding = -1;
            dropdownSlot = -1;
            return true;
        }
        if (inRect(mouseX, mouseY, layout.cancelX, layout.buttonY,
            layout.buttonW, layout.buttonH)) {
            close();
            return true;
        }
        if (!loading && !saving && inRect(mouseX, mouseY, layout.confirmX,
            layout.buttonY, layout.buttonW, layout.buttonH)) {
            confirm();
            return true;
        }
        if (loading || saving) {
            return true;
        }
        if (inRect(mouseX, mouseY, layout.x + layout.margin, layout.checkY, 12, 12)
            || inRect(mouseX, mouseY, layout.x + layout.margin + 18, layout.checkY,
                Math.min(font().width(Component.translatable("coloniestrivia.troop.hire_trainees").getString()),
                    layout.w - layout.margin * 2 - 20), 14)) {
            editingBox = null;
            for (EditBox box : new EditBox[]{
                knightThresholdBox, archerThresholdBox, druidThresholdBox}) {
                box.setFocused(false);
            }
            hireTrainees = !hireTrainees;
            return true;
        }
        EditBox[] boxes = {knightThresholdBox, archerThresholdBox, druidThresholdBox};
        int colW = (layout.w - 2 * layout.margin) / 3;
        for (int i = 0; i < 3; i++) {
            int bx = layout.x + layout.margin + i * colW;
            if (inRect(mouseX, mouseY, bx, layout.fieldY,
                Math.min(52, colW - 6), 14)) {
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
        if (inRect(mouseX, mouseY, layout.x + layout.margin, layout.rowsTop,
            layout.w - 2 * layout.margin, layout.rowsBottom - layout.rowsTop)) {
            for (int i = 0; i < buildings.size(); i++) {
                int rowTop = rowY(layout, i);
                if (mouseY < rowTop || mouseY >= rowTop + ROW_HEIGHT) {
                    continue;
                }
                BuildingRow row = buildings.get(i);
                for (int slot = 0; slot < row.maxSlots(); slot++) {
                    int bx = slotX(layout, slot);
                    if (inRect(mouseX, mouseY, bx, rowTop + 3, layout.slotW, 16)) {
                        dropdownBuilding = i;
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
        if (buildings.isEmpty()) {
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
        for (BuildingRow row : buildings) {
            byColony.computeIfAbsent(row.colonyId(), id -> new ArrayList<>())
                .add(new Entry(row.pos(), currentSlots(row), knight, archer, druid,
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
        if (!open) {
            return false;
        }
        Layout layout = layout(screen);
        if (inRect(mouseX, mouseY, layout.x, layout.rowsTop,
            layout.w, layout.rowsBottom - layout.rowsTop)) {
            scroll = Math.max(0, Math.min(maxScroll(layout),
                scroll + (scrollY > 0.0D ? -ROW_HEIGHT : ROW_HEIGHT)));
        }
        return true;
    }

    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (!open) {
            return false;
        }
        if (key == 256) {
            if (dropdownBuilding >= 0) {
                dropdownBuilding = -1;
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
