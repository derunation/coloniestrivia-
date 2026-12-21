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
 * Three small filter buttons in the map's top-right corner. They are drawn manually so they remain
 * independent of Diorama's own widget list and always sit above our map icons.
 */
public final class MapFilterButtons {
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_GAP = 2;
    private static final int TOP = 20;
    private static final int RIGHT = 2;
    private static final WeakHashMap<MapScreen, Buttons> BUTTONS = new WeakHashMap<>();

    private MapFilterButtons() {
    }

    private static final class Buttons {
        private final WeakReference<MapScreen> screen;
        private final Button huts;
        private final Button children;
        private final Button citizens;

        private Buttons(MapScreen screen) {
            this.screen = new WeakReference<>(screen);
            this.huts = Button.builder(Component.empty(), button -> {
                        MapScreen current = this.screen.get();
                        if (current != null) {
                            MapIconFilters.toggleIcons(layerOf(current));
                        }
                    })
                    .size(80, BUTTON_HEIGHT)
                    .build();
            this.children = Button.builder(Component.empty(), button -> {
                        MapScreen current = this.screen.get();
                        if (current != null) {
                            MapIconFilters.toggleChildren(layerOf(current));
                        }
                    })
                    .size(80, BUTTON_HEIGHT)
                    .build();
            this.citizens = Button.builder(Component.empty(), button -> {
                        MapScreen current = this.screen.get();
                        if (current != null) {
                            MapIconFilters.toggleCitizens(layerOf(current));
                        }
                    })
                    .size(80, BUTTON_HEIGHT)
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

    private static Component hutsLabel(int layer) {
        return Component.translatable(MapIconFilters.showIcons(layer)
            ? "coloniestrivia.map.hut_blocks.on"
            : "coloniestrivia.map.hut_blocks.off");
    }

    private static Component childrenLabel(int layer) {
        return Component.translatable(MapIconFilters.showChildren(layer)
            ? "coloniestrivia.map.children.on"
            : "coloniestrivia.map.children.off");
    }

    private static Component citizensLabel(int layer) {
        return Component.translatable(MapIconFilters.showCitizens(layer)
            ? "coloniestrivia.map.citizens.on"
            : "coloniestrivia.map.citizens.off");
    }

    private static void layout(MapScreen screen, Buttons buttons) {
        int layer = layerOf(screen);
        Component hutLabel = hutsLabel(layer);
        Component childLabel = childrenLabel(layer);
        Component citizenLabel = citizensLabel(layer);
        buttons.huts.setMessage(hutLabel);
        buttons.children.setMessage(childLabel);
        buttons.citizens.setMessage(citizenLabel);

        Font font = Minecraft.getInstance().font;
        int width = Math.max(font.width(hutLabel), Math.max(font.width(childLabel), font.width(citizenLabel)));
        width = Math.max(64, width + 12);
        // Keep all three buttons usable even on very narrow screens.
        int available = (screen.width - 2 * RIGHT - 2 * BUTTON_GAP) / 3;
        width = Math.min(width, Math.max(48, available));
        buttons.huts.setWidth(width);
        buttons.children.setWidth(width);
        buttons.citizens.setWidth(width);
        int right = screen.width - RIGHT;
        buttons.children.setPosition(right - width, TOP);
        buttons.huts.setPosition(right - width - BUTTON_GAP - width, TOP);
        buttons.citizens.setPosition(right - 3 * width - 2 * BUTTON_GAP, TOP);
    }

    public static void render(MapScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Buttons buttons = buttons(screen);
        layout(screen, buttons);
        buttons.huts.render(graphics, mouseX, mouseY, partialTick);
        buttons.children.render(graphics, mouseX, mouseY, partialTick);
        buttons.citizens.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * Called at the head of MapScreen.mouseClicked, before Diorama's map handlers. A click on one
     * of our buttons must not become a map/icon click underneath it.
     */
    public static boolean mouseClicked(MapScreen screen, double mouseX, double mouseY, int button) {
        Buttons buttons = buttons(screen);
        layout(screen, buttons);
        return buttons.huts.mouseClicked(mouseX, mouseY, button)
            || buttons.children.mouseClicked(mouseX, mouseY, button)
            || buttons.citizens.mouseClicked(mouseX, mouseY, button);
    }

    public static boolean isOver(MapScreen screen, double mouseX, double mouseY) {
        Buttons buttons = buttons(screen);
        layout(screen, buttons);
        return buttons.huts.isMouseOver(mouseX, mouseY)
            || buttons.children.isMouseOver(mouseX, mouseY)
            || buttons.citizens.isMouseOver(mouseX, mouseY);
    }
}
