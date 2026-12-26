package com.derunation.coloniestrivia.client;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Client-session visibility state for icons hidden through the planner menu's show/hide button.
 * Each planner sub-mode owns an independent hidden set so hiding a building while upgrading does
 * not hide it while repairing/deploying/hiring/housing. Outside the planner the last-used mode's
 * set is used, preserving the ordinary map's hidden-background behaviour.
 */
public final class HiddenIcons {
    private static final Map<BuildPlanner.Mode, Set<Key>> HIDDEN =
        new EnumMap<>(BuildPlanner.Mode.class);

    private HiddenIcons() {
    }

    private record Key(ResourceKey<Level> dimension, MapIcon.Kind kind, BlockPos pos) {
    }

    private static Key key(MapIcon marker) {
        return new Key(marker.dimension(), marker.kind(), marker.pos().immutable());
    }

    private static BuildPlanner.Mode scope() {
        return BuildPlanner.hiddenScopeMode();
    }

    private static Set<Key> hiddenSet(BuildPlanner.Mode mode) {
        return HIDDEN.computeIfAbsent(mode, ignored -> ConcurrentHashMap.newKeySet());
    }

    public static boolean isHidden(MapIcon marker) {
        return marker != null && hiddenSet(scope()).contains(key(marker));
    }

    public static boolean isHidden(MapIcon marker, BuildPlanner.Mode mode) {
        return marker != null && hiddenSet(mode).contains(key(marker));
    }

    public static void setHidden(MapIcon marker, boolean hidden) {
        if (marker == null) {
            return;
        }
        if (hidden) {
            hiddenSet(scope()).add(key(marker));
        } else {
            hiddenSet(scope()).remove(key(marker));
        }
    }

    /** @return the new hidden state */
    public static boolean toggle(MapIcon marker) {
        boolean next = !isHidden(marker);
        setHidden(marker, next);
        return next;
    }
}
