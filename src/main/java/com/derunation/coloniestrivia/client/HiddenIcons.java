package com.derunation.coloniestrivia.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Client-session visibility state for icons hidden through the planner menu's 显示/隐藏 button.
 * Filtered icon mode hides these markers; All mode shows them again. The state survives leaving
 * the planner (so a hidden icon really stays hidden on the ordinary map) until the game session
 * ends or the button is toggled back to visible.
 */
public final class HiddenIcons {
    private static final Set<Key> HIDDEN = ConcurrentHashMap.newKeySet();

    private HiddenIcons() {
    }

    private record Key(ResourceKey<Level> dimension, MapIcon.Kind kind, BlockPos pos) {
    }

    private static Key key(MapIcon marker) {
        return new Key(marker.dimension(), marker.kind(), marker.pos().immutable());
    }

    public static boolean isHidden(MapIcon marker) {
        return marker != null && HIDDEN.contains(key(marker));
    }

    public static void setHidden(MapIcon marker, boolean hidden) {
        if (marker == null) {
            return;
        }
        if (hidden) {
            HIDDEN.add(key(marker));
        } else {
            HIDDEN.remove(key(marker));
        }
    }

    /** @return the new hidden state */
    public static boolean toggle(MapIcon marker) {
        boolean next = !isHidden(marker);
        setHidden(marker, next);
        return next;
    }
}
