package com.derunation.coloniestrivia.client.tooltip;

import com.derunation.coloniestrivia.client.BuildPlanner;
import com.derunation.coloniestrivia.client.MapIcon;
import com.minecolonies.api.colony.ICitizenDataView;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.modules.IAssignmentModuleView;
import com.minecolonies.api.colony.buildings.views.IBuildingView;
import com.minecolonies.api.colony.buildings.ModBuildings;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.api.colony.requestsystem.location.ILocation;
import com.minecolonies.api.colony.requestsystem.manager.IRequestManager;
import com.minecolonies.api.colony.requestsystem.request.IRequest;
import com.minecolonies.api.colony.requestsystem.resolver.player.IPlayerRequestResolver;
import com.minecolonies.api.colony.requestsystem.token.IToken;
import com.minecolonies.api.entity.citizen.VisibleCitizenStatus;
import com.minecolonies.core.colony.buildings.moduleviews.CombinedHiringLimitModuleView;
import com.minecolonies.core.colony.buildings.views.LivingBuildingView;
import com.minecolonies.core.colony.requestsystem.locations.StaticLocation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * Second hut tooltip line: work state plus worker/resident occupancy.
 *
 * <p>MineColonies exposes "working" through VisibleCitizenStatus.WORKING while the worker AI is
 * doing its job, and exposes requests that reached the player resolver as unmet needs. A building
 * with no working assigned worker and no such request is reported as idle. Worker caps follow the
 * client assignment module views; combined guard/miner hiring views share one cap, so their
 * maximum is taken once instead of being summed.</p>
 */
public final class HutStateTooltip implements IconTooltipProvider {
    @Override
    public void append(MapIcon icon, List<Component> lines) {
        if (icon.kind() != MapIcon.Kind.HUT) {
            return;
        }
        IBuildingView building = IconLookup.building(icon);
        if (building == null || building.getColony() == null) {
            return;
        }
        if (BuildPlanner.isRecruitMode()) {
            appendRecruitLines(building, lines);
            return;
        }
        if (BuildPlanner.isHiringMode()) {
            appendJobLines(building, lines);
            return;
        }

        Set<Integer> workerIds = new HashSet<>();
        int combinedCapacity = 0;
        int otherCapacity = 0;
        boolean hasWorkerModule = false;
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            int max = module.getMaxInhabitants();
            List<Integer> assigned = module.getAssignedCitizens();
            if (max <= 0 && assigned.isEmpty()) {
                continue;
            }
            hasWorkerModule = true;
            workerIds.addAll(assigned);
            if (module instanceof CombinedHiringLimitModuleView) {
                // Combined guard/miner views repeat the same shared hiring cap.
                combinedCapacity = Math.max(combinedCapacity, max);
            } else {
                otherCapacity += max;
            }
        }
        int workerCapacity = otherCapacity + combinedCapacity;
        int residentCount = 0;
        int residentCapacity = 0;
        if (building instanceof LivingBuildingView home) {
            residentCount = home.getResidents().size();
            residentCapacity = home.getMax();
        }

        List<Component> parts = new ArrayList<>(3);
        if (hasWorkerModule) {
            parts.add(Component.translatable("coloniestrivia.tooltip.hut_status." + statusKey(building, workerIds)));
        }
        if (hasWorkerModule || workerCapacity > 0) {
            parts.add(Component.translatable("coloniestrivia.tooltip.workers", workerIds.size(), workerCapacity));
        }
        if (residentCapacity > 0) {
            parts.add(Component.translatable("coloniestrivia.tooltip.residents", residentCount, residentCapacity));
        }
        if (parts.isEmpty()) {
            return;
        }

        MutableComponent line = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                line.append(Component.translatable("coloniestrivia.tooltip.separator"));
            }
            line.append(parts.get(i));
        }
        lines.add(line);
    }

    /**
     * Hire/Recruit tooltips drop the working/idle and total worker/resident summary and instead
     * list every specific profession on its own line as "job assigned/capacity".
     */
    private static void appendJobLines(IBuildingView building, List<Component> lines) {
        Map<ResourceLocation, JobEntry> jobs = new LinkedHashMap<>();
        Map<ResourceLocation, Integer> maxByJob = new LinkedHashMap<>();
        Map<ResourceLocation, List<Integer>> assignedByJob = new LinkedHashMap<>();
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            JobEntry job = module.getJobEntry();
            if (job == null) {
                continue;
            }
            if (!BuildPlanner.includesJobInHiringMode(building, job.getKey())) {
                continue;
            }
            int max = module.getMaxInhabitants();
            List<Integer> assigned = module.getAssignedCitizens();
            if (max <= 0 && assigned.isEmpty()) {
                continue;
            }
            ResourceLocation key = job.getKey();
            jobs.putIfAbsent(key, job);
            maxByJob.merge(key, Math.max(0, max), Math::max);
            assignedByJob.computeIfAbsent(key, ignored -> new ArrayList<>()).addAll(assigned);
        }
        for (Map.Entry<ResourceLocation, JobEntry> entry : jobs.entrySet()) {
            ResourceLocation key = entry.getKey();
            int assigned = new LinkedHashSet<>(assignedByJob.getOrDefault(key, List.of())).size();
            int max = maxByJob.getOrDefault(key, 0);
            lines.add(Component.translatable(
                "coloniestrivia.tooltip.job_slot",
                Component.translatable(entry.getValue().getTranslationKey()),
                assigned,
                max
            ));
        }
    }

    /**
     * Recruit tooltip: one guard total line and one line per guard profession that has at least
     * one assigned guard, in the order the building exposes its hiring modules. Stablemaster is
     * not a guard profession, so stables only contribute Cavalry here.
     */
    private static void appendRecruitLines(IBuildingView building, List<Component> lines) {
        if (building.getBuildingType() == ModBuildings.combatAcademy.get()
            || building.getBuildingType() == ModBuildings.archery.get()) {
            appendTrainingLines(building, lines);
            return;
        }
        Map<ResourceLocation, JobEntry> jobs = new LinkedHashMap<>();
        Map<ResourceLocation, List<Integer>> assignedByJob = new LinkedHashMap<>();
        Set<Integer> guardIds = new LinkedHashSet<>();
        int combinedCapacity = 0;
        int otherCapacity = 0;
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            JobEntry job = module.getJobEntry();
            if (job == null || !BuildPlanner.isGuardJobKey(job.getKey())) {
                continue;
            }
            ResourceLocation key = job.getKey();
            int max = module.getMaxInhabitants();
            List<Integer> assigned = module.getAssignedCitizens();
            jobs.putIfAbsent(key, job);
            assignedByJob.computeIfAbsent(key, ignored -> new ArrayList<>()).addAll(assigned);
            guardIds.addAll(assigned);
            if (module instanceof CombinedHiringLimitModuleView) {
                // Combined guard views repeat the same shared hiring cap.
                combinedCapacity = Math.max(combinedCapacity, max);
            } else {
                otherCapacity += max;
            }
        }
        lines.add(Component.translatable(
            "coloniestrivia.tooltip.recruit.guards", guardIds.size(), otherCapacity + combinedCapacity
        ));
        for (Map.Entry<ResourceLocation, JobEntry> entry : jobs.entrySet()) {
            int assigned = new LinkedHashSet<>(
                assignedByJob.getOrDefault(entry.getKey(), List.of())
            ).size();
            if (assigned <= 0) {
                continue;
            }
            lines.add(Component.translatable(
                "coloniestrivia.tooltip.recruit.role",
                assigned,
                Component.translatable(entry.getValue().getTranslationKey())
            ));
        }
    }

    /** Recruit mode: training buildings show their apprentice counts instead of guard slots. */
    private static void appendTrainingLines(IBuildingView building, List<Component> lines) {
        Map<ResourceLocation, JobEntry> jobs = new LinkedHashMap<>();
        Map<ResourceLocation, Integer> maxByJob = new LinkedHashMap<>();
        Map<ResourceLocation, Set<Integer>> assignedByJob = new LinkedHashMap<>();
        for (IAssignmentModuleView module : building.getModuleViews(IAssignmentModuleView.class)) {
            JobEntry job = module.getJobEntry();
            if (job == null) {
                continue;
            }
            ResourceLocation key = job.getKey();
            if (!ModJobs.KNIGHT_TRAINING_ID.equals(key)
                && !ModJobs.ARCHER_TRAINING_ID.equals(key)) {
                continue;
            }
            jobs.putIfAbsent(key, job);
            maxByJob.merge(key, Math.max(0, module.getMaxInhabitants()), Integer::sum);
            assignedByJob.computeIfAbsent(key, ignored -> new LinkedHashSet<>())
                .addAll(module.getAssignedCitizens());
        }
        if (jobs.isEmpty()) {
            lines.add(Component.translatable("coloniestrivia.tooltip.apprentice_empty"));
            return;
        }
        for (Map.Entry<ResourceLocation, JobEntry> entry : jobs.entrySet()) {
            ResourceLocation key = entry.getKey();
            String groupKey = ModJobs.KNIGHT_TRAINING_ID.equals(key)
                ? "coloniestrivia.citizen.knight_trainee"
                : "coloniestrivia.citizen.archer_trainee";
            lines.add(Component.translatable(
                "coloniestrivia.tooltip.apprentice_slot",
                Component.translatable(groupKey),
                assignedByJob.getOrDefault(key, Set.of()).size(),
                maxByJob.getOrDefault(key, 0)
            ));
        }
    }

    private static String statusKey(IBuildingView building, Set<Integer> workerIds) {
        if (hasPlayerResolvedRequests(building)) {
            return "has_requests";
        }
        IColonyView colony = building.getColony();
        for (int workerId : workerIds) {
            ICitizenDataView citizen = colony.getCitizen(workerId);
            if (citizen != null && citizen.getVisibleStatus() == VisibleCitizenStatus.WORKING) {
                return "working";
            }
        }
        return "idle";
    }

    /**
     * Requests in the player resolver are the ones MineColonies itself marks as unmet needs on its
     * colony map. Other open requests can still be handled by warehouses/crafters and are not a
     * blocked state.
     */
    private static boolean hasPlayerResolvedRequests(IBuildingView building) {
        try {
            IRequestManager requestManager = building.getColony().getRequestManager();
            if (requestManager == null) {
                return false;
            }
            IPlayerRequestResolver resolver = requestManager.getPlayerResolver();
            if (resolver == null) {
                return false;
            }
            ILocation buildingLocation = new StaticLocation(
                building.getPosition(), building.getColony().getDimension()
            );
            for (IToken<?> token : new HashSet<>(resolver.getAllAssignedRequests())) {
                IRequest<?> request = requestManager.getRequestForToken(token);
                if (request != null && request.getRequester().getLocation().equals(buildingLocation)) {
                    return true;
                }
            }
        } catch (RuntimeException exception) {
            return false;
        }
        return false;
    }
}
