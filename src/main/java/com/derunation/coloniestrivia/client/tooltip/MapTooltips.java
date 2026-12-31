package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.client.HutPicker;
import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.client.MapFilterButtons;
import com.derunation.coloniestrivia.client.MapIcons;
import dev.diorama.MapScreen;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Modular tooltip registry for the map icons. Diorama's own tooltip renderer draws the returned
 * lines; we only supply content for an icon that is under the cursor.
 */
public final class MapTooltips {
    private static final List<IconTooltipProvider> PROVIDERS = new ArrayList<>();

    static {
        register(new HutTitleTooltip());
        register(new HutStateTooltip());
        register(new DecorationTooltip());
        register(new FieldTitleTooltip());
        register(new FieldCropTooltip());
    }

    private MapTooltips() {
    }

    /**
     * Add another tooltip content module. Example future modules: worker count, building state,
     * open requests, field assigned building, etc.
     */
    public static void register(IconTooltipProvider provider) {
        PROVIDERS.add(provider);
    }

    public static List<Component> linesFor(MapIcon icon) {
        List<Component> composition = TroopCompositionTooltip.summaryLines(icon);
        if (composition != null) {
            return composition;
        }
        List<Component> lines = new ArrayList<>();
        for (IconTooltipProvider provider : PROVIDERS) {
            try {
                provider.append(icon, lines);
            } catch (RuntimeException exception) {
                ColoniesTrivia.LOGGER.debug("Tooltip provider {} failed for {}",
                    provider.getClass().getName(), icon, exception);
            }
        }
        return lines;
    }

    /**
     * @return tooltip lines for Diorama when the cursor is over a visible icon, otherwise null
     *         so Diorama can fall back to its normal coordinate tooltip.
     */
    public static List<FormattedCharSequence> tooltipAt(MapScreen screen, int mouseX, int mouseY) {
        if (HutPicker.isOpen()) {
            return List.of();
        }
        if (MapFilterButtons.isOver(screen, mouseX, mouseY)) {
            // The buttons themselves show their state; suppress Diorama's generic map tooltip.
            return List.of();
        }
        if (BuildPlanner.overPlannerUi(screen, mouseX, mouseY)) {
            // The Build / Deploy buttons and (when active) the right-hand panel are our own UI.
            return List.of();
        }
        MapIcon icon = MapIcons.iconAt(screen, mouseX, mouseY);
        if (icon == null) {
            // In planner mode the darkened map must not fall back to Diorama's coordinates menu.
            return BuildPlanner.isActive() ? List.of() : null;
        }
        List<Component> lines = linesFor(icon);
        if (lines.isEmpty()) {
            return null;
        }
        List<FormattedCharSequence> formatted = new ArrayList<>(lines.size());
        for (Component line : lines) {
            formatted.add(line.getVisualOrderText());
        }
        return formatted;
    }
}
