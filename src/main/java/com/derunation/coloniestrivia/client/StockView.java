package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.mixin.MapScreenAccessor;
import com.derunation.coloniestrivia.network.RemoteStockCancelMessage;
import com.derunation.coloniestrivia.network.RemoteStockRequestMessage;
import com.derunation.coloniestrivia.network.RemoteStockResponseMessage;
import com.minecolonies.api.colony.IColonyManager;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.permissions.Action;
import com.minecolonies.api.crafting.ItemStorage;
import dev.diorama.MapScreen;
import dev.diorama.render.MapViewport;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Map-wide stockpile overview. The "Stock" button is a peer of "Plan" on the map's top-left
 * toolbar; entering the view darkens the map with the same mask as the planner and shows a large
 * scrollable list of item icon, name and colony-wide rack total on the left.
 *
 * <p>The Logistics Dispatch research gate is wired through {@link #isUnlocked()}, which every
 * stock entry point calls. Enforcement is intentionally left off while the feature is being tested;
 * flip {@code ENFORCE_RESEARCH_GATE} to require the research.</p>
 */
public final class StockView {
    private static final int BUTTON_Y = 20;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_GAP = 2;
    private static final int PANEL_X = 6;
    private static final int PANEL_Y = 42;
    private static final int PANEL_BOTTOM_MARGIN = 18;
    private static final int PANEL_MAX_WIDTH = 300;
    private static final int HEADER_HEIGHT = 40;
    private static final int ROW_HEIGHT = 20;
    private static final int ICON_SIZE = 16;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final int PANEL_BACKGROUND = 0xE6101420;
    private static final int PANEL_BORDER = 0xFF303B54;
    private static final int ROW_HOVER = 0x804B6EA8;
    private static final int ACTIVE_FRAME = 0xFF39A7FF;
    private static final int COUNT_COLOR = 0xFFFFFFFF;
    private static final int NAME_COLOR = 0xFFE8ECF4;
    private static final int STATUS_COLOR = 0xFFB8C4D8;
    private static final int ERROR_COLOR = 0xFFFF6B6B;
    private static final boolean ENFORCE_RESEARCH_GATE = false;
    private static final WeakHashMap<MapScreen, Buttons> BUTTONS = new WeakHashMap<>();
    private static final LinkedHashMap<ItemStorage, StockEntry> ENTRIES = new LinkedHashMap<>();

    private static boolean active;
    private static MapScreen owner;
    private static int requestId;
    private static int colonyId = -1;
    private static String colonyName = "";
    private static String errorKey = "";
    private static boolean scanning;
    private static boolean done;
    private static boolean receivedAny;
    private static int totalBuildings;
    private static int scannedBuildings;
    private static int skippedContainers;
    private static int scrollOffset;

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
     * Logistics Dispatch gate. Not enforced yet, so the feature can be tested without completing
     * the research; the server still validates colony membership and hut access.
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
        return Math.max(80, screen.height - PANEL_Y - PANEL_BOTTOM_MARGIN);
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

    private static boolean insidePanel(MapScreen screen, double mouseX, double mouseY) {
        return mouseX >= PANEL_X && mouseX < PANEL_X + panelWidth(screen)
            && mouseY >= PANEL_Y && mouseY < PANEL_Y + panelHeight(screen);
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

    /** Called at MapScreen render TAIL after the planner UI. */
    public static boolean render(
        MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick
    ) {
        if (!BuildPlanner.isSandTableUnlocked()) {
            if (active) {
                reset();
            }
            return false;
        }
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
        renderPanel(screen, graphics, mouseX, mouseY);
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
        if (scanning) {
            if (!receivedAny) {
                return Component.translatable("coloniestrivia.stock.scanning.starting");
            }
            return Component.translatable("coloniestrivia.stock.scanning", scannedBuildings, totalBuildings);
        }
        if (done) {
            return Component.translatable("coloniestrivia.stock.done", scannedBuildings, ENTRIES.size());
        }
        return Component.empty();
    }

    private static void renderPanel(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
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

        var title = Component.translatable("coloniestrivia.stock.title");
        if (!colonyName.isEmpty()) {
            title = title.copy().append(Component.literal(" · " + colonyName));
        }
        graphics.drawString(font, font.plainSubstrByWidth(title.getString(), w - 12),
            x + 6, y + 5, 0xFFFFFFFF, false);
        Component status = statusComponent();
        graphics.drawString(font, font.plainSubstrByWidth(status.getString(), w - 12),
            x + 6, y + 17, errorKey.isEmpty() ? STATUS_COLOR : ERROR_COLOR, false);
        if (skippedContainers > 0 && errorKey.isEmpty()) {
            Component skipped = Component.translatable("coloniestrivia.stock.skipped", skippedContainers);
            graphics.drawString(font, font.plainSubstrByWidth(skipped.getString(), w - 12),
                x + 6, y + 28, STATUS_COLOR, false);
        }

        List<StockEntry> entries = new ArrayList<>(ENTRIES.values());
        int rowsTop = rowsTop();
        int listBottom = listBottom(screen);
        int visible = visibleRows(screen);
        scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, entries.size() - visible)));
        int hovered = -1;
        if (mouseX >= x && mouseX < x + w - SCROLLBAR_WIDTH - 2
            && mouseY >= rowsTop && mouseY < listBottom) {
            int row = (mouseY - rowsTop) / ROW_HEIGHT;
            int index = scrollOffset + row;
            if (index >= 0 && index < entries.size()) {
                hovered = index;
            }
        }
        for (int row = 0; row < visible; row++) {
            int index = scrollOffset + row;
            if (index >= entries.size()) {
                break;
            }
            int rowY = rowsTop + row * ROW_HEIGHT;
            if (index == hovered) {
                graphics.fill(x + 1, rowY, x + w - SCROLLBAR_WIDTH - 2, rowY + ROW_HEIGHT, ROW_HOVER);
            }
            StockEntry entry = entries.get(index);
            graphics.renderItem(entry.stack(), x + 6, rowY + 2);
            String countText = String.format(Locale.ROOT, "%,d", entry.count());
            int countWidth = font.width(countText);
            int countX = x + w - SCROLLBAR_WIDTH - 6 - countWidth;
            int nameX = x + 6 + ICON_SIZE + 6;
            int maxNameWidth = Math.max(16, countX - 6 - nameX);
            String name = entry.stack().getHoverName().getString();
            graphics.drawString(font, font.plainSubstrByWidth(name, maxNameWidth),
                nameX, rowY + 6, NAME_COLOR, false);
            graphics.drawString(font, countText, countX, rowY + 6, COUNT_COLOR, false);
        }
        if (entries.isEmpty() && !scanning && errorKey.isEmpty()) {
            Component empty = Component.translatable("coloniestrivia.stock.empty");
            graphics.drawString(font, font.plainSubstrByWidth(empty.getString(), w - 20),
                x + 10, rowsTop + 8, STATUS_COLOR, false);
        }
        if (entries.size() > visible) {
            int trackX = x + w - SCROLLBAR_WIDTH - 3;
            int trackHeight = listBottom - rowsTop;
            graphics.fill(trackX, rowsTop, trackX + SCROLLBAR_WIDTH, listBottom, 0xFF303044);
            int thumbHeight = Math.max(12, trackHeight * visible / entries.size());
            int scrollRange = entries.size() - visible;
            int thumbY = rowsTop + (int) Math.round(
                (trackHeight - thumbHeight) * (scrollRange <= 0 ? 0.0D : scrollOffset / (double) scrollRange)
            );
            graphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight, 0xFF8FA8D8);
        }
        if (hovered >= 0) {
            StockEntry entry = entries.get(hovered);
            screen.setTooltipForNextRenderPass(Component.literal(
                entry.stack().getHoverName().getString() + " × "
                    + String.format(Locale.ROOT, "%,d", entry.count())
            ));
        }
    }

    /** Called before the planner's own click handling. */
    public static boolean mouseClicked(MapScreen screen, double mouseX, double mouseY, int button) {
        if (!BuildPlanner.isSandTableUnlocked()) {
            if (active) {
                reset();
            }
            return false;
        }
        if (active) {
            if (owner != null && owner != screen) {
                reset();
                return false;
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
            int visible = visibleRows(screen);
            int max = Math.max(0, ENTRIES.size() - visible);
            scrollOffset = Math.max(0, Math.min(max, scrollOffset + (scrollY > 0.0D ? -1 : 1)));
        }
        return true;
    }

    public static boolean handleKeyPressed(int key) {
        if (key == 256 && active) {
            exit();
            return true;
        }
        return false;
    }

    private static void enter(MapScreen screen) {
        if (!BuildPlanner.isSandTableUnlocked() || !isUnlocked() || BuildPlanner.isActive()) {
            return;
        }
        HutPicker.close();
        clearState();
        active = true;
        owner = screen;
        IColonyView colony = findTargetColony();
        if (colony == null) {
            errorKey = "coloniestrivia.stock.no_colony";
            done = true;
            scanning = false;
            return;
        }
        colonyId = colony.getID();
        colonyName = colony.getName();
        requestId++;
        scanning = true;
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
        receivedAny = true;
        if (!message.ok()) {
            errorKey = message.error().isEmpty()
                ? "coloniestrivia.stock.error.not_found" : message.error();
            scanning = false;
            done = true;
            return;
        }
        errorKey = "";
        totalBuildings = message.totalBuildings();
        scannedBuildings = message.scannedBuildings();
        skippedContainers = message.skippedContainers();
        scanning = !message.done();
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
    }

    public static void exit() {
        if (active && requestId > 0) {
            new RemoteStockCancelMessage(requestId).sendToServer();
        }
        active = false;
        owner = null;
        clearState();
    }

    public static void reset() {
        if (active && requestId > 0) {
            new RemoteStockCancelMessage(requestId).sendToServer();
        }
        active = false;
        owner = null;
        clearState();
    }

    private static void clearState() {
        ENTRIES.clear();
        scrollOffset = 0;
        colonyId = -1;
        colonyName = "";
        errorKey = "";
        scanning = false;
        done = false;
        receivedAny = false;
        totalBuildings = 0;
        scannedBuildings = 0;
        skippedContainers = 0;
    }
}
