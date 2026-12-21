package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.client.tooltip.IconLookup;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import dev.diorama.MapScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Small map popup opened by the first click on a hut icon. It lists the clicked building and any
 * huts hidden near it by the overlap filter; clicking a row opens that building's MineColonies GUI.
 * The first click therefore never opens a GUI directly.
 */
public final class HutPicker {
    private static final double SELECT_RADIUS = 16.0;
    private static final int PADDING = 6;
    private static final int ICON_SIZE = 16;
    private static final int ICON_GAP = 5;
    private static final int TITLE_HEIGHT = 17;
    private static final int ROW_HEIGHT = 20;
    private static final int MIN_WIDTH = 112;
    private static final int BORDER = 0xFFB2B2D0;
    private static final int BACKGROUND = 0xF0181825;
    private static final int HOVER_BACKGROUND = 0x80454582;

    private static MapScreen owner;
    private static List<Entry> entries = List.of();
    private static int x;
    private static int y;
    private static int width;
    private static int height;

    private HutPicker() {
    }

    public static void open(MapScreen screen, double mouseX, double mouseY, MapIcon clicked) {
        List<MapIcon> candidates = MapIcons.hutCandidatesNear(screen, mouseX, mouseY, SELECT_RADIUS, clicked);
        if (candidates.isEmpty()) {
            return;
        }
        List<Entry> built = new ArrayList<>(candidates.size());
        for (MapIcon marker : candidates) {
            built.add(new Entry(marker, labelFor(marker), marker.icon()));
        }

        Font font = Minecraft.getInstance().font;
        int textWidth = font.width(Component.translatable("coloniestrivia.picker.title"));
        for (Entry entry : built) {
            textWidth = Math.max(textWidth, font.width(entry.label()));
        }
        int desiredWidth = Math.max(MIN_WIDTH, textWidth + PADDING * 2 + ICON_SIZE + ICON_GAP);
        width = Math.min(desiredWidth, Math.max(80, screen.width - 8));
        height = PADDING * 2 + TITLE_HEIGHT + built.size() * ROW_HEIGHT;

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
        owner = screen;
        entries = List.copyOf(built);
    }

    public static boolean isOpen() {
        return owner != null;
    }

    public static void close() {
        owner = null;
        entries = List.of();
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
        if (button != 0 || !inside(mouseX, mouseY)) {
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
        graphics.drawString(
            font, Component.translatable("coloniestrivia.picker.title"),
            x + PADDING, y + PADDING + 3, 0xFFC6CEFF, false
        );

        int hovered = entryAt(mouseX, mouseY);
        int rowsTop = y + PADDING + TITLE_HEIGHT;
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            int rowY = rowsTop + i * ROW_HEIGHT;
            if (i == hovered) {
                graphics.fill(x + 1, rowY, x + width - 1, rowY + ROW_HEIGHT - 1, HOVER_BACKGROUND);
            }
            ItemStack icon = entry.icon();
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, x + PADDING, rowY + 2);
            }
            graphics.drawString(
                font, entry.label(),
                x + PADDING + ICON_SIZE + ICON_GAP, rowY + 5,
                i == hovered ? 0xFFFFFFFF : 0xFFE0E0E0, false
            );
        }
        graphics.flush();
        return true;
    }

    private static boolean inside(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static int entryAt(double mouseX, double mouseY) {
        if (mouseX < x + 1 || mouseX >= x + width - 1) {
            return -1;
        }
        int relativeY = (int)mouseY - (y + PADDING + TITLE_HEIGHT);
        if (relativeY < 0) {
            return -1;
        }
        int index = relativeY / ROW_HEIGHT;
        return index >= 0 && index < entries.size() && relativeY % ROW_HEIGHT < ROW_HEIGHT ? index : -1;
    }

    private static Component labelFor(MapIcon marker) {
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

    private record Entry(MapIcon marker, Component label, ItemStack icon) {
    }
}
