package com.derunation.coloniestrivia.client;

import dev.diorama.MapScreen;
import dev.diorama.render.MapViewport;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Three filter buttons in the map's second top-right row. They use the same width, gap and
 * right-aligned x positions as Diorama's own maps/waypoints/settings buttons above them.
 */
public final class MapFilterButtons {
    private static final int BUTTON_WIDTH = 64;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_GAP = 2;
    private static final int TOP = 20;
    private static final WeakHashMap<MapScreen, Buttons> BUTTONS = new WeakHashMap<>();

    private MapFilterButtons() {
    }

    private static final class Buttons {
        private final WeakReference<MapScreen> screen;
        private final Button citizens;
        private final Button huts;
        private final Button decorations;

        private Buttons(MapScreen screen) {
            this.screen = new WeakReference<>(screen);
            this.citizens = Button.builder(Component.empty(), button -> {
                        MapScreen current = this.screen.get();
                        if (current != null) {
                            MapIconFilters.toggleCitizens(layerOf(current));
                        }
                    })
                    .size(BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.huts = Button.builder(Component.empty(), button -> {
                        MapScreen current = this.screen.get();
                        if (current != null) {
                            int layer = layerOf(current);
                            if (BuildPlanner.isActive()) {
                                MapIconFilters.toggleIconMode(layer, BuildPlanner.isDeployMode());
                            } else {
                                MapIconFilters.cycleHutMode(layer);
                            }
                        }
                    })
                    .size(BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
            this.decorations = Button.builder(Component.empty(), button -> {
                        MapScreen current = this.screen.get();
                        if (current != null) {
                            if (BuildPlanner.isDeployMode()) {
                                BuildPlanner.toggleDeploySelection();
                                return;
                            }
                            if (BuildPlanner.isRecruitMode()) {
                                BuildPlanner.toggleRecruitDisplayMode();
                                return;
                            }
                            int layer = layerOf(current);
                            MapIconFilters.toggleDecorations(layer);
                            if (MapIconFilters.showDecorations(layer)) {
                                MapIcons.requestDecorationsRefresh();
                            }
                        }
                    })
                    .size(BUTTON_WIDTH, BUTTON_HEIGHT)
                    .build();
        }
    }

    private static Buttons buttons(MapScreen screen) {
        return BUTTONS.computeIfAbsent(screen, Buttons::new);
    }

    private static int layerOf(MapScreen screen) {
        MapViewport.View view = screen.view();
        return view == null ? Integer.MIN_VALUE : view.layer();
    }

    private static Component citizensLabel(int layer) {
        return Component.translatable(MapIconFilters.showCitizens(layer)
            ? "coloniestrivia.map.citizens.on"
            : "coloniestrivia.map.citizens.off");
    }

    private static Component iconModeLabel(int layer) {
        return switch (MapIconFilters.effectiveIconMode(layer)) {
            case FULL -> Component.translatable("coloniestrivia.map.icons.full");
            case FILTER -> Component.translatable("coloniestrivia.map.icons.filter");
            case HIDDEN -> Component.translatable("coloniestrivia.map.icons.hidden");
        };
    }

    private static Component hutsLabel(int layer) {
        return switch (MapIconFilters.hutMode(layer)) {
            case OFF -> Component.translatable("coloniestrivia.map.huts.off");
            case PRIMARY -> Component.translatable("coloniestrivia.map.huts.primary");
            case FULL -> Component.translatable("coloniestrivia.map.huts.full");
        };
    }

    private static Component decorationsLabel(int layer) {
        return Component.translatable(MapIconFilters.showDecorations(layer)
            ? "coloniestrivia.map.decorations.on"
            : "coloniestrivia.map.decorations.off");
    }

    /** The Deploy selection label can be wider than the ordinary decoration button. */
    private static int decorationsWidth(MapScreen screen) {
        if (BuildPlanner.isRecruitMode()) {
            return Math.max(BUTTON_WIDTH,
                Math.min(120, Minecraft.getInstance().font.width(
                    BuildPlanner.recruitModeLabel()) + 8));
        }
        if (!BuildPlanner.isDeployMode()) {
            return BUTTON_WIDTH;
        }
        return Math.max(BUTTON_WIDTH,
            Math.min(120, Minecraft.getInstance().font.width(BuildPlanner.deploySelectionLabel()) + 8));
    }

    private static void layout(MapScreen screen, Buttons buttons) {
        int layer = layerOf(screen);
        buttons.citizens.setMessage(citizensLabel(layer));
        buttons.huts.setMessage(BuildPlanner.isActive() ? iconModeLabel(layer) : hutsLabel(layer));
        buttons.decorations.setMessage(BuildPlanner.isRecruitMode()
            ? BuildPlanner.recruitModeLabel()
            : BuildPlanner.isDeployMode()
                ? BuildPlanner.deploySelectionLabel() : decorationsLabel(layer));

        // Diorama builds its top row right-to-left at width 64 with a 2 px gap:
        // settings = width - 64, waypoints = width - 130, maps = width - 196.
        int right = screen.width;
        int lastWidth = decorationsWidth(screen);
        buttons.citizens.setWidth(BUTTON_WIDTH);
        buttons.huts.setWidth(BUTTON_WIDTH);
        buttons.decorations.setWidth(lastWidth);
        int decorationsX = right - lastWidth;
        int hutsX = decorationsX - BUTTON_GAP - BUTTON_WIDTH;
        buttons.decorations.setPosition(decorationsX, TOP);
        buttons.huts.setPosition(hutsX, TOP);
        buttons.citizens.setPosition(hutsX - BUTTON_GAP - BUTTON_WIDTH, TOP);
    }

    public static void render(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!BuildPlanner.isSandTableUnlocked()) {
            return;
        }
        Buttons buttons = buttons(screen);
        layout(screen, buttons);
        Font font = Minecraft.getInstance().font;
        buttons.citizens.render(graphics, mouseX, mouseY, partialTick);
        buttons.huts.render(graphics, mouseX, mouseY, partialTick);
        buttons.decorations.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * Called at the head of MapScreen.mouseClicked, before Diorama's map handlers. A click on one
     * of our buttons must not become a map/icon click underneath it.
     */
    public static boolean mouseClicked(MapScreen screen, double mouseX, double mouseY, int button) {
        if (!BuildPlanner.isSandTableUnlocked()) {
            return false;
        }
        Buttons buttons = buttons(screen);
        layout(screen, buttons);
        return buttons.citizens.mouseClicked(mouseX, mouseY, button)
            || buttons.huts.mouseClicked(mouseX, mouseY, button)
            || buttons.decorations.mouseClicked(mouseX, mouseY, button);
    }

    public static boolean isOver(MapScreen screen, double mouseX, double mouseY) {
        if (!BuildPlanner.isSandTableUnlocked()) {
            return false;
        }
        Buttons buttons = buttons(screen);
        layout(screen, buttons);
        return buttons.citizens.isMouseOver(mouseX, mouseY)
            || buttons.huts.isMouseOver(mouseX, mouseY)
            || buttons.decorations.isMouseOver(mouseX, mouseY);
    }
}
