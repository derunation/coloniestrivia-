package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.client.tooltip.DecorationTooltip;
import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.derunation.coloniestrivia.client.tooltip.MapTooltips;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import dev.diorama.MapScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * Small map popup opened by the first click on a hut or decoration icon. It lists the clicked
 * marker and its near/overlapped/child markers; clicking a row opens the matching GUI.
 *
 * <p>The list is capped at five visible rows and gains a draggable scrollbar plus mouse-wheel
 * scrolling when more entries exist. Hovering a row keeps a background on the row, and MapIcons
 * draws the bright hover background/frame on the matching map icon (temporarily revealing an
 * overlap-hidden hut). Child-hut rows are indented by 8 pixels under their main building.</p>
 */
public final class HutPicker {
    private static final double SELECT_RADIUS = 8.0;
    private static final int PADDING = 5;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 5;
    private static final int CHILD_INDENT = 4;
    private static final int ROW_HEIGHT = 20;
    private static final int MAX_VISIBLE_ROWS = 5;
    private static final int MIN_WIDTH = 112;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_GAP = 3;
    private static final int BORDER = 0xFFB2B2D0;
    private static final int BACKGROUND = 0xF0181825;
    static final int HOVER_BORDER = 0xFFFFD66B;
    static final int HOVER_BACKGROUND = 0xA03E3E86;
    private static final int SCROLL_TRACK = 0xFF303044;
    private static final int SCROLL_THUMB = 0xFFB2B2D0;

    private static MapScreen owner;
    private static List<Entry> entries = List.of();
    private static int x;
    private static int y;
    private static int width;
    private static int height;
    private static int scrollOffset;
    private static boolean draggingScrollbar;
    private static MapIcon hoveredMarker;

    private HutPicker() {
    }

    public static void open(MapScreen screen, double mouseX, double mouseY, MapIcon clicked) {
        List<MapIcon> candidates = switch (clicked.kind()) {
            case HUT -> MapIcons.hutCandidatesNear(screen, mouseX, mouseY, SELECT_RADIUS, clicked);
            case DECORATION -> MapIcons.decorationCandidatesNear(screen, mouseX, mouseY, SELECT_RADIUS, clicked);
            case FARM_FIELD, PLANTATION_FIELD -> MapIcons.fieldCandidatesNear(screen, mouseX, mouseY, SELECT_RADIUS, clicked);
        };
        if (candidates.isEmpty()) {
            return;
        }
        List<Entry> built = new ArrayList<>(candidates.size());
        for (MapIcon marker : candidates) {
            built.add(new Entry(
                marker, labelFor(marker), marker.icon(),
                marker.kind() == MapIcon.Kind.HUT && marker.parentPos() != null
            ));
        }

        Font font = Minecraft.getInstance().font;
        int textWidth = 0;
        boolean hasChild = false;
        for (Entry entry : built) {
            textWidth = Math.max(textWidth, font.width(entry.label()));
            hasChild |= entry.child();
        }
        boolean needsScrollbar = built.size() > MAX_VISIBLE_ROWS;
        int scrollbarSpace = needsScrollbar ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0;
        int indentSpace = hasChild ? CHILD_INDENT : 0;
        int desiredWidth = Math.max(MIN_WIDTH, textWidth + PADDING * 2 + ICON_SIZE + ICON_GAP + indentSpace + scrollbarSpace);
        width = Math.min(desiredWidth, Math.max(80, screen.width - 8));
        height = PADDING * 2 + Math.min(built.size(), MAX_VISIBLE_ROWS) * ROW_HEIGHT;

        int px = (int)Math.round(mouseX) + 10;
        if (px + width > screen.width - 4) {
            px = (int)Math.round(mouseX) - 10 - width;
        }
        int py = (int)Math.round(mouseY) + 10;
        if (py + height > screen.height - 4) {
            py = (int)Math.round(mouseY) - 10 - height;
        }
        x = clamp(px, 4, Math.max(4, screen.width - width - 4));
        y = clamp(py, 4, Math.max(4, screen.height - height - 4));
        scrollOffset = 0;
        draggingScrollbar = false;
        hoveredMarker = null;
        owner = screen;
        entries = List.copyOf(built);
    }

    public static boolean isOpen() {
        return owner != null;
    }

    /** The marker under the pointer in an open picker; null when no row is hovered. */
    public static MapIcon hoveredMarker() {
        return hoveredMarker;
    }

    public static void close() {
        owner = null;
        entries = List.of();
        draggingScrollbar = false;
        hoveredMarker = null;
    }

    /** Called before drawing the map icons so a hovered hidden hut can be shown in this frame. */
    public static void updateHover(MapScreen screen, int mouseX, int mouseY) {
        if (owner == null) {
            hoveredMarker = null;
            return;
        }
        if (screen != owner) {
            close();
            return;
        }
        int index = entryAt(mouseX, mouseY);
        hoveredMarker = index >= 0 ? entries.get(index).marker() : null;
    }

    /**
     * @return true when the picker consumed this click; false lets the map/filter buttons handle
     *         it (the picker is closed first when the click was outside).
     */
    public static boolean mouseClicked(MapScreen screen, double mouseX, double mouseY, int button) {
        if (owner == null) {
            return false;
        }
        if (screen != owner) {
            close();
            return false;
        }
        if (button != 0) {
            close();
            return false;
        }
        if (scrollable() && scrollbarContains(mouseX, mouseY)) {
            draggingScrollbar = true;
            scrollFromMouse(mouseY);
            return true;
        }
        if (!inside(mouseX, mouseY)) {
            close();
            return false;
        }
        int index = entryAt(mouseX, mouseY);
        if (index >= 0) {
            MapIcon marker = entries.get(index).marker();
            close();
            MapIcons.select(marker);
        }
        return true;
    }

    public static boolean mouseDragged(MapScreen screen, double mouseX, double mouseY, int button) {
        if (owner == null || screen != owner || !draggingScrollbar || button != 0) {
            return false;
        }
        scrollFromMouse(mouseY);
        return true;
    }

    public static boolean mouseReleased(MapScreen screen, double mouseX, double mouseY, int button) {
        if (owner == null || screen != owner || !draggingScrollbar || button != 0) {
            return false;
        }
        draggingScrollbar = false;
        return true;
    }

    public static boolean mouseScrolled(MapScreen screen, double mouseX, double mouseY, double scrollY) {
        if (owner == null || screen != owner) {
            return false;
        }
        if (!inside(mouseX, mouseY)) {
            return false;
        }
        if (scrollY != 0.0D && scrollable()) {
            scrollOffset = clamp(scrollOffset + (scrollY > 0.0D ? -1 : 1), 0, maxScroll());
        }
        return true;
    }

    /** @return true when the popup was drawn and the caller should restore GUI depth afterwards. */
    public static boolean render(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (owner == null) {
            return false;
        }
        if (screen != owner || screen.view() == null) {
            close();
            return false;
        }
        Font font = Minecraft.getInstance().font;
        graphics.fill(x, y, x + width, y + height, BACKGROUND);
        graphics.fill(x, y, x + width, y + 1, BORDER);
        graphics.fill(x, y + height - 1, x + width, y + height, BORDER);
        graphics.fill(x, y, x + 1, y + height, BORDER);
        graphics.fill(x + width - 1, y, x + width, y + height, BORDER);

        int hovered = entryAt(mouseX, mouseY);
        int rowsTop = y + PADDING;
        int visibleRows = visibleRows();
        int contentRight = contentRight();
        for (int row = 0; row < visibleRows; row++) {
            int index = scrollOffset + row;
            Entry entry = entries.get(index);
            int rowY = rowsTop + row * ROW_HEIGHT;
            if (index == hovered) {
                // Row feedback is only a background; the bright frame is rendered around the map icon.
                graphics.fill(x + 1, rowY, contentRight, rowY + ROW_HEIGHT, HOVER_BACKGROUND);
            }
            int contentX = x + PADDING + (entry.child() ? CHILD_INDENT : 0);
            ItemStack icon = entry.icon();
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, contentX, rowY + 2);
                TroopCompositionClient.renderMarker(graphics, entry.marker(), contentX, rowY + 2);
            }
            graphics.drawString(
                font, entry.label(),
                contentX + ICON_SIZE + ICON_GAP, rowY + 5,
                index == hovered ? 0xFFFFFFFF : 0xFFE0E0E0, false
            );
        }

        if (scrollable()) {
            int trackX = trackX();
            int trackTop = y + PADDING;
            int trackHeight = trackHeight();
            graphics.fill(trackX, trackTop, trackX + SCROLLBAR_WIDTH, trackTop + trackHeight, SCROLL_TRACK);
            int thumbHeight = thumbHeight();
            int thumbY = thumbY();
            graphics.fill(
                trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight,
                draggingScrollbar ? 0xFFFFFFFF : SCROLL_THUMB
            );
        }
        graphics.flush();
        return true;
    }

    private static boolean inside(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static int entryAt(double mouseX, double mouseY) {
        int visibleRows = visibleRows();
        if (visibleRows == 0) {
            return -1;
        }
        if (mouseX < x + PADDING || mouseX >= contentRight()) {
            return -1;
        }
        int relativeY = (int)mouseY - (y + PADDING);
        if (relativeY < 0) {
            return -1;
        }
        int row = relativeY / ROW_HEIGHT;
        if (row >= visibleRows) {
            return -1;
        }
        int index = scrollOffset + row;
        return index >= 0 && index < entries.size() ? index : -1;
    }

    private static boolean scrollable() {
        return entries.size() > MAX_VISIBLE_ROWS;
    }

    private static int visibleRows() {
        return Math.min(MAX_VISIBLE_ROWS, entries.size());
    }

    private static int maxScroll() {
        return Math.max(0, entries.size() - MAX_VISIBLE_ROWS);
    }

    private static int scrollbarSpace() {
        return scrollable() ? SCROLLBAR_GAP + SCROLLBAR_WIDTH + 2 : 0;
    }

    /** Row content/background ends here; the scrollbar and its gap are outside this limit. */
    private static int contentRight() {
        return x + width - 1 - scrollbarSpace();
    }

    private static int trackX() {
        return x + width - PADDING - SCROLLBAR_WIDTH + 1;
    }

    private static int trackHeight() {
        return visibleRows() * ROW_HEIGHT;
    }

    private static int thumbHeight() {
        int trackHeight = trackHeight();
        return Math.max(14, trackHeight * visibleRows() / Math.max(1, entries.size()));
    }

    private static int thumbY() {
        if (!scrollable()) {
            return y + PADDING;
        }
        int range = trackHeight() - thumbHeight();
        int denominator = Math.max(1, maxScroll());
        return y + PADDING + (int)Math.round(range * (scrollOffset / (double)denominator));
    }

    private static boolean scrollbarContains(double mouseX, double mouseY) {
        return mouseX >= trackX() - 2 && mouseX <= x + width - PADDING + 2
            && mouseY >= y + PADDING && mouseY <= y + PADDING + trackHeight();
    }

    private static void scrollFromMouse(double mouseY) {
        if (!scrollable()) {
            return;
        }
        int range = trackHeight() - thumbHeight();
        if (range <= 0) {
            scrollOffset = 0;
            return;
        }
        double fraction = (mouseY - (y + PADDING) - thumbHeight() / 2.0D) / range;
        scrollOffset = clamp((int)Math.round(fraction * maxScroll()), 0, maxScroll());
    }

    private static Component labelFor(MapIcon marker) {
        if (marker.kind() == MapIcon.Kind.DECORATION) {
            return DecorationTooltip.title(marker);
        }
        if (marker.kind() == MapIcon.Kind.FARM_FIELD || marker.kind() == MapIcon.Kind.PLANTATION_FIELD) {
            List<Component> lines = MapTooltips.linesFor(marker);
            if (!lines.isEmpty()) {
                MutableComponent label = Component.empty();
                for (int i = 0; i < lines.size(); i++) {
                    if (i > 0) {
                        label.append(Component.translatable("coloniestrivia.tooltip.separator"));
                    }
                    label.append(lines.get(i));
                }
                return label;
            }
            return marker.icon().getHoverName();
        }
        IBuildingView building = IconLookup.building(marker);
        if (building != null && building.getBuildingType() != null) {
            return Component.translatable(
                "coloniestrivia.tooltip.hut",
                Component.translatable(building.getBuildingDisplayName()),
                building.getBuildingLevel()
            );
        }
        return marker.icon().getHoverName();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private record Entry(MapIcon marker, Component label, ItemStack icon, boolean child) {
    }
}
