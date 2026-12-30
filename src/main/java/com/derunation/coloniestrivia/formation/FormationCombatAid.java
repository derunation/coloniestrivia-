package com.derunation.coloniestrivia.formation;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.derunation.coloniestrivia.mixin.GuardSleepInvoker;
import com.minecolonies.api.colony.IColony;
import com.minecolonies.api.colony.jobs.IJob;
import com.minecolonies.api.entity.ai.combat.CombatAIStates;
import com.minecolonies.api.entity.ai.statemachine.AIOneTimeEventTarget;
import com.minecolonies.api.entity.ai.statemachine.states.AIWorkerState;
import com.minecolonies.api.entity.ai.statemachine.states.IAIState;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.core.entity.ai.workers.guard.AbstractEntityAIGuard;
import com.minecolonies.core.entity.citizen.EntityCitizen;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Shared Enmity: once one guard in a formation enters combat, the other formation guards acquire
 * the same enemy through MineColonies' own threat table and combat state machine.
 *
 * <p>The research gate is deliberately disabled for this version, so the effect is active while
 * the research node can still be displayed and completed independently. Set
 * {@link #GATING_ENABLED} to true when the research should become a real prerequisite. The gate
 * checks each receiving guard's own colony, since one formation can contain buildings from more
 * than one colony.</p>
 */
public final class FormationCombatAid {
    public static final ResourceLocation RESEARCH_ID =
        ResourceLocation.fromNamespaceAndPath("coloniestrivia", "administration/shared_enmity");

    /** Temporarily disabled: the effect is active without completing Shared Enmity. */
    public static final boolean GATING_ENABLED = false;

    private static final int TICK_INTERVAL = 5;
    private static final int HELP_THREAT = 20;

    private FormationCombatAid() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null || server.getTickCount() % TICK_INTERVAL != 0) {
            return;
        }
        for (List<AbstractEntityCitizen> group : FormationService.liveGuardGroups(server)) {
            LivingEntity enemy = sharedEnemy(group);
            if (enemy == null) {
                continue;
            }
            for (AbstractEntityCitizen guard : group) {
                if (!(guard instanceof EntityCitizen citizen) || !citizen.isAlive()
                    || citizen.level() != enemy.level()) {
                    continue;
                }
                if (hasLiveTarget(citizen) || !isResearchGateOpen(citizen)) {
                    continue;
                }
                rally(citizen, enemy);
            }
        }
    }

    private static LivingEntity sharedEnemy(List<AbstractEntityCitizen> group) {
        for (AbstractEntityCitizen guard : group) {
            LivingEntity target = guard.getTarget();
            if (target != null && target.isAlive()) {
                return target;
            }
        }
        return null;
    }

    private static boolean hasLiveTarget(EntityCitizen guard) {
        LivingEntity target = guard.getTarget();
        return target != null && target.isAlive();
    }

    private static boolean isResearchGateOpen(EntityCitizen guard) {
        if (!GATING_ENABLED) {
            return true;
        }
        IColony colony = guard.getCitizenColonyHandler() == null ? null
            : guard.getCitizenColonyHandler().getColonyOrRegister();
        if (colony == null || colony.getResearchManager() == null) {
            return false;
        }
        var tree = colony.getResearchManager().getResearchTree();
        return tree != null && tree.isComplete(RESEARCH_ID);
    }

    private static void rally(EntityCitizen guard, LivingEntity enemy) {
        if (guard.getCitizenData() == null) {
            return;
        }
        IJob<?> job = guard.getCitizenData().getJob();
        if (job == null || !(job.getWorkerAI() instanceof AbstractEntityAIGuard<?, ?> ai)) {
            return;
        }
        IAIState state = ai.getState();
        // Let guards that are retreating or recovering from low health finish that behaviour.
        if (state == AIWorkerState.GUARD_FLEE || state == AIWorkerState.GUARD_REGEN) {
            return;
        }

        guard.getThreatTable().addThreat(enemy, HELP_THREAT);
        if (state == AIWorkerState.GUARD_SLEEP) {
            ((GuardSleepInvoker) ai).coloniestrivia$stopSleeping();
        }
        if (state != CombatAIStates.ATTACKING) {
            ai.registerTarget(new AIOneTimeEventTarget<>(CombatAIStates.ATTACKING));
        }
        guard.setLastHurtByMob(enemy);
        guard.setTarget(enemy);
        ColoniesTrivia.LOGGER.info(
            "CT_FORMATION_AID guard={} guardId={} target={} targetId={} previousState={}",
            guard.getCitizenData().getName(), guard.getId(), enemy.getName().getString(),
            enemy.getId(), state);
    }
}
