package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.client.TroopCompositionClient;
import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.guard.TroopCompositionService.Entry;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * Complete map tooltip for a building with a saved composition: the building name followed by one
 * indented "profession current/planned" line for every planned profession. A building with a
 * saved rule no longer shows the generic hut state lines.
 */
public final class TroopCompositionTooltip {
    private TroopCompositionTooltip() {
    }

    /** Returns the complete tooltip, or null when the icon is not a building with a saved plan. */
    public static List<Component> summaryLines(MapIcon icon) {
        if (icon == null || icon.kind() != MapIcon.Kind.HUT) {
            return null;
        }
        Entry plan = TroopCompositionClient.rule(icon);
        if (plan == null) {
            return null;
        }
        IBuildingView building = IconLookup.building(icon);
        if (building == null || building.getBuildingType() == null) {
            return null;
        }
        Map<String, Integer> planned = TroopCompositionClient.plannedCounts(building, plan);
        if (planned.isEmpty()) {
            return null;
        }
        Map<String, Integer> current = TroopCompositionClient.currentGuardCounts(building);
        int total = 0;
        for (int value : current.values()) {
            total += value;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(building.getBuildingDisplayName()));
        ResourceLocation type = building.getBuildingType().getRegistryName();
        int matched = 0;
        for (String job : TroopCompositionService.allowedJobs(type)) {
            int target = planned.getOrDefault(job, 0);
            if (target <= 0) {
                continue;
            }
            int have = current.getOrDefault(job, 0);
            matched += Math.min(have, target);
            lines.add(line(jobLabel(job), have, target));
        }
        int auto = planned.getOrDefault(TroopCompositionService.AUTO, 0);
        if (auto > 0) {
            lines.add(line(Component.translatable("coloniestrivia.troop.auto"),
                Math.max(0, total - matched), auto));
        }
        return lines;
    }

    private static Component line(Component label, int current, int planned) {
        MutableComponent line = Component.literal("  ");
        line.append(Component.translatable(
            "coloniestrivia.tooltip.troop_plan.job", label, current, planned));
        return line;
    }

    private static Component jobLabel(String job) {
        int separator = job.indexOf(':');
        String path = separator < 0 ? job : job.substring(separator + 1);
        return Component.translatable("coloniestrivia.job." + path);
    }
}
