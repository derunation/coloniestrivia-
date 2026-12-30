package com.derunation.coloniestrivia.employment;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.mixin.WorkerBuildingModuleAccessor;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.IAssignsJob;
import com.minecolonies.api.colony.buildings.modules.ITickingModule;
import com.minecolonies.api.colony.jobs.registry.JobEntry;
import com.minecolonies.core.colony.buildings.modules.AbstractAssignedCitizenModule;
import com.minecolonies.core.colony.buildings.modules.ChildrenBuildingModule;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.util.BuildingUtils;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-side "Nearby Placement" research: when a building's automatic hiring assigns a citizen
 * during its colony tick, prefer another auto-hiring workplace of the same profession that is
 * strictly closer to the citizen's home and still has a free slot. This also covers school pupils
 * assigned by {@link ChildrenBuildingModule}.
 *
 * <p>Captured before/after a building's own tick, so manual assignments made by players or by
 * other systems outside the tick are never treated as automatic hires.</p>
 */
public final class NearbyPlacement {
    public static final ResourceLocation RESEARCH_ID =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/nearby_placement");

    private NearbyPlacement() {
    }

    public static boolean isUnlocked(IColony colony) {
        return colony != null && colony.getResearchManager() != null
            && colony.getResearchManager().getResearchTree().isComplete(RESEARCH_ID);
    }

    /**
     * Snapshot the profession modules of one building before its tick. Returns null when the
     * research is not completed so buildings that do not have it pay only one tree lookup per tick.
     */
    public static Map<AbstractAssignedCitizenModule, Set<Integer>> capture(IColony colony, IBuilding building) {
        if (colony == null || building == null || !isUnlocked(colony)) {
            return null;
        }
        Map<AbstractAssignedCitizenModule, Set<Integer>> assigned = new IdentityHashMap<>();
        for (AbstractAssignedCitizenModule module : building.getModules(AbstractAssignedCitizenModule.class)) {
            if (jobFor(module) == null) {
                continue;
            }
            Set<Integer> ids = new LinkedHashSet<>();
            for (ICitizenData citizen : module.getAssignedCitizen()) {
                if (citizen != null) {
                    ids.add(citizen.getId());
                }
            }
            assigned.put(module, ids);
        }
        return assigned;
    }

    /**
     * Move citizens that appeared in a profession module during the tick that just ran. Housing,
     * courier, warehouse and quarry assignment modules do not own a normal profession and are
     * deliberately left alone; school pupil assignment is movable like any other job.
     */
    public static void afterTick(
        IColony colony, IBuilding building, Map<AbstractAssignedCitizenModule, Set<Integer>> before
    ) {
        if (colony == null || building == null || before == null || before.isEmpty()) {
            return;
        }
        for (Map.Entry<AbstractAssignedCitizenModule, Set<Integer>> entry : before.entrySet()) {
            AbstractAssignedCitizenModule source = entry.getKey();
            JobEntry job = jobFor(source);
            if (job == null) {
                continue;
            }
            Set<Integer> previousIds = entry.getValue();
            for (ICitizenData citizen : source.getAssignedCitizen()) {
                if (citizen == null || previousIds.contains(citizen.getId())) {
                    continue;
                }
                consider(colony, building, source, citizen, job);
            }
        }
    }

    private static void consider(
        IColony colony,
        IBuilding sourceBuilding,
        AbstractAssignedCitizenModule source,
        ICitizenData citizen,
        JobEntry job
    ) {
        JobEntry autoHireJob = source instanceof ChildrenBuildingModule ? null : job;
        if (!BuildingUtils.canAutoHire(sourceBuilding, source.getHiringMode(), autoHireJob)) {
            return;
        }
        BlockPos home = citizen.getHomePosition();
        if (home == null) {
            return;
        }
        double sourceDistance = sourceBuilding.getPosition().distSqr(home);
        IBuilding bestBuilding = null;
        AbstractAssignedCitizenModule bestModule = null;
        double bestDistance = sourceDistance;

        for (IBuilding candidateBuilding : colony.getServerBuildingManager().getBuildings().values()) {
            if (candidateBuilding == null || candidateBuilding == sourceBuilding) {
                continue;
            }
            for (AbstractAssignedCitizenModule candidate : candidateBuilding.getModules(
                AbstractAssignedCitizenModule.class
            )) {
                if (candidate == source || candidate.isFull() || candidate.getModuleMax() <= 0) {
                    continue;
                }
                JobEntry candidateJob = jobFor(candidate);
                if (candidateJob == null || candidateJob != job) {
                    continue;
                }
                if (!canAutoHire(candidateBuilding, candidate, candidateJob, colony)) {
                    continue;
                }
                double distance = candidateBuilding.getPosition().distSqr(home);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestBuilding = candidateBuilding;
                    bestModule = candidate;
                }
            }
        }
        if (bestModule == null || bestBuilding == null) {
            return;
        }

        String citizenName = citizen.getName();
        if (!source.removeCitizen(citizen)) {
            return;
        }
        if (bestModule.assignCitizen(citizen)) {
            ColoniesTrivia.LOGGER.debug(
                "Nearby Placement moved {} ({}) from {} to closer auto-hiring {}.",
                citizenName, job.getKey(), sourceBuilding.getPosition(), bestBuilding.getPosition()
            );
            return;
        }
        // The target accepted the vacancy check but refused the citizen: put them back.
        if (!source.assignCitizen(citizen)) {
            ColoniesTrivia.LOGGER.error(
                "Nearby Placement failed to move {} ({}) from {} to {} and could not restore the original job.",
                citizenName, job.getKey(), sourceBuilding.getPosition(), bestBuilding.getPosition()
            );
        }
    }

    /** Whether this module and building would automatically hire this profession in this colony. */
    private static boolean canAutoHire(
        IBuilding building, AbstractAssignedCitizenModule module, JobEntry job, IColony colony
    ) {
        if (!(module instanceof ITickingModule)) {
            return false;
        }
        JobEntry autoHireJob = module instanceof ChildrenBuildingModule ? null : job;
        if (!BuildingUtils.canAutoHire(building, module.getHiringMode(), autoHireJob)) {
            return false;
        }
        if (module instanceof WorkerBuildingModule worker) {
            ResourceLocation requirement =
                ((WorkerBuildingModuleAccessor) worker).coloniestrivia$researchRequirement();
            if (requirement != null
                && colony.getResearchManager().getResearchEffects().getEffectStrength(requirement) <= 0.0) {
                return false;
            }
        }
        return true;
    }

    /**
     * The job a module owns. Only modules that own their job (IAssignsJob) are candidates. This
     * includes ChildrenBuildingModule, whose job is the school pupil occupation. CourierAssignment-
     * Module, QuarryModule and living modules do not implement IAssignsJob, so they return null.
     */
    private static JobEntry jobFor(AbstractAssignedCitizenModule module) {
        if (module == null) {
            return null;
        }
        if (module instanceof IAssignsJob assignsJob) {
            return assignsJob.getJobEntry();
        }
        return null;
    }
}
