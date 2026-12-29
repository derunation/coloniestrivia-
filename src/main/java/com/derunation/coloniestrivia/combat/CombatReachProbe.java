package com.derunation.coloniestrivia.combat;

import com.derunation.coloniestrivia.ColoniesTrivia;
import com.minecolonies.api.entity.citizen.AbstractEntityCitizen;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Throttled diagnostic probes for the weapon-reach / guard-pathing integration. Log lines are
 * prefixed with CT_PROBE so a single grep in latest.log shows whether each mixin is active and
 * what distances were used. Each entity/type pair logs at most once every 3 seconds.
 */
public final class CombatReachProbe {
    private static final long INTERVAL_MS = 3000L;
    private static final Map<String, Long> LAST_LOGGED = new ConcurrentHashMap<>();
    private static final Set<String> ACTIVE = ConcurrentHashMap.newKeySet();

    private CombatReachProbe() {
    }

    public static void active(String mixin) {
        if (ACTIVE.add(mixin)) {
            ColoniesTrivia.LOGGER.info("CT_PROBE active mixin={}", mixin);
        }
    }

    public static void pathing(
        AbstractEntityCitizen citizen, double bonus, double base, double result
    ) {
        if (!throttle("pathing", citizen)) {
            return;
        }
        ColoniesTrivia.LOGGER.info(
            "CT_PROBE pathing {} bonus={} baseAttackDistance={} resultAttackDistance={}",
            describe(citizen), bonus, base, result);
    }

    public static void condition(
        AbstractEntityCitizen citizen, double min, double baseMax, double extendedMax,
        double distanceSqr, double targetDistance, String weaponCategory, String weaponStyle
    ) {
        if (!throttle("condition", citizen)) {
            return;
        }
        boolean inBase = min * min < distanceSqr && distanceSqr < baseMax * baseMax;
        boolean inExtended = min * min < distanceSqr && distanceSqr < extendedMax * extendedMax;
        ColoniesTrivia.LOGGER.info(
            "CT_PROBE epicCondition {} min={} baseMax={} extendedMax={} targetDistance={} "
                + "inBaseRange={} inExtendedRange={} weaponCategory={} weaponStyle={}",
            describe(citizen), min, baseMax, extendedMax, targetDistance, inBase, inExtended,
            weaponCategory, weaponStyle);
    }

    public static void reach(
        AbstractEntityCitizen citizen, double bonus, float baseReach, float resultReach
    ) {
        if (!throttle("reach", citizen)) {
            return;
        }
        ColoniesTrivia.LOGGER.info(
            "CT_PROBE epicReach {} bonus={} baseReach={} resultReach={}",
            describe(citizen), bonus, baseReach, resultReach);
    }

    public static void mounted(
        AbstractEntityCitizen citizen, String category, double reach, String animation
    ) {
        if (!throttle("mounted", citizen)) {
            return;
        }
        ColoniesTrivia.LOGGER.info(
            "CT_PROBE mountedCavalry {} category={} attackReach={} animation={}",
            describe(citizen), category, reach, animation);
    }

    private static boolean throttle(String type, AbstractEntityCitizen citizen) {
        if (citizen == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        String key = type + ":" + citizen.getId();
        Long last = LAST_LOGGED.get(key);
        if (last != null && now - last >= 0L && now - last < INTERVAL_MS) {
            return false;
        }
        LAST_LOGGED.put(key, now);
        return true;
    }

    private static String describe(AbstractEntityCitizen citizen) {
        String name = citizen.getCitizenData() == null ? "?" : citizen.getCitizenData().getName();
        String job = citizen.getCitizenData() == null || citizen.getCitizenData().getJob() == null
            || citizen.getCitizenData().getJob().getJobRegistryEntry() == null
            ? "?" : citizen.getCitizenData().getJob().getJobRegistryEntry().getKey().toString();
        String item = BuiltInRegistries.ITEM.getKey(citizen.getMainHandItem().getItem()).toString();
        return "entity=" + citizen.getId() + " name=" + name + " job=" + job + " item=" + item;
    }
}
