package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.client.MapIcon;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * "Builder's Hut - Level 3" / "建筑工小屋 3级".
 */
public final class HutTitleTooltip implements IconTooltipProvider {
    @Override
    public void append(MapIcon icon, List<Component> lines) {
        if (icon.kind() != MapIcon.Kind.HUT) {
            return;
        }
        IBuildingView building = IconLookup.building(icon);
        if (building == null || building.getBuildingType() == null) {
            return;
        }
        if (BuildPlanner.isRecruitMode()) {
            lines.add(Component.translatable(building.getBuildingDisplayName()));
            return;
        }
        lines.add(Component.translatable(
            "coloniestrivia.tooltip.hut",
            Component.translatable(building.getBuildingDisplayName()),
            building.getBuildingLevel()
        ));
    }
}
