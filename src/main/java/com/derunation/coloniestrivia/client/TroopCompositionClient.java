package com.derunation.coloniestrivia.client;

import com.derunation.coloniestrivia.guard.TroopCompositionService;
import com.derunation.coloniestrivia.guard.TroopCompositionService.Entry;
import com.minecolonies.api.colony.buildings.modules.IAssignmentModuleView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Client-side mirror of the saved troop composition rules. It drives the map icon marker, the
 * composition tooltip and the manual drag hiring filter.
 */
public final class TroopCompositionClient {
    private static final ResourceLocation MARKER_TEXTURE =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "textures/gui/auto-marker.png");
    private static final Set<String> GUARD_JOB_IDS = Set.of(
        TroopCompositionService.JOB_KNIGHT, TroopCompositionService.JOB_RANGER,
        TroopCompositionService.JOB_DRUID, TroopCompositionService.JOB_MARKSMAN,
        TroopCompositionService.JOB_HUSCARL, TroopCompositionService.JOB_CAVALRY
    );
    private static final Map<BuildingKey, Entry> RULES = new HashMap<>();

    private record BuildingKey(int colonyId, BlockPos pos) {
    }

    private TroopCompositionClient() {
    }

    /** Replaces every cached rule of one colony with the server's full list for that colony. */
    public static void updateColony(int colonyId, List<Entry> entries) {
        RULES.keySet().removeIf(key -> key.colonyId() == colonyId);
        if (entries == null) {
            return;
        }
        for (Entry entry : entries) {
            if (entry != null) {
                RULES.put(new BuildingKey(colonyId, entry.pos()), entry);
            }
        }
    }

    public static void clear() {
        RULES.clear();
    }

    public static Entry rule(int colonyId, BlockPos pos) {
        return RULES.get(new BuildingKey(colonyId, pos));
    }

    public static Entry rule(MapIcon icon) {
        if (icon == null || icon.kind() != MapIcon.Kind.HUT) {
            return null;
        }
        return rule(icon.colonyId(), icon.pos());
    }

    public static boolean hasRule(MapIcon icon) {
        return rule(icon) != null;
    }

    /** Draws the workspace marker badge over a 16x16 building icon when a rule is saved. */
    public static void renderMarker(GuiGraphics graphics, MapIcon icon, int x, int y) {
        if (!hasRule(icon)) {
            return;
        }
        graphics.blit(MARKER_TEXTURE, x, y, 0, 0, 16, 16, 16, 16);
    }

    private static int guardCapacity(IBuildingView building) {
        int capacity = 0;
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module.getJobEntry() == null
                || !BuildPlanner.isGuardJobKey(module.getJobEntry().getKey())) {
                continue;
            }
            capacity = Math.max(capacity, module.getMaxInhabitants());
        }
        return capacity;
    }

    /** Currently assigned guards per guard profession on this building. */
    public static Map<String, Integer> currentGuardCounts(IBuildingView building) {
        Map<String, Integer> counts = new HashMap<>();
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            if (module.getJobEntry() == null) {
                continue;
            }
            String job = module.getJobEntry().getKey().toString();
            if (!GUARD_JOB_IDS.contains(job)) {
                continue;
            }
            counts.merge(job, module.getAssignedCitizens().size(), Integer::sum);
        }
        return counts;
    }

    public static int activeSlots(IBuildingView building, Entry plan) {
        if (building == null || plan == null) {
            return 0;
        }
        return Math.min(guardCapacity(building), plan.slots().size());
    }

    /** Planned counts by job for the currently active slots; includes the AUTO entry. */
    public static Map<String, Integer> plannedCounts(IBuildingView building, Entry plan) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        int active = activeSlots(building, plan);
        for (int i = 0; i < active; i++) {
            String slot = plan.slots().get(i);
            if (slot != null && !slot.isEmpty()) {
                counts.merge(slot, 1, Integer::sum);
            }
        }
        return counts;
    }

    /**
     * Specific jobs whose planned count is still larger than the number currently assigned.
     * AUTO slots are deliberately not treated as a deficit of any profession; they remain the
     * native automatic hiring pool.
     */
    public static Set<String> deficitJobs(IBuildingView building, Entry plan) {
        Set<String> deficits = new LinkedHashSet<>();
        if (building == null || plan == null) {
            return deficits;
        }
        Map<String, Integer> targets = plannedCounts(building, plan);
        if (targets.isEmpty()) {
            return deficits;
        }
        Map<String, Integer> current = currentGuardCounts(building);
        for (Map.Entry<String, Integer> target : targets.entrySet()) {
            String job = target.getKey();
            if (TroopCompositionService.AUTO.equals(job)) {
                continue;
            }
            if (current.getOrDefault(job, 0) < target.getValue()) {
                deficits.add(job);
            }
        }
        return deficits;
    }
}
