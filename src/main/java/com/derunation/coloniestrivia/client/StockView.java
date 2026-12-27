package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.mixin.MapScreenAccessor;
import com.derunation.coloniestrivia.network.RemoteStockRequestMessage;
import com.derunation.coloniestrivia.network.RemoteStockResponseMessage;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.crafting.ItemStorage;
import dev.diorama.MapScreen;
import dev.diorama.render.MapViewport;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Map stockpile daily report ("<colony>·库存日报").
 *
 * <p>This view is independent of the Sand Table map UI. When the Logistics Dispatch research gate
 * is enabled it is the only gate for the stock feature; while the gate is disabled the page is
 * available for testing without either research. The server generates one report every in-game
 * day at day time 0 and keeps ten days per colony. Opening this page only reads the newest stored
 * report; it never starts a scan.</p>
 *
 * <p>The list is a five-column grid of item icons and counts (no inline names; names and counts
 * appear in the hover tooltip). The search bar first does a normal case-insensitive substring
 * match and then delegates to Just Enough Characters' {@code Match.contains} for pinyin/initial
 * search when that mod is installed.</p>
 */
public final class StockView {
    private static final int BUTTON_Y = 20;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_GAP = 2;
    private static final int PANEL_X = 6;
    private static final int PANEL_Y = 42;
    private static final int PANEL_BOTTOM_MARGIN = 18;
    private static final int PANEL_MAX_WIDTH = 300;
    private static final int HEADER_HEIGHT = 48;
    private static final int ROW_HEIGHT = 30;
    private static final int COLUMNS = 5;
    private static final int ICON_SIZE = 16;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int PANEL_BACKGROUND = 0xE6101420;
    private static final int PANEL_BORDER = 0xFF303B54;
    private static final int ROW_HOVER = 0x804B6EA8;
    private static final int ACTIVE_FRAME = 0xFF39A7FF;
    private static final int COUNT_COLOR = 0xFFFFFFFF;
    private static final int STATUS_COLOR = 0xFFB8C4D8;
    private static final int ERROR_COLOR = 0xFFFF6B6B;
    private static final int WARNING_COLOR = 0xFFFFB84D;
    private static final boolean ENFORCE_RESEARCH_GATE = false;
    private static final WeakHashMap<MapScreen, Buttons> BUTTONS = new WeakHashMap<>();
    private static final LinkedHashMap<ItemStorage, StockEntry> ENTRIES = new LinkedHashMap<>();
    private static final List<StockEntry> FILTERED = new ArrayList<>();

    private static boolean active;
    private static MapScreen owner;
    private static EditBox searchBox;
    private static int requestId;
    private static int colonyId = -1;
    private static String colonyName = "";
    private static String errorKey = "";
    private static boolean loading;
    private static boolean done;
    private static long reportDay = -1L;
    private static int totalBuildings;
    private static int scannedBuildings;
    private static int skippedContainers;
    private static int scrollOffset;
    private static boolean draggingScrollbar;

    private StockView() {
    }

    private record StockEntry(ItemStack stack, long count) {
    }

    private static final class Buttons {
        private final WeakReference<MapScreen> screen;
        private final Button stock;
        private final Button exit;

        private Buttons(MapScreen screen) {
            this.screen = new WeakReference<>(screen);
            this.stock = Button.builder(Component.translatable("coloniestrivia.map.stock"), button -> {
            }).size(32, BUTTON_HEIGHT).build();
            this.exit = Button.builder(Component.translatable("coloniestrivia.planner.exit"), button -> {
            }).size(32, BUTTON_HEIGHT).build();
        }
    }

    private static Buttons buttons(MapScreen screen) {
        return BUTTONS.computeIfAbsent(screen, Buttons::new);
    }

    /**
     * The Logistics Dispatch research gate. It is wired through this method at every stock entry
     * point and is the feature's only gate when enabled (no Sand Table requirement). For now
     * enforcement is intentionally off so the page can be tested without completing the research.
     */
    public static boolean isUnlocked() {
        return !ENFORCE_RESEARCH_GATE
            || ResearchAccess.isUnlockedInAnyManagedColony(ResearchAccess.LOGISTICS_DISPATCH);
    }

    public static boolean isActive() {
        return active;
    }

    private static int panelWidth(MapScreen screen) {
        return Math.max(100, Math.min(PANEL_MAX_WIDTH, screen.width - 12));
    }

    private static int panelHeight(MapScreen screen) {
        return Math.max(96, screen.height - PANEL_Y - PANEL_BOTTOM_MARGIN);
    }

    private static int rowsTop() {
        return PANEL_Y + HEADER_HEIGHT;
    }

    private static int listBottom(MapScreen screen) {
        return PANEL_Y + panelHeight(screen) - 4;
    }

    private static int visibleRows(MapScreen screen) {
        return Math.max(1, (listBottom(screen) - rowsTop()) / ROW_HEIGHT);
    }

    private static int totalRows() {
        return (FILTERED.size() + COLUMNS - 1) / COLUMNS;
    }

    private static int maxScroll(MapScreen screen) {
        return Math.max(0, totalRows() - visibleRows(screen));
    }

    private static int scrollbarX(MapScreen screen) {
        return PANEL_X + panelWidth(screen) - SCROLLBAR_WIDTH - 3;
    }

    private static int thumbHeight(MapScreen screen) {
        int total = totalRows();
        if (total <= 0) {
            return 12;
        }
        int trackHeight = listBottom(screen) - rowsTop();
        return Math.max(12, trackHeight * Math.min(visibleRows(screen), total) / total);
    }

    private static boolean scrollbarContains(MapScreen screen, double mouseX, double mouseY) {
        return maxScroll(screen) > 0 && mouseX >= scrollbarX(screen) - 2
            && mouseX < scrollbarX(screen) + SCROLLBAR_WIDTH + 2
            && mouseY >= rowsTop() && mouseY < listBottom(screen);
    }

    private static void scrollFromMouse(MapScreen screen, double mouseY) {
        int max = maxScroll(screen);
        if (max <= 0) {
            scrollOffset = 0;
            return;
        }
        int trackTop = rowsTop();
        int trackHeight = listBottom(screen) - trackTop;
        int thumb = thumbHeight(screen);
        double travel = Math.max(1.0D, trackHeight - thumb);
        double t = (mouseY - trackTop - thumb / 2.0D) / travel;
        scrollOffset = (int) Math.round(Math.max(0.0D, Math.min(1.0D, t)) * max);
    }

    private static boolean insidePanel(MapScreen screen, double mouseX, double mouseY) {
        return mouseX >= PANEL_X && mouseX < PANEL_X + panelWidth(screen)
            && mouseY >= PANEL_Y && mouseY < PANEL_Y + panelHeight(screen);
    }

    private static boolean insideSearchBox(MapScreen screen, double mouseX, double mouseY) {
        return mouseX >= PANEL_X + 6 && mouseX < PANEL_X + panelWidth(screen) - 6
            && mouseY >= PANEL_Y + 17 && mouseY < PANEL_Y + 17 + 14;
    }

    private static boolean isDioramaDrawing(MapScreen screen) {
        var draw = ((MapScreenAccessor) (Object) screen).coloniestrivia$getDrawMode();
        return draw != null && draw.active();
    }

    private static boolean planningEntryShown(MapScreen screen) {
        return BuildPlanner.isSandTableUnlocked() && BuildPlanner.isPlanningUnlocked()
            && !BuildPlanner.isActive() && !isDioramaDrawing(screen);
    }

    private static int[] buttonMetrics(MapScreen screen) {
        MapScreenAccessor accessor = (MapScreenAccessor) (Object) screen;
        int[] tabX = accessor.coloniestrivia$tabX();
        int[] tabWidth = accessor.coloniestrivia$tabWidth();
        int startX = tabWidth.length > 0 && tabWidth[0] > 0 ? tabX[0] : 2;
        int width = tabWidth.length > 0 && tabWidth[0] > 0 ? tabWidth[0] : 34;
        return new int[]{startX, width};
    }

    private static void layoutButtons(MapScreen screen, Buttons buttons) {
        int[] metrics = buttonMetrics(screen);
        int startX = metrics[0];
        int width = metrics[1];
        buttons.stock.setWidth(width);
        buttons.stock.setHeight(BUTTON_HEIGHT);
        buttons.exit.setWidth(width);
        buttons.exit.setHeight(BUTTON_HEIGHT);
        if (active) {
            buttons.exit.setPosition(startX, BUTTON_Y);
            buttons.stock.setPosition(startX + width + BUTTON_GAP, BUTTON_Y);
        } else {
            int stockX = planningEntryShown(screen) ? startX + width + BUTTON_GAP : startX;
            buttons.stock.setPosition(stockX, BUTTON_Y);
            buttons.exit.setPosition(-1000, -1000);
        }
    }

    private static void drawActiveFrame(GuiGraphics graphics, Button button) {
        int x = button.getX();
        int y = button.getY();
        int w = button.getWidth();
        int h = button.getHeight();
        graphics.fill(x, y, x + w, y + 1, ACTIVE_FRAME);
        graphics.fill(x, y + h - 1, x + w, y + h, ACTIVE_FRAME);
        graphics.fill(x, y, x + 1, y + h, ACTIVE_FRAME);
        graphics.fill(x + w - 1, y, x + w, y + h, ACTIVE_FRAME);
    }

    private static EditBox searchBox() {
        if (searchBox == null) {
            searchBox = new EditBox(Minecraft.getInstance().font, 0, 0, 100, 14,
                Component.translatable("coloniestrivia.stock.search"));
            searchBox.setBordered(true);
            searchBox.setMaxLength(64);
            searchBox.setHint(Component.translatable("coloniestrivia.stock.search.hint"));
            searchBox.setResponder(value -> rebuildFiltered());
        }
        return searchBox;
    }

    /** Called at MapScreen render TAIL after the planner UI. Works without the Sand Table gate. */
    public static boolean render(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick
    ) {
        if (active && BuildPlanner.isActive()) {
            exit();
        }
        if (active && owner != null && owner != screen) {
            reset();
        }
        Buttons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        if (!active) {
            if (!isUnlocked() || BuildPlanner.isActive() || isDioramaDrawing(screen)) {
                return false;
            }
            buttons.stock.render(graphics, mouseX, mouseY, partialTick);
            graphics.flush();
            return true;
        }
        if (!isUnlocked()) {
            exit();
            return false;
        }
        renderPanel(screen, graphics, mouseX, mouseY, partialTick);
        buttons.exit.render(graphics, mouseX, mouseY, partialTick);
        buttons.stock.render(graphics, mouseX, mouseY, partialTick);
        drawActiveFrame(graphics, buttons.stock);
        graphics.flush();
        return true;
    }

    /** Draws the same dark rectangle over the map that the planner uses behind its panels. */
    public static void renderMapMask(MapScreen screen, GuiGraphics graphics) {
        if (!active) {
            return;
        }
        MapViewport.View view = screen.view();
        if (view == null) {
            return;
        }
        int top = view.y() + 16;
        int bottom = view.y() + view.height() - 14;
        if (bottom > top) {
            graphics.fill(view.x(), top, view.x() + view.width(), bottom, 0x99000000);
        }
    }

    private static Component statusComponent() {
        if (!errorKey.isEmpty()) {
            return Component.translatable(errorKey);
        }
        if (!done) {
            return Component.translatable("coloniestrivia.stock.loading");
        }
        if (reportDay < 0) {
            return Component.translatable("coloniestrivia.stock.no_report");
        }
        Component status = Component.translatable(
            "coloniestrivia.stock.report_status", Long.toString(reportDay), scannedBuildings, ENTRIES.size()
        );
        if (skippedContainers > 0) {
            status = status.copy().append(Component.translatable(
                "coloniestrivia.stock.skipped", skippedContainers
            ));
        }
        return status;
    }

    private static int statusColor() {
        if (!errorKey.isEmpty()) {
            return ERROR_COLOR;
        }
        if (done && reportDay < 0) {
            return WARNING_COLOR;
        }
        return STATUS_COLOR;
    }

    private static void renderPanel(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick
    ) {
        Font font = Minecraft.getInstance().font;
        int x = PANEL_X;
        int y = PANEL_Y;
        int w = panelWidth(screen);
        int h = panelHeight(screen);
        int bottom = y + h;
        graphics.fill(x, y, x + w, bottom, PANEL_BACKGROUND);
        graphics.fill(x, y, x + w, y + 1, PANEL_BORDER);
        graphics.fill(x, bottom - 1, x + w, bottom, PANEL_BORDER);
        graphics.fill(x, y, x + 1, bottom, PANEL_BORDER);
        graphics.fill(x + w - 1, y, x + w, bottom, PANEL_BORDER);

        String reportTitle = Component.translatable("coloniestrivia.stock.report_title").getString();
        String separator = Component.translatable("coloniestrivia.stock.title_separator").getString();
        String title = colonyName.isEmpty() ? reportTitle : colonyName + separator + reportTitle;
        graphics.drawString(font, font.plainSubstrByWidth(title, w - 12),
            x + 6, y + 5, 0xFFFFFFFF, false);

        EditBox box = searchBox();
        box.setPosition(x + 6, y + 17);
        box.setWidth(w - 12);
        box.setFocused(true);
        box.render(graphics, mouseX, mouseY, partialTick);

        Component status = statusComponent();
        graphics.drawString(font, font.plainSubstrByWidth(status.getString(), w - 12),
            x + 6, y + 35, statusColor(), false);

        int gridTop = rowsTop();
        int gridBottom = listBottom(screen);
        int visible = visibleRows(screen);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll(screen)));
        int innerLeft = x + 3;
        int innerWidth = w - 6 - SCROLLBAR_WIDTH - 4;
        int cellWidth = Math.max(1, innerWidth / COLUMNS);
        int hovered = -1;
        if (mouseX >= innerLeft && mouseX < innerLeft + cellWidth * COLUMNS
            && mouseY >= gridTop && mouseY < gridBottom) {
            int col = (mouseX - innerLeft) / cellWidth;
            int row = (mouseY - gridTop) / ROW_HEIGHT;
            if (col >= 0 && col < COLUMNS && row >= 0 && row < visible) {
                int index = (scrollOffset + row) * COLUMNS + col;
                if (index >= 0 && index < FILTERED.size()) {
                    hovered = index;
                }
            }
        }
        for (int row = 0; row < visible; row++) {
            int first = (scrollOffset + row) * COLUMNS;
            if (first >= FILTERED.size()) {
                break;
            }
            int rowY = gridTop + row * ROW_HEIGHT;
            for (int col = 0; col < COLUMNS; col++) {
                int index = first + col;
                if (index >= FILTERED.size()) {
                    break;
                }
                int cellX = innerLeft + col * cellWidth;
                if (index == hovered) {
                    graphics.fill(cellX + 1, rowY, cellX + cellWidth - 1, rowY + ROW_HEIGHT, ROW_HOVER);
                }
                StockEntry entry = FILTERED.get(index);
                int iconX = cellX + (cellWidth - ICON_SIZE) / 2;
                graphics.renderItem(entry.stack(), iconX, rowY + 2);
                String countText = String.format(Locale.ROOT, "%,d", entry.count());
                int countX = cellX + (cellWidth - font.width(countText)) / 2;
                graphics.drawString(font, countText, countX, rowY + 19, COUNT_COLOR, false);
            }
        }
        if (FILTERED.isEmpty() && done && errorKey.isEmpty() && reportDay >= 0) {
            Component hint = Component.translatable(
                ENTRIES.isEmpty() ? "coloniestrivia.stock.empty" : "coloniestrivia.stock.no_match"
            );
            String hintText = font.plainSubstrByWidth(hint.getString(), w - 20);
            graphics.drawString(font, hintText, x + (w - font.width(hintText)) / 2,
                gridTop + 10, STATUS_COLOR, false);
        }
        int maxScroll = maxScroll(screen);
        if (maxScroll > 0) {
            int trackX = scrollbarX(screen);
            int trackHeight = gridBottom - gridTop;
            graphics.fill(trackX, gridTop, trackX + SCROLLBAR_WIDTH, gridBottom, 0xFF303044);
            int thumb = thumbHeight(screen);
            int thumbY = gridTop + (int) Math.round(
                (trackHeight - thumb) * (scrollOffset / (double) maxScroll)
            );
            graphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumb,
                draggingScrollbar ? 0xFFFFFFFF : 0xFF8FA8D8);
        }
        if (hovered >= 0 && !ResearchAccess.isNoticeActive()) {
            StockEntry entry = FILTERED.get(hovered);
            screen.setTooltipForNextRenderPass(Component.literal(
                entry.stack().getHoverName().getString() + " × "
                    + String.format(Locale.ROOT, "%,d", entry.count())
            ));
        }
    }

    /** Called before the planner's own click handling. Works without the Sand Table gate. */
    public static boolean mouseClicked(MapScreen screen, double mouseX, double mouseY, int button) {
        if (active) {
            if (owner != null && owner != screen) {
                reset();
                return false;
            }
            if (insideSearchBox(screen, mouseX, mouseY)) {
                EditBox box = searchBox();
                box.mouseClicked(mouseX, mouseY, button);
                box.setFocused(true);
                return true;
            }
            if (button == 0 && scrollbarContains(screen, mouseX, mouseY)) {
                draggingScrollbar = true;
                scrollFromMouse(screen, mouseY);
                return true;
            }
            Buttons buttons = buttons(screen);
            layoutButtons(screen, buttons);
            if (buttons.exit.isMouseOver(mouseX, mouseY) || buttons.stock.isMouseOver(mouseX, mouseY)) {
                if (button == 0) {
                    exit();
                }
                return true;
            }
            return insidePanel(screen, mouseX, mouseY);
        }
        if (!isUnlocked() || BuildPlanner.isActive() || isDioramaDrawing(screen)) {
            return false;
        }
        Buttons buttons = buttons(screen);
        layoutButtons(screen, buttons);
        if (buttons.stock.isMouseOver(mouseX, mouseY)) {
            if (button == 0) {
                enter(screen);
            }
            return true;
        }
        return false;
    }

    public static boolean mouseDragged(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!active || button != 0 || !draggingScrollbar) {
            return false;
        }
        if (owner != null && owner != screen) {
            draggingScrollbar = false;
            return false;
        }
        scrollFromMouse(screen, mouseY);
        return true;
    }

    public static boolean mouseReleased(
        MapScreen screen, double mouseX, double mouseY, int button
    ) {
        if (!active || button != 0 || !draggingScrollbar) {
            return false;
        }
        draggingScrollbar = false;
        return true;
    }

    public static boolean mouseScrolled(
        MapScreen screen, double mouseX, double mouseY, double scrollY
    ) {
        if (!active || (owner != null && owner != screen)) {
            return false;
        }
        if (!insidePanel(screen, mouseX, mouseY)) {
            return false;
        }
        if (scrollY != 0.0D) {
            int max = maxScroll(screen);
            scrollOffset = Math.max(0, Math.min(max,
                scrollOffset + (scrollY > 0.0D ? -1 : 1)));
        }
        return true;
    }

    public static boolean handleKeyPressed(int key, int scanCode, int modifiers) {
        if (!active) {
            return false;
        }
        if (key == 256) {
            exit();
            return true;
        }
        searchBox().keyPressed(key, scanCode, modifiers);
        return true;
    }

    public static boolean handleCharTyped(char character, int modifiers) {
        if (!active) {
            return false;
        }
        searchBox().charTyped(character, modifiers);
        return true;
    }

    private static void enter(MapScreen screen) {
        if (!isUnlocked() || BuildPlanner.isActive()) {
            return;
        }
        HutPicker.close();
        clearState();
        active = true;
        owner = screen;
        EditBox box = searchBox();
        box.setValue("");
        box.setFocused(true);
        requestId++;
        IColonyView colony = findTargetColony();
        if (colony == null) {
            errorKey = "coloniestrivia.stock.no_colony";
            done = true;
            loading = false;
            return;
        }
        colonyId = colony.getID();
        colonyName = colony.getName();
        loading = true;
        done = false;
        new RemoteStockRequestMessage(requestId, colonyId).sendToServer();
    }

    private static IColonyView findTargetColony() {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return null;
        }
        IColonyView atPlayer = IColonyManager.getInstance().getColonyView(
            minecraft.level, player.blockPosition()
        );
        if (canInspect(atPlayer, player)) {
            return atPlayer;
        }
        for (IColonyView colony : IColonyManager.getInstance().getColonyViews(minecraft.level)) {
            if (canInspect(colony, player)) {
                return colony;
            }
        }
        return null;
    }

    private static boolean canInspect(IColonyView colony, Player player) {
        return colony != null && colony.getPermissions() != null
            && colony.getPermissions().isColonyMember(player)
            && colony.getPermissions().hasPermission(player, Action.ACCESS_HUTS);
    }

    public static void handleResponse(RemoteStockResponseMessage message) {
        if (message == null || !active || message.requestId() != requestId) {
            return;
        }
        if (!message.ok()) {
            errorKey = message.error().isEmpty()
                ? "coloniestrivia.stock.error.not_found" : message.error();
            loading = false;
            done = true;
            return;
        }
        errorKey = "";
        totalBuildings = message.totalBuildings();
        scannedBuildings = message.scannedBuildings();
        skippedContainers = message.skippedContainers();
        reportDay = message.day();
        loading = !message.done();
        done = message.done();
        List<ItemStack> stacks = message.stacks();
        long[] counts = message.counts();
        int size = Math.min(stacks.size(), counts.length);
        for (int i = 0; i < size; i++) {
            ItemStack stack = stacks.get(i);
            if (stack == null || stack.isEmpty()) {
                continue;
            }
            ItemStack display = stack.copyWithCount(1);
            ENTRIES.put(new ItemStorage(display), new StockEntry(display, Math.max(0L, counts[i])));
        }
        rebuildFiltered();
    }

    private static void rebuildFiltered() {
        FILTERED.clear();
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        for (StockEntry entry : ENTRIES.values()) {
            if (matchesQuery(entry, query)) {
                FILTERED.add(entry);
            }
        }
        scrollOffset = 0;
    }

    private static boolean matchesQuery(StockEntry entry, String query) {
        if (query.isEmpty()) {
            return true;
        }
        String name = entry.stack().getHoverName().getString();
        if (name.toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        var itemId = BuiltInRegistries.ITEM.getKey(entry.stack().getItem());
        if (itemId != null && itemId.toString().contains(query)) {
            return true;
        }
        return JecSearch.contains(name, query);
    }

    /**
     * Soft integration with Just Enough Characters 5.x. Match.contains(name, query) runs JEC's
     * normalized phonetic matcher (full pinyin, initials and configured fuzzy rules). If JEC is
     * not installed or its API changes, plain substring search above remains available.
     */
    private static final class JecSearch {
        private static boolean resolved;
        private static Method contains;

        private static boolean contains(String text, String query) {
            if (!resolved) {
                resolved = true;
                try {
                    Class<?> match = Class.forName("me.towdium.jecharacters.utils.Match");
                    contains = match.getMethod("contains", String.class, CharSequence.class);
                } catch (Throwable ignored) {
                    contains = null;
                }
            }
            if (contains == null) {
                return false;
            }
            try {
                Object result = contains.invoke(null, text, query);
                return result instanceof Boolean matched && matched;
            } catch (Throwable ignored) {
                contains = null;
                return false;
            }
        }
    }

    public static void exit() {
        active = false;
        owner = null;
        draggingScrollbar = false;
        if (searchBox != null) {
            searchBox.setFocused(false);
        }
        clearState();
    }

    public static void reset() {
        active = false;
        owner = null;
        draggingScrollbar = false;
        if (searchBox != null) {
            searchBox.setFocused(false);
        }
        clearState();
    }

    private static void clearState() {
        ENTRIES.clear();
        FILTERED.clear();
        scrollOffset = 0;
        draggingScrollbar = false;
        colonyId = -1;
        colonyName = "";
        errorKey = "";
        loading = false;
        done = false;
        reportDay = -1L;
        totalBuildings = 0;
        scannedBuildings = 0;
        skippedContainers = 0;
    }
}
