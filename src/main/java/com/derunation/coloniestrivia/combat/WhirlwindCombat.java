package com.derunation.coloniestrivia.combat;

import com.derunation.coloniestrivia.logistics.LogisticsRules;
import com.minecolonies.api.colony.ICitizenData;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import com.minecolonies.api.research.util.ResearchConstants;
import java.util.WeakHashMap;
import net.minecraft.sounds.SoundSource;
import yesman.epicfight.registry.entries.EpicFightSounds;

/**
 * Epic Fight attack-side implementation of the Whirlwind research. Once per 600 ticks, the next
 * attack animation of a Knight or Huscarl doubles its effective max-strike count. The buff is
 * tied to the specific attack animation that started it, so all phases of that attack are doubled
 * and the buff is removed when the animation ends.
 */
public final class WhirlwindCombat {
    public static final long COOLDOWN_TICKS = 600L;
    private static final WeakHashMap<AbstractEntityCitizen, State> STATES = new WeakHashMap<>();

    private WhirlwindCombat() {
    }

    public static synchronized void onAttackBegin(
        AbstractEntityCitizen citizen, Object animation
    ) {
        if (!eligible(citizen)) {
            return;
        }
        State state = STATES.computeIfAbsent(citizen, ignored -> new State());
        if (state.activeAnimation != null && state.activeAnimation != animation) {
            state.activeAnimation = null;
        }
        if (state.activeAnimation != null) {
            return;
        }
        long now = citizen.level().getGameTime();
        if (state.lastTrigger >= 0L && now - state.lastTrigger < COOLDOWN_TICKS) {
            return;
        }
        state.lastTrigger = now;
        state.activeAnimation = animation;
        citizen.level().playSound(null, citizen, EpicFightSounds.WHOOSH_SHARP.get(),
            SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static synchronized void onAttackEnd(
        AbstractEntityCitizen citizen, Object animation
    ) {
        State state = STATES.get(citizen);
        if (state != null && state.activeAnimation == animation) {
            state.activeAnimation = null;
        }
    }

    public static synchronized boolean isDoubleStrike(
        AbstractEntityCitizen citizen, Object animation
    ) {
        State state = STATES.get(citizen);
        return state != null && state.activeAnimation == animation;
    }

    private static boolean eligible(AbstractEntityCitizen citizen) {
        if (citizen == null || citizen.level() == null || citizen.level().isClientSide()) {
            return false;
        }
        ICitizenData data = citizen.getCitizenData();
        if (data == null || data.getJob() == null || data.getJob().getJobRegistryEntry() == null
            || data.getColony() == null) {
            return false;
        }
        String job = data.getJob().getJobRegistryEntry().getKey().toString();
        if (!LogisticsRules.JOB_KNIGHT.equals(job)
            && !LogisticsRules.JOB_HUSCARL.equals(job)) {
            return false;
        }
        return data.getColony().getResearchManager().getResearchEffects()
            .getEffectStrength(ResearchConstants.KNIGHT_WHIRLWIND) > 0.0D;
    }

    private static final class State {
        private long lastTrigger = -1L;
        private Object activeAnimation;
    }
}
