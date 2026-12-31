package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.MapIcon;
import com.derunation.coloniestrivia.client.TroopCompositionClient;
import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.guard.TroopCompositionService.Entry;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Appends the saved troop composition: one line per planned profession, plus Auto if used. */
public final class TroopCompositionTooltip implements IconTooltipProvider {
    @Override
    public void append(MapIcon icon, List<Component> lines) {
        if (icon == null || icon.kind() != MapIcon.Kind.HUT) {
            return;
        }
        Entry plan = TroopCompositionClient.rule(icon);
        if (plan == null) {
            return;
        }
        IBuildingView building = IconLookup.building(icon);
        if (building == null || building.getBuildingType() == null) {
            return;
        }
        Map<String, Integer> counts = TroopCompositionClient.plannedCounts(building, plan);
        if (counts.isEmpty()) {
            return;
        }
        lines.add(Component.translatable("coloniestrivia.tooltip.troop_plan.header"));
        ResourceLocation type = building.getBuildingType().getRegistryName();
        for (String job : TroopCompositionService.allowedJobs(type)) {
            int count = counts.getOrDefault(job, 0);
            if (count > 0) {
                lines.add(Component.translatable("coloniestrivia.tooltip.troop_plan.job",
                    jobLabel(job), count));
            }
        }
        int auto = counts.getOrDefault(TroopCompositionService.AUTO, 0);
        if (auto > 0) {
            lines.add(Component.translatable("coloniestrivia.tooltip.troop_plan.job",
                Component.translatable("coloniestrivia.troop.auto"), auto));
        }
    }

    private static Component jobLabel(String job) {
        int separator = job.indexOf(':');
        String path = separator < 0 ? job : job.substring(separator + 1);
        return Component.translatable("coloniestrivia.job." + path);
    }
}
