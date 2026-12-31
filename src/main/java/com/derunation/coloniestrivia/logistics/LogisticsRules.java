package com.derunation.coloniestrivia.logistics;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared rule vocabulary for the logistics equipment panel. Rules are stored per colony,
 * building type and guard job; a missing slot rule means the vanilla AUTO behaviour.
 */
public final class LogisticsRules {
    public static final String AUTO = "AUTO";
    public static final String EXACT = "EXACT";
    public static final String NONE = "NONE";

    public static final String HEAD = "HEAD";
    public static final String CHEST = "CHEST";
    public static final String LEGS = "LEGS";
    public static final String FEET = "FEET";
    public static final String MAINHAND = "MAINHAND";
    public static final String OFFHAND = "OFFHAND";
    public static final String CONSUMABLE = "CONSUMABLE";

    public static final List<String> SLOTS =
        List.of(HEAD, CHEST, LEGS, FEET, MAINHAND, OFFHAND, CONSUMABLE);

    private LogisticsRules() {
    }

    public static final String GUARD_TOWER = "minecolonies:guardtower";
    public static final String BARRACKS_TOWER = "minecolonies:barrackstower";
    public static final String GATE_HOUSE = "minecolonies:gatehouse";
    public static final String STABLE = "minecolonies:stable";

    public static final String JOB_KNIGHT = "minecolonies:knight";
    public static final String JOB_HUSCARL = "minecolonies:huscarl";
    public static final String JOB_RANGER = "minecolonies:ranger";
    public static final String JOB_MARKSMAN = "minecolonies:marksman";
    public static final String JOB_DRUID = "minecolonies:druid";
    public static final String JOB_CAVALRY = "minecolonies:cavalry";

    public static final List<String> BUILDING_TYPES =
        List.of(GUARD_TOWER, BARRACKS_TOWER, GATE_HOUSE, STABLE);
    public static final List<String> ALL_JOBS =
        List.of(JOB_KNIGHT, JOB_RANGER, JOB_MARKSMAN, JOB_HUSCARL, JOB_DRUID, JOB_CAVALRY);

    public static List<String> jobsFor(String buildingType) {
        if (BARRACKS_TOWER.equals(buildingType)) {
            return List.of(JOB_KNIGHT, JOB_RANGER, JOB_DRUID, JOB_MARKSMAN, JOB_HUSCARL);
        }
        if (GATE_HOUSE.equals(buildingType)) {
            return List.of(JOB_KNIGHT, JOB_RANGER);
        }
        if (STABLE.equals(buildingType)) {
            return List.of(JOB_CAVALRY);
        }
        return List.of(JOB_KNIGHT, JOB_RANGER, JOB_MARKSMAN, JOB_HUSCARL);
    }

    /** The slots a job can actually use; the huscarl never uses an offhand shield. */
    public static List<String> slotsFor(String job) {
        List<String> slots = new ArrayList<>();
        slots.add(HEAD);
        slots.add(CHEST);
        slots.add(LEGS);
        slots.add(FEET);
        if (!JOB_DRUID.equals(job)) {
            slots.add(MAINHAND);
        }
        if (JOB_KNIGHT.equals(job) || JOB_CAVALRY.equals(job)) {
            slots.add(OFFHAND);
        }
        slots.add(CONSUMABLE);
        return slots;
    }

    public static boolean isKnownSlot(String slot) {
        return SLOTS.contains(slot);
    }

    public static boolean isKnownMode(String mode) {
        return AUTO.equals(mode) || EXACT.equals(mode) || NONE.equals(mode);
    }

    public static boolean isKnownBuildingType(String buildingType) {
        return BUILDING_TYPES.contains(buildingType);
    }

    public static boolean isKnownJob(String buildingType, String job) {
        return jobsFor(buildingType).contains(job);
    }

    public static String shortJobName(String job) {
        int i = job.indexOf(':');
        return i < 0 ? job : job.substring(i + 1);
    }

    public static String shortItemName(String item) {
        int i = item.indexOf(':');
        return i < 0 ? item : item.substring(i + 1);
    }

    public record SlotRule(String slot, String mode, String item) {
        public SlotRule {
            slot = slot == null ? "" : slot;
            mode = mode == null || mode.isEmpty() ? AUTO : mode;
            item = item == null ? "" : item;
        }
    }

    public record Entry(String buildingType, String job, List<SlotRule> rules) {
        public Entry {
            buildingType = buildingType == null ? "" : buildingType;
            job = job == null ? "" : job;
            rules = rules == null ? List.of() : List.copyOf(rules);
        }
    }
}
