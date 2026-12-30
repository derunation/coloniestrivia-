package com.derunation.coloniestrivia.employment;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.mixin.WorkerBuildingModuleAccessor;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.IColonyView;
import com.minecolonies.api.colony.buildings.IBuilding;
import com.minecolonies.api.colony.buildings.modules.settings.ISettingKey;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.colony.jobs.ModJobs;
import com.minecolonies.api.colony.buildings.registry.BuildingEntry;
import com.minecolonies.api.entity.citizen.Skill;
import com.minecolonies.core.colony.buildings.moduleviews.SettingsModuleView;
import com.minecolonies.core.colony.buildings.modules.SettingsModule;
import com.minecolonies.core.colony.buildings.modules.WorkerBuildingModule;
import com.minecolonies.core.colony.buildings.modules.settings.BoolSetting;
import com.minecolonies.core.colony.buildings.modules.settings.IntSetting;
import com.minecolonies.core.colony.buildings.modules.settings.SettingKey;
import com.minecolonies.core.util.BuildingUtils;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Socrates training settings and the student-first automatic hiring used by archery ranges and
 * combat academies.
 *
 * <p>Socrates is now a real prerequisite: the settings tab is hidden by
 * {@link TrainingSettingsModuleView} and the student-first auto hire is skipped until the colony
 * has completed the research. Ordinary automatic hiring is unaffected while the gate is closed.</p>
 */
public final class TrainingStudentHiring {
    public static final ResourceLocation SOCRATES_RESEARCH =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/socrates");

    /**
     * Research gate. True since 0.7.0: Socrates controls both the settings tab and student-first
     * automatic hiring. Kept as a constant so the gate can still be disabled for diagnostics.
     */
    public static final boolean SOCRATES_GATING_ENABLED = true;

    public static final ISettingKey<BoolSetting> HIRE_STUDENTS =
        new SettingKey<>(BoolSetting.class,
            ResourceLocation.fromNamespaceAndPath("coloniestrivia", "hire_students"));
    public static final ISettingKey<IntSetting> MINIMUM_INTELLIGENCE =
        new SettingKey<>(IntSetting.class,
            ResourceLocation.fromNamespaceAndPath("coloniestrivia", "student_intelligence"));

    public static final String SETTINGS_MODULE_KEY = "coloniestrivia_training_settings";

    public static final BuildingEntry.ModuleProducer<SettingsModule, SettingsModuleView>
        SETTINGS_MODULE = new BuildingEntry.ModuleProducer<>(
            SETTINGS_MODULE_KEY,
            () -> {
                TrainingSettingsModule module = new TrainingSettingsModule();
                module.with(HIRE_STUDENTS, new BoolSetting(false));
                module.with(MINIMUM_INTELLIGENCE, new IntSetting(0));
                return module;
            },
            () -> TrainingSettingsModuleView::new
        );

    private TrainingStudentHiring() {
    }

    /** Forces this class (and therefore the stable module producer id) to load during mod init. */
    public static void init() {
    }

    /** Adds the settings tab to the two supported MineColonies building entries. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void ensureSettingsProducer(BuildingEntry entry) {
        if (entry == null) {
            return;
        }
        ResourceLocation id = entry.getRegistryName();
        if (!"minecolonies".equals(id.getNamespace())
            || (!"archery".equals(id.getPath()) && !"combatacademy".equals(id.getPath()))) {
            return;
        }
        List<BuildingEntry.ModuleProducer> producers = entry.getModuleProducers();
        for (BuildingEntry.ModuleProducer producer : producers) {
            if (producer == SETTINGS_MODULE || SETTINGS_MODULE_KEY.equals(producer.key)) {
                return;
            }
        }
        producers.add(SETTINGS_MODULE);
    }

    public static SettingsModule settings(IBuilding building) {
        if (building == null || !building.hasModule(SETTINGS_MODULE)) {
            return null;
        }
        return building.getModule(SETTINGS_MODULE);
    }

    public static boolean isHireStudentsEnabled(IBuilding building) {
        SettingsModule module = settings(building);
        return module != null
            && Boolean.TRUE.equals(module.getSettingValueOrDefault(HIRE_STUDENTS, Boolean.FALSE));
    }

    public static int minimumIntelligence(IBuilding building) {
        SettingsModule module = settings(building);
        if (module == null) {
            return 0;
        }
        Integer value = module.getSettingValueOrDefault(MINIMUM_INTELLIGENCE, 0);
        return value == null ? 0 : Math.max(0, value);
    }

    /** Research gate kept disabled for this build; see {@link #SOCRATES_GATING_ENABLED}. */
    public static boolean isResearchGateOpen(IColony colony) {
        if (!SOCRATES_GATING_ENABLED) {
            return true;
        }
        return colony != null && colony.getResearchManager() != null
            && colony.getResearchManager().getResearchTree().isComplete(SOCRATES_RESEARCH);
    }

    /** Client-side mirror used by the settings view to hide its tab before Socrates is complete. */
    public static boolean isResearchGateOpen(IColonyView colony) {
        if (!SOCRATES_GATING_ENABLED) {
            return true;
        }
        return colony != null && colony.getResearchManager() != null
            && colony.getResearchManager().getResearchTree() != null
            && colony.getResearchManager().getResearchTree().isComplete(SOCRATES_RESEARCH);
    }

    /**
     * Tries to move the most intelligent eligible library student into this training building.
     * Returns true only when the student was actually assigned, so the caller can skip the normal
     * jobless-citizen auto hire for this tick. If no student qualifies the normal auto hire remains
     * available as a fallback.
     */
    public static boolean tryHireStudent(
        IBuilding building, WorkerBuildingModule module, IColony colony
    ) {
        if (building == null || module == null || colony == null
            || !isHireStudentsEnabled(building)
            || !isResearchGateOpen(colony)
            || module.isFull()) {
            return false;
        }
        if (!BuildingUtils.canAutoHire(building, module.getHiringMode(), module.getJobEntry())) {
            return false;
        }
        ResourceLocation researchRequirement =
            ((WorkerBuildingModuleAccessor) module).coloniestrivia$researchRequirement();
        if (researchRequirement != null
            && colony.getResearchManager().getResearchEffects()
                .getEffectStrength(researchRequirement) <= 0.0) {
            return false;
        }

        int minimum = minimumIntelligence(building);
        ICitizenData candidate = null;
        int bestIntelligence = Integer.MIN_VALUE;
        for (ICitizenData citizen : colony.getCitizenManager().getCitizens()) {
            if (citizen == null || citizen.isChild()) {
                continue;
            }
            IJob<?> job = citizen.getJob();
            if (job == null || !ModJobs.student.get().equals(job.getJobRegistryEntry())) {
                continue;
            }
            int intelligence = citizen.getCitizenSkillHandler().getLevel(Skill.Intelligence);
            if (minimum > 0 && intelligence < minimum) {
                continue;
            }
            if (intelligence > bestIntelligence) {
                bestIntelligence = intelligence;
                candidate = citizen;
            }
        }
        if (candidate == null) {
            return false;
        }

        IBuilding oldWorkBuilding = candidate.getWorkBuilding();
        candidate.setJob(null);
        if (module.assignCitizen(candidate)) {
            return true;
        }
        // Assignment should not fail after the checks above, but never leave a student jobless if
        // another system changed the building between the checks and the actual assignment.
        if (restoreStudentJob(oldWorkBuilding, candidate)) {
            return false;
        }
        ColoniesTrivia.LOGGER.warn(
            "Socrates hiring could not assign student {} to {} and could not restore the library job.",
            candidate.getName(), building.getPosition());
        return false;
    }

    private static boolean restoreStudentJob(IBuilding oldWorkBuilding, ICitizenData student) {
        if (oldWorkBuilding == null) {
            return false;
        }
        for (WorkerBuildingModule oldModule : oldWorkBuilding.getModules(WorkerBuildingModule.class)) {
            if (ModJobs.student.get().equals(oldModule.getJobEntry()) && !oldModule.isFull()) {
                return oldModule.assignCitizen(student);
            }
        }
        return false;
    }
}
