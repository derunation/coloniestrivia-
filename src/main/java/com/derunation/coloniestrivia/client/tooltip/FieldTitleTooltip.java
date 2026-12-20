package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Title line for the two field icon kinds.
 */
public final class FieldTitleTooltip implements IconTooltipProvider {
    @Override
    public void append(MapIcon icon, List<Component> lines) {
        if (icon.kind() == MapIcon.Kind.FARM_FIELD) {
            lines.add(Component.translatable("coloniestrivia.tooltip.farm_field"));
        } else if (icon.kind() == MapIcon.Kind.PLANTATION_FIELD) {
            lines.add(Component.translatable("coloniestrivia.tooltip.plantation_field"));
        }
    }
}
