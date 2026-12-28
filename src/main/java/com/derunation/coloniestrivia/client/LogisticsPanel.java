package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.logistics.LogisticsRules;
import com.derunation.coloniestrivia.logistics.LogisticsRules.Entry;
import com.derunation.coloniestrivia.logistics.LogisticsRules.SlotRule;
import com.derunation.coloniestrivia.logistics.LogisticsService;
import com.derunation.coloniestrivia.network.RemoteLogisticsRequestMessage;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.permissions.Action;
import dev.diorama.MapScreen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Left-hand logistics equipment panel. It replaces the builder / hired-citizen list and offers a
 * second page for picking an exact item per slot. All persistence and validation happens on the
 * server; this class only renders and sends rule changes.
 */
public final class LogisticsPanel {
    private static final int PANEL_X = 4;
    private static final int PANEL_Y = 44;
    private static final int PANEL_MAX_WIDTH = 260;
    private static final int TAB_HEIGHT = 14;
    private static final int ROW_HEIGHT = 18;
    private static final int BG = 0xE6101024;
    private static final int BORDER = 0xFF5A5A7A;
    private static final int TEXT = 0xFFE4E4F4;
    private static final int HINT = 0xFF9A9AB0;
    private static final int SELECTED = 0xFF2E4A8A;
    private static final int HOVER = 0xFF3A3A5A;

    private static int colonyId = -1;
    private static String error = "";
    private static final Map<String, Map<String, Map<String, SlotRule>>> RULES = new HashMap<>();
    private static String selectedType = LogisticsRules.GUARD_TOWER;
    private static String selectedJob = LogisticsRules.JOB_KNIGHT;
    private static String pickerSlot;
    private static String search = "";
    private static int page;
    private static String cacheKey = "";
    private static List<Item> cachedItems = List.of();
    private static String filteredKey = "";
    private static List<Item> filteredItems = List.of();
    private static Item hoveredItem;

    private LogisticsPanel() {
    }

    /** Called when the planner enters logistics mode. Picks the player's colony and requests state. */
    public static void onEnter() {
        pickerSlot = null;
        search = "";
        page = 0;
        hoveredItem = null;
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
            selectedType = LogisticsRules.GUARD_TOWER;
            selectedJob = LogisticsRules.JOB_KNIGHT;
        }
        colonyId = colony.getID();
        new RemoteLogisticsRequestMessage(colonyId, false, "", "", List.of()).sendToServer();
    }

    public static void onExit() {
        pickerSlot = null;
        hoveredItem = null;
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
            && ResearchAccess.isResearchComplete(here, ResearchAccess.ART_OF_WAR)) {
            return here;
        }
        for (IColonyView candidate : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (manageable(candidate, minecraft.player)
                && ResearchAccess.isResearchComplete(candidate, ResearchAccess.ART_OF_WAR)) {
                return candidate;
            }
        }
        return null;
    }

    public static void handleState(int stateColonyId, String stateError, List<Entry> entries) {
        if (stateColonyId != colonyId) {
            return;
        }
        error = stateError == null ? "" : stateError;
        if (!error.isEmpty()) {
            return;
        }
        RULES.clear();
        for (Entry entry : entries) {
            Map<String, Map<String, SlotRule>> byJob = RULES.computeIfAbsent(
                entry.buildingType(), ignored -> new HashMap<>());
            Map<String, SlotRule> slots = new HashMap<>();
            for (SlotRule rule : entry.rules()) {
                slots.put(rule.slot(), rule);
            }
            byJob.put(entry.job(), slots);
        }
    }

    private static SlotRule ruleFor(String buildingType, String job, String slot) {
        Map<String, Map<String, SlotRule>> byJob = RULES.get(buildingType);
        if (byJob == null) {
            return null;
        }
        Map<String, SlotRule> slots = byJob.get(job);
        return slots == null ? null : slots.get(slot);
    }

    private static void setRule(String buildingType, String job, String slot, String mode, String item) {
        Map<String, Map<String, SlotRule>> byJob = RULES.computeIfAbsent(
            buildingType, ignored -> new HashMap<>());
        Map<String, SlotRule> slots = byJob.computeIfAbsent(job, ignored -> new HashMap<>());
        if (LogisticsRules.AUTO.equals(mode)) {
            slots.remove(slot);
        } else {
            slots.put(slot, new SlotRule(slot, mode, item));
        }
        List<SlotRule> rules = new ArrayList<>();
        for (String candidate : LogisticsRules.SLOTS) {
            SlotRule rule = ruleFor(buildingType, job, candidate);
            if (rule != null && !LogisticsRules.AUTO.equals(rule.mode())) {
                rules.add(rule);
            }
        }
        new RemoteLogisticsRequestMessage(colonyId, true, buildingType, job, rules).sendToServer();
    }

    private static ItemStack itemStack(String itemId) {
        if (itemId == null || itemId.isEmpty()) {
            return null;
        }
        var location = net.minecraft.resources.ResourceLocation.tryParse(itemId);
        if (location == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.getOptional(location)
            .map(item -> new ItemStack(item)).orElse(null);
    }

    private static int panelWidth(MapScreen screen) {
        return Math.min(PANEL_MAX_WIDTH, screen.width - 8);
    }

    private static int panelHeight(MapScreen screen) {
        return screen.height - 16 - PANEL_Y;
    }

    public static boolean isOver(MapScreen screen, double mouseX, double mouseY) {
        return mouseX >= PANEL_X && mouseX < PANEL_X + panelWidth(screen)
            && mouseY >= PANEL_Y && mouseY < PANEL_Y + panelHeight(screen);
    }

    public static void render(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        hoveredItem = null;
        int x = PANEL_X;
        int y = PANEL_Y;
        int width = panelWidth(screen);
        int height = panelHeight(screen);
        graphics.fill(x, y, x + width, y + height, BG);
        graphics.fill(x, y, x + width, y + 1, BORDER);
        graphics.fill(x, y + height - 1, x + width, y + height, BORDER);
        graphics.fill(x, y, x + 1, y + height, BORDER);
        graphics.fill(x + width - 1, y, x + width, y + height, BORDER);
        Font font = Minecraft.getInstance().font;
        if (colonyId < 0) {
            drawWrapped(graphics, font,
                Component.translatable("coloniestrivia.logistics.need_colony").getString(),
                x + 6, y + 8, width - 12);
            graphics.flush();
            return;
        }
        if (pickerSlot == null) {
            renderMain(screen, graphics, font, x, y, width, height, mouseX, mouseY);
        } else {
            renderPicker(screen, graphics, font, x, y, width, height, mouseX, mouseY);
        }
        graphics.flush();
    }

    private static void renderMain(
        MapScreen screen, GuiGraphics graphics, Font font, int x, int y, int width, int height,
        int mouseX, int mouseY
    ) {
        graphics.drawString(font, Component.translatable("coloniestrivia.logistics.title"),
            x + 6, y + 5, TEXT, false);
        IColonyView colony = IColonyManager.getInstance()
            .getColonyView(colonyId, Minecraft.getInstance().level.dimension());
        if (colony != null) {
            String name = font.plainSubstrByWidth(colony.getName(), width - 70);
            graphics.drawString(font, name, x + width - 6 - font.width(name), y + 5, HINT, false);
        }
        int tabsTop = y + 20;
        List<String> types = LogisticsRules.BUILDING_TYPES;
        int typeWidth = (width - 8 - (types.size() - 1) * 2) / types.size();
        for (int i = 0; i < types.size(); i++) {
            String type = types.get(i);
            int tx = x + 4 + i * (typeWidth + 2);
            boolean selected = type.equals(selectedType);
            boolean hovered = mouseX >= tx && mouseX < tx + typeWidth
                && mouseY >= tabsTop && mouseY < tabsTop + TAB_HEIGHT;
            drawTab(graphics, font, tx, tabsTop, typeWidth,
                Component.translatable("coloniestrivia.logistics.type." + LogisticsRules.shortJobName(type)),
                selected, hovered);
        }
        List<String> jobs = LogisticsRules.jobsFor(selectedType);
        if (!jobs.contains(selectedJob)) {
            selectedJob = jobs.get(0);
        }
        int jobsTop = tabsTop + TAB_HEIGHT + 3;
        int jobWidth = (width - 8 - (jobs.size() - 1) * 2) / jobs.size();
        for (int i = 0; i < jobs.size(); i++) {
            String job = jobs.get(i);
            int jx = x + 4 + i * (jobWidth + 2);
            boolean selected = job.equals(selectedJob);
            boolean hovered = mouseX >= jx && mouseX < jx + jobWidth
                && mouseY >= jobsTop && mouseY < jobsTop + TAB_HEIGHT;
            drawTab(graphics, font, jx, jobsTop, jobWidth,
                Component.translatable("coloniestrivia.logistics.job." + LogisticsRules.shortJobName(job)),
                selected, hovered);
        }
        int rowY = jobsTop + TAB_HEIGHT + 5;
        for (String slot : LogisticsRules.slotsFor(selectedJob)) {
            boolean hovered = mouseX >= x + 4 && mouseX < x + width - 4
                && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            graphics.fill(x + 4, rowY, x + width - 4, rowY + ROW_HEIGHT,
                hovered ? HOVER : 0xFF1C1C32);
            graphics.fill(x + 4, rowY, x + 5, rowY + ROW_HEIGHT, 0xFF44446A);
            String label = Component.translatable("coloniestrivia.logistics.slot." + slot).getString();
            graphics.drawString(font, label, x + 8, rowY + 5, TEXT, false);
            SlotRule rule = ruleFor(selectedType, selectedJob, slot);
            String value = valueLabel(rule);
            int valueX = x + 8 + font.width(label) + 6;
            int maxWidth = x + width - 8 - valueX;
            graphics.drawString(font, font.plainSubstrByWidth(value, maxWidth),
                valueX, rowY + 5, rule == null ? HINT : 0xFFFFD27A, false);
            rowY += ROW_HEIGHT + 1;
        }
        String hint = Component.translatable("coloniestrivia.logistics.hint").getString();
        int hintY = y + height - 8 - Math.min(3, 1) * 10;
        drawWrapped(graphics, font, hint, x + 6, hintY, width - 12);
        if (!error.isEmpty()) {
            graphics.drawString(font, font.plainSubstrByWidth(
                Component.translatable(error).getString(), width - 12),
                x + 6, y + height - 22, 0xFFFF6A6A, false);
        }
    }

    private static String valueLabel(SlotRule rule) {
        if (rule == null || LogisticsRules.AUTO.equals(rule.mode())) {
            return Component.translatable("coloniestrivia.logistics.mode.AUTO").getString();
        }
        if (LogisticsRules.NONE.equals(rule.mode())) {
            return Component.translatable("coloniestrivia.logistics.mode.NONE").getString();
        }
        ItemStack stack = itemStack(rule.item());
        String name = stack == null ? LogisticsRules.shortItemName(rule.item())
            : stack.getHoverName().getString();
        return name;
    }

    private static void renderPicker(
        MapScreen screen, GuiGraphics graphics, Font font, int x, int y, int width, int height,
        int mouseX, int mouseY
    ) {
        String title = Component.translatable("coloniestrivia.logistics.picker.title",
            Component.translatable("coloniestrivia.logistics.slot." + pickerSlot)).getString();
        graphics.drawString(font, font.plainSubstrByWidth(title, width - 64), x + 6, y + 5, TEXT, false);
        int backX = x + width - 50;
        boolean backHovered = mouseX >= backX && mouseX < backX + 44
            && mouseY >= y + 3 && mouseY < y + 3 + 12;
        graphics.fill(backX, y + 3, backX + 44, y + 15, backHovered ? HOVER : 0xFF33334E);
        String back = Component.translatable("coloniestrivia.logistics.back").getString();
        graphics.drawString(font, back, backX + (44 - font.width(back)) / 2, y + 6, TEXT, false);

        int optionY = y + 20;
        SlotRule current = ruleFor(selectedType, selectedJob, pickerSlot);
        int optionWidth = width - 12;
        drawOption(graphics, font, x + 6, optionY, optionWidth,
            Component.translatable("coloniestrivia.logistics.mode.AUTO"),
            current == null || LogisticsRules.AUTO.equals(current.mode()), mouseX, mouseY);
        drawOption(graphics, font, x + 6, optionY + 16, optionWidth,
            Component.translatable("coloniestrivia.logistics.mode.NONE"),
            current != null && LogisticsRules.NONE.equals(current.mode()), mouseX, mouseY);

        int searchY = optionY + 34;
        graphics.fill(x + 6, searchY, x + width - 6, searchY + 14, 0xFF0E0E1A);
        graphics.fill(x + 6, searchY, x + width - 6, searchY + 1, BORDER);
        graphics.fill(x + 6, searchY + 13, x + width - 6, searchY + 14, BORDER);
        String searchText = search.isEmpty()
            ? Component.translatable("coloniestrivia.logistics.search").getString() : search;
        graphics.drawString(font, font.plainSubstrByWidth(searchText, width - 20),
            x + 9, searchY + 3, search.isEmpty() ? HINT : TEXT, false);

        int listTop = searchY + 18;
        int bottomY = y + height - 20;
        int rows = Math.max(1, (bottomY - listTop - 2) / ROW_HEIGHT);
        ensureFiltered();
        int pageCount = Math.max(1, (filteredItems.size() + rows - 1) / rows);
        if (page >= pageCount) {
            page = pageCount - 1;
        }
        if (page < 0) {
            page = 0;
        }
        if (filteredItems.isEmpty()) {
            graphics.drawString(font, Component.translatable("coloniestrivia.logistics.no_items"),
                x + 8, listTop + 4, HINT, false);
        }
        int start = page * rows;
        for (int row = 0; row < rows; row++) {
            int index = start + row;
            if (index >= filteredItems.size()) {
                break;
            }
            Item item = filteredItems.get(index);
            ItemStack stack = new ItemStack(item);
            int rowY = listTop + row * ROW_HEIGHT;
            boolean hovered = mouseX >= x + 4 && mouseX < x + width - 4
                && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
            if (hovered) {
                graphics.fill(x + 4, rowY, x + width - 4, rowY + ROW_HEIGHT, HOVER);
                hoveredItem = item;
            }
            graphics.renderItem(stack, x + 7, rowY + 1);
            String name = stack.getHoverName().getString();
            String tag = weaponTag(stack);
            int tagWidth = tag.isEmpty() ? 0 : font.width(tag) + 6;
            String clipped = font.plainSubstrByWidth(name, width - 34 - tagWidth);
            graphics.drawString(font, clipped, x + 26, rowY + 5, TEXT, false);
            if (!tag.isEmpty()) {
                int tagX = x + width - 8 - font.width(tag);
                graphics.drawString(font, tag, tagX, rowY + 5, 0xFF8FD3FF, false);
            }
        }
        if (pageCount > 1) {
            int prevX = x + 6;
            int nextX = x + width - 52;
            boolean prevHovered = mouseX >= prevX && mouseX < prevX + 46
                && mouseY >= bottomY && mouseY < bottomY + 14;
            boolean nextHovered = mouseX >= nextX && mouseX < nextX + 46
                && mouseY >= bottomY && mouseY < bottomY + 14;
            graphics.fill(prevX, bottomY, prevX + 46, bottomY + 14,
                prevHovered ? HOVER : 0xFF33334E);
            graphics.fill(nextX, bottomY, nextX + 46, bottomY + 14,
                nextHovered ? HOVER : 0xFF33334E);
            String prev = Component.translatable("coloniestrivia.logistics.prev").getString();
            String next = Component.translatable("coloniestrivia.logistics.next").getString();
            graphics.drawString(font, prev, prevX + (46 - font.width(prev)) / 2, bottomY + 3,
                TEXT, false);
            graphics.drawString(font, next, nextX + (46 - font.width(next)) / 2, bottomY + 3,
                TEXT, false);
            String indicator = (page + 1) + "/" + pageCount;
            graphics.drawString(font, indicator,
                x + (width - font.width(indicator)) / 2, bottomY + 3, HINT, false);
        }
        if (hoveredItem != null) {
            screen.setTooltipForNextRenderPass(Component.literal(
                BuiltInRegistries.ITEM.getKey(hoveredItem).toString()));
        }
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

    private static void drawOption(
        GuiGraphics graphics, Font font, int x, int y, int width, Component label, boolean selected,
        int mouseX, int mouseY
    ) {
        boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + 14;
        graphics.fill(x, y, x + width, y + 14, selected ? SELECTED : hovered ? HOVER : 0xFF1C1C32);
        graphics.fill(x, y, x + width, y + 1, BORDER);
        graphics.fill(x, y + 13, x + width, y + 14, BORDER);
        graphics.drawString(font, label.getString(), x + 5, y + 3, selected ? TEXT : HINT, false);
    }

    private static void drawTab(
        GuiGraphics graphics, Font font, int x, int y, int width, Component label, boolean selected,
        boolean hovered
    ) {
        graphics.fill(x, y, x + width, y + TAB_HEIGHT,
            selected ? SELECTED : hovered ? HOVER : 0xFF1C1C32);
        graphics.fill(x, y, x + width, y + 1, selected ? 0xFF7FA0E0 : BORDER);
        graphics.fill(x, y + TAB_HEIGHT - 1, x + width, y + TAB_HEIGHT,
            selected ? 0xFF7FA0E0 : BORDER);
        String text = font.plainSubstrByWidth(label.getString(), width - 2);
        graphics.drawString(font, text, x + (width - font.width(text)) / 2,
            y + (TAB_HEIGHT - 8) / 2, selected ? TEXT : HINT, false);
    }

    private static void drawWrapped(
        GuiGraphics graphics, Font font, String text, int x, int y, int width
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
            graphics.drawString(font, lines.get(i), x, y + i * 10, HINT, false);
        }
    }

    private static void ensureItems() {
        String key = selectedType + "|" + selectedJob + "|" + pickerSlot;
        if (key.equals(cacheKey)) {
            return;
        }
        cacheKey = key;
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ItemStack stack = new ItemStack(item);
            if (stack.isEmpty()) {
                continue;
            }
            if (LogisticsService.isAllowedForSlot(selectedJob, pickerSlot, stack)) {
                items.add(item);
            }
        }
        items.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).toString()));
        cachedItems = items;
        filteredKey = "";
    }

    private static void ensureFiltered() {
        ensureItems();
        String key = cacheKey + "|" + search;
        if (key.equals(filteredKey)) {
            return;
        }
        filteredKey = key;
        String query = search.toLowerCase(Locale.ROOT).trim();
        if (query.isEmpty()) {
            filteredItems = cachedItems;
            return;
        }
        List<Item> result = new ArrayList<>();
        for (Item item : cachedItems) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString().toLowerCase(Locale.ROOT);
            String name = new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT);
            if (id.contains(query) || name.contains(query)) {
                result.add(item);
            }
        }
        filteredItems = result;
    }

    public static boolean handleCharTyped(char character, int modifiers) {
        if (pickerSlot == null || Character.isISOControl(character)) {
            return false;
        }
        if (search.length() < 48) {
            search += character;
            page = 0;
        }
        return true;
    }

    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (pickerSlot == null) {
            return false;
        }
        if (key == 256) {
            pickerSlot = null;
            search = "";
            return true;
        }
        if (key == 259) {
            if (!search.isEmpty()) {
                search = search.substring(0, search.offsetByCodePoints(search.length(), -1));
                page = 0;
            }
            return true;
        }
        return true;
    }

    public static boolean mouseScrolled(
        MapScreen screen, double mouseX, double mouseY, double scrollY
    ) {
        if (pickerSlot == null || !isOver(screen, mouseX, mouseY)) {
            return false;
        }
        ensureFiltered();
        int height = panelHeight(screen);
        int listTop = PANEL_Y + 20 + 34 + 18;
        int bottomY = PANEL_Y + height - 20;
        int rows = Math.max(1, (bottomY - listTop - 2) / ROW_HEIGHT);
        int pageCount = Math.max(1, (filteredItems.size() + rows - 1) / rows);
        if (scrollY != 0.0D) {
            page = Math.max(0, Math.min(pageCount - 1,
                page + (scrollY > 0.0D ? -1 : 1)));
        }
        return true;
    }

    public static boolean mouseClicked(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!isOver(screen, mouseX, mouseY)) {
            return false;
        }
        if (button != 0) {
            return true;
        }
        if (pickerSlot == null) {
            int x = PANEL_X;
            int y = PANEL_Y;
            int width = panelWidth(screen);
            int tabsTop = y + 20;
            List<String> types = LogisticsRules.BUILDING_TYPES;
            int typeWidth = (width - 8 - (types.size() - 1) * 2) / types.size();
            if (mouseY >= tabsTop && mouseY < tabsTop + TAB_HEIGHT) {
                int index = (int) ((mouseX - x - 4) / (typeWidth + 2));
                if (index >= 0 && index < types.size()) {
                    selectedType = types.get(index);
                    List<String> jobs = LogisticsRules.jobsFor(selectedType);
                    if (!jobs.contains(selectedJob)) {
                        selectedJob = jobs.get(0);
                    }
                    return true;
                }
            }
            List<String> jobs = LogisticsRules.jobsFor(selectedType);
            int jobsTop = tabsTop + TAB_HEIGHT + 3;
            int jobWidth = (width - 8 - (jobs.size() - 1) * 2) / jobs.size();
            if (mouseY >= jobsTop && mouseY < jobsTop + TAB_HEIGHT) {
                int index = (int) ((mouseX - x - 4) / (jobWidth + 2));
                if (index >= 0 && index < jobs.size()) {
                    selectedJob = jobs.get(index);
                    return true;
                }
            }
            int rowY = jobsTop + TAB_HEIGHT + 5;
            for (String slot : LogisticsRules.slotsFor(selectedJob)) {
                if (mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
                    pickerSlot = slot;
                    search = "";
                    page = 0;
                    cacheKey = "";
                    return true;
                }
                rowY += ROW_HEIGHT + 1;
            }
            return true;
        }
        int x = PANEL_X;
        int y = PANEL_Y;
        int width = panelWidth(screen);
        int height = panelHeight(screen);
        int backX = x + width - 50;
        if (mouseX >= backX && mouseX < backX + 44 && mouseY >= y + 3 && mouseY < y + 15) {
            pickerSlot = null;
            search = "";
            return true;
        }
        int optionY = y + 20;
        int optionWidth = width - 12;
        if (mouseX >= x + 6 && mouseX < x + 6 + optionWidth) {
            if (mouseY >= optionY && mouseY < optionY + 14) {
                setRule(selectedType, selectedJob, pickerSlot, LogisticsRules.AUTO, "");
                pickerSlot = null;
                search = "";
                return true;
            }
            if (mouseY >= optionY + 16 && mouseY < optionY + 30) {
                setRule(selectedType, selectedJob, pickerSlot, LogisticsRules.NONE, "");
                pickerSlot = null;
                search = "";
                return true;
            }
        }
        int searchY = optionY + 34;
        int listTop = searchY + 18;
        int bottomY = y + height - 20;
        int rows = Math.max(1, (bottomY - listTop - 2) / ROW_HEIGHT);
        ensureFiltered();
        int pageCount = Math.max(1, (filteredItems.size() + rows - 1) / rows);
        if (pageCount > 1 && mouseY >= bottomY && mouseY < bottomY + 14) {
            if (mouseX >= x + 6 && mouseX < x + 52) {
                page = Math.max(0, page - 1);
                return true;
            }
            if (mouseX >= x + width - 52 && mouseX < x + width - 6) {
                page = Math.min(pageCount - 1, page + 1);
                return true;
            }
        }
        if (mouseY >= listTop && mouseY < bottomY) {
            int row = (int) ((mouseY - listTop) / ROW_HEIGHT);
            int index = page * rows + row;
            if (row >= 0 && row < rows && index >= 0 && index < filteredItems.size()) {
                Item item = filteredItems.get(index);
                String id = BuiltInRegistries.ITEM.getKey(item).toString();
                setRule(selectedType, selectedJob, pickerSlot, LogisticsRules.EXACT, id);
                pickerSlot = null;
                search = "";
                return true;
            }
        }
        return true;
    }
}
