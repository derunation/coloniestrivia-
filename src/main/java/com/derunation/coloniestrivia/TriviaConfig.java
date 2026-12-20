package com.derunation.coloniestrivia;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client-side display options.
 */
public final class TriviaConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue MIN_ZOOM;
    private static final ModConfigSpec.IntValue ICON_SIZE;
    private static final ModConfigSpec.BooleanValue SUPPRESS_CHILD_OVERLAP;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("display");
        MIN_ZOOM = builder
            .comment(
                "Hide all hut and field icons when Diorama's zoom is below this value.",
                "Diorama's zoom is screen pixels per block: larger values zoom in, smaller values zoom out.",
                "Between zoom 0.5 and 2.0 icons scale with the map; above 2.0 they keep their full size."
            )
            .defineInRange("minZoom", 0.5D, 0.0D, 16.0D);
        ICON_SIZE = builder
            .comment("Maximum rendered item icon size in GUI pixels, used at zoom 2.0 and above.")
            .defineInRange("iconSize", 16, 8, 32);
        SUPPRESS_CHILD_OVERLAP = builder
            .comment("Hide a child building's icon when it overlaps its parent building's icon.")
            .define("suppressChildOverlap", true);
        builder.pop();
        SPEC = builder.build();
    }

    private TriviaConfig() {
    }

    public static double minZoom() {
        try {
            return MIN_ZOOM.get();
        } catch (RuntimeException exception) {
            return 0.5D;
        }
    }

    public static int iconSize() {
        try {
            return ICON_SIZE.get();
        } catch (RuntimeException exception) {
            return 16;
        }
    }

    public static boolean suppressChildOverlap() {
        try {
            return SUPPRESS_CHILD_OVERLAP.get();
        } catch (RuntimeException exception) {
            return true;
        }
    }
}
